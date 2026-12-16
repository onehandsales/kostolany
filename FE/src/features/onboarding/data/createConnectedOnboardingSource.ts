import { parseOnboarding, record } from '../../auth/data/accountResponse';
import { AuthConnectionError } from '../../auth/data/authConnection';
import type { AuthSessionVault } from '../../auth/data/authSessionVault';
import type { createConnectedAuthSource } from '../../auth/data/createConnectedAuthSource';
import { followKey, type PublicIdentity, type Relationship, type RelationshipSource } from '../../community/types';
import type { OnboardingSource } from '../onboardingSource';
import { invalid, mutation, pages, relationship, text, uuid, version } from './onboardingResponses';

type Connection = Pick<ReturnType<typeof createConnectedAuthSource>, 'accountApi' | 'getUser'>;
type Api = ReturnType<Connection['accountApi']>;
type Pending = { userId: string; key: string; path: string; method: 'POST' | 'PUT'; body: Record<string, unknown> };

// 결과 불명 명령을 전송 전에 보안 저장소에 고정하고 새 인증 세대에서 본인 명령만 복구한다.
export function createConnectedOnboardingSource(connection: Connection, vault: AuthSessionVault, newId: () => string): OnboardingSource {
  let queue: Promise<unknown> = Promise.resolve();
  let revision = 0;
  const values = new Map<string, Map<string, Relationship & { version: number }>>();
  function serial<T>(run: () => Promise<T>): Promise<T> {
    const result = queue.then(run); queue = result.catch(() => undefined); return result;
  }
  async function journal(): Promise<Pending[]> {
    const raw = await vault.read();
    if (raw === null) return [];
    const data: unknown = JSON.parse(raw);
    if (!Array.isArray(data) || data.length > 100) invalid();
    for (const value of data) {
      const row = record(value); uuid(row.userId); const body = record(row.body); uuid(body.operationId); version(body.expectedVersion);
      if (!(row.key === 'onboarding' && row.path === '/v1/me/onboarding/transitions' && row.method === 'POST'
        || typeof row.key === 'string' && /^(writer|publication|topic):[a-f0-9-]{36}$/iu.test(row.key)
          && row.path === `/v1/me/follows/${row.key.replace(':', '/')}` && row.method === 'PUT')) invalid();
    }
    return data as Pending[];
  }
  async function store(rows: Pending[]) { if (rows.length > 100) throw new AuthConnectionError('LOCAL_COMMAND_LIMIT'); await vault.write(rows.length ? JSON.stringify(rows) : null); }
  async function send(api: Api, pending: Pending) {
    api.assertCurrent();
    try {
      const value = mutation(await api.request(pending.path, { method: pending.method, body: pending.body }), String(pending.body.operationId));
      api.assertCurrent();
      if (!value.replayed && value.appliedVersion !== Number(pending.body.expectedVersion) + 1) invalid();
      if (pending.key === 'onboarding') {
        const current = parseOnboarding(value.current, pending.userId);
        if (current.version < value.appliedVersion) invalid();
      } else {
        const current = record(value.current);
        if (current.status === 'available') {
          const item = relationship(current.value);
          if (followKey(item.target) !== pending.key || item.version < value.appliedVersion) invalid();
        } else if (current.status !== 'unavailable' || uuid(current.id) !== pending.key.split(':')[1]) invalid();
      }
      // 인증 전환 뒤에는 이전 응답으로 저널이나 현재 화면 값을 지우지 않는다.
      api.assertCurrent(); await store((await journal()).filter(row => row.userId !== pending.userId || row.key !== pending.key));
      api.assertCurrent(); return value;
    } catch (error) {
      api.assertCurrent();
      if (error instanceof AuthConnectionError && [400, 403, 404, 409, 422].includes(error.status)) {
        await store((await journal()).filter(row => row.userId !== pending.userId || row.key !== pending.key));
        throw new Error('reload-required');
      }
      throw new Error('response-lost');
    }
  }
  async function recover(api: Api, userId: string) {
    for (const item of (await journal()).filter(row => row.userId === userId)) await send(api, item);
  }
  async function command(api: Api, pending: Pending) {
    const rows = await journal(); api.assertCurrent();
    const previous = rows.find(row => row.userId === pending.userId && row.key === pending.key);
    if (previous) {
      const comparable = (row: Pending) => { const { operationId: _id, expectedVersion: _version, ...intent } = row.body; return JSON.stringify(intent); };
      const same = comparable(previous) === comparable(pending);
      const result = await send(api, previous);
      if (!same) throw new Error('reload-required');
      return result;
    }
    await store([...rows, pending]); api.assertCurrent();
    return send(api, pending);
  }
  async function readRelationships(api: Api, userId: string) {
    const items = (await pages(path => api.request(path), '/v1/me/follows')).map(relationship);
    const map = new Map(items.map(item => [followKey(item.target), item]));
    if (map.size !== items.length) invalid(); api.assertCurrent(); values.set(userId, map);
    return { userId, version: ++revision, relationships: [...map.values()] };
  }
  const relationships: RelationshipSource = {
    newOperationId: newId,
    read(userId) {
      const api = connection.accountApi(userId);
      return serial(async () => { await recover(api, userId); return readRelationships(api, userId); });
    },
    set(userId, input) {
      const api = connection.accountApi(userId);
      return serial(async () => {
        api.assertCurrent(); const target = input.relationship.target; uuid(target.id);
        const key = followKey(target);
        const pending = (await journal()).find(row => row.userId === userId && row.key === key);
        // 비활성 행의 버전을 0으로 추정하지 않고 서버의 대상 조회를 사용한다.
        const known = values.get(userId)?.get(key);
        const page = pending || known ? null : record(await api.request(`/v1/me/follows?kind=${target.kind}&targetIds=${target.id}`));
        const current = known ?? (page && Array.isArray(page.items) && page.items.length === 1 ? relationship(page.items[0]) : null);
        if (!pending && (!current || followKey(current.target) !== key)) invalid();
        if (input.relationship.email !== (input.relationship.following && current?.following ? current.email : false) && !pending)
          throw new AuthConnectionError('EMAIL_WRITE_NOT_CONNECTED');
        const result = await command(api, { userId, key, path: `/v1/me/follows/${target.kind}/${target.id}`, method: 'PUT',
          body: { operationId: uuid(input.operationId), expectedVersion: pending?.body.expectedVersion ?? current?.version,
            following: input.relationship.following } }).catch(error => {
          if (error instanceof Error && error.message === 'reload-required') values.get(userId)?.delete(key);
          throw error;
        });
        const state = record(result.current);
        if (state.status !== 'available') { await readRelationships(api, userId); throw new Error('reload-required'); }
        const item = relationship(state.value); const map = values.get(userId) ?? new Map<string, Relationship & { version: number }>();
        map.set(key, item); values.set(userId, map);
        return { userId, version: ++revision, relationships: [...map.values()], replayed: result.replayed };
      });
    },
  };
  const signedIn = () => { const userId = connection.getUser()?.id; if (!userId) throw new AuthConnectionError('CANCELLED'); return connection.accountApi(userId); };
  return {
    newOperationId: newId,
    services: {
      relationships,
      async topics() {
        const api = signedIn();
        const items = await pages(path => api.request(path), '/v1/topics'); const ids = new Set<string>();
        const topics = items.map(value => { const row = record(value); const id = uuid(row.id);
          if (ids.has(id) || version(row.version) < 1) invalid(); ids.add(id); version(row.catalogPosition);
          return { id, name: text(row.name, 256), related: [], stories: [], curations: [] }; });
        return { topics, curations: [] };
      },
      async directory() {
        const api = signedIn();
        const items = await pages(path => api.request(path), '/v1/recommendations?context=onboarding');
        const identities: PublicIdentity[] = []; const keys = new Set<string>();
        for (const value of items) {
          const row = record(value); const target = record(row.target); const id = uuid(target.id);
          if (!['writer', 'publication', 'topic'].includes(String(target.kind))) invalid();
          const kind = target.kind as 'writer' | 'publication' | 'topic'; const key = `${kind}:${id}`;
          if (keys.has(key)) invalid(); keys.add(key);
          const relation = relationship(row.relationship);
          if (followKey(relation.target) !== key || !(row.bio === null || typeof row.bio === 'string' && [...row.bio].length <= 4096)
            || !(row.photoAssetId === null || typeof row.photoAssetId === 'string' && uuid(row.photoAssetId))
            || !(row.avatarBundleKey === null || typeof row.avatarBundleKey === 'string')) invalid();
          if (kind !== 'topic') identities.push({ id, kind, name: text(row.name, 256), bio: row.bio ?? undefined,
            stories: [], pinned: [], lists: [] });
        }
        return { authoritative: true, identities, following: {} };
      },
    },
    read(userId, signal) {
      const api = connection.accountApi(userId);
      return serial(async () => { api.assertCurrent(); if (signal.aborted) throw new AuthConnectionError('CANCELLED');
        await recover(api, userId); return parseOnboarding(await api.request('/v1/me/onboarding', undefined, signal), userId); });
    },
    save(userId, input, signal) {
      const api = connection.accountApi(userId);
      return serial(async () => {
        api.assertCurrent(); if (signal.aborted) throw new AuthConnectionError('CANCELLED');
        const body = { operationId: uuid(input.operationId), expectedVersion: version(input.expectedVersion), nextStep: input.step,
          ...(input.notificationChoice ? { notificationChoice: input.notificationChoice } : {}),
          ...(input.selectedTopicIds ? { selectedTopicIds: [...input.selectedTopicIds].map(uuid).sort() } : {}) };
        const result = await command(api, { userId, key: 'onboarding', path: '/v1/me/onboarding/transitions', method: 'POST', body });
        if (signal.aborted) throw new AuthConnectionError('CANCELLED');
        return parseOnboarding(result.current, userId);
      });
    },
  };
}
