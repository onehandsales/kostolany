import { record } from '../../auth/data/accountResponse';
import { AuthConnectionError } from '../../auth/data/authConnection';
import type { AuthSessionVault } from '../../auth/data/authSessionVault';
import type { createConnectedAuthSource } from '../../auth/data/createConnectedAuthSource';
import { areProfileFieldsEqual, normalizeProfileFields, validateProfileFields } from '../profileValidation';
import type { Profile, ProfileFields, ProfileSource } from '../types';

type Connection = Pick<ReturnType<typeof createConnectedAuthSource>, 'accountApi'>;
type Api = ReturnType<Connection['accountApi']>;
type Snapshot = { profile: Profile; photoAssetId: string | null };
type Body = { operationId: string; expectedVersion: number; name: string; bio: string; pronouns: readonly string[]; photoAssetId: string | null };
type Pending = { userId: string; body: Body };
const uuid = /^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/iu;
const positive = (value: unknown): value is number => typeof value === 'number' && Number.isSafeInteger(value) && value >= 1;
function invalid(): never { throw new AuthConnectionError('INVALID_RESPONSE'); }
const isId = (value: unknown): value is string => typeof value === 'string' && uuid.test(value);
const validText = (text: string) => !Array.from(text).some(c => { const n = c.codePointAt(0)!; return n >= 0xd800 && n <= 0xdfff; });

// 서버의 전체 프로필을 검증하되 표시 미연결 사진 ID는 저장 시 보존하는 별도 원본으로 유지한다.
function parseSnapshot(value: unknown, owner: string): Snapshot {
  const row = record(value);
  if (!isId(row.userId) || row.userId !== owner || !positive(row.version)
    || typeof row.name !== 'string' || typeof row.bio !== 'string'
    || !validText(row.name) || !validText(row.bio) || !Array.isArray(row.pronouns)
    || !row.pronouns.every((v): v is string => typeof v === 'string')
    || !(row.photoAssetId === null || isId(row.photoAssetId))) invalid();
  const fields = { name: row.name, bio: row.bio, pronouns: row.pronouns, photo: null };
  if (validateProfileFields(fields) || !areProfileFieldsEqual(fields, normalizeProfileFields(fields))) invalid();
  for (const key of ['createdAt', 'updatedAt']) {
    if (typeof row[key] !== 'string' || !/^\d{4}-\d{2}-\d{2}T.*Z$/u.test(row[key]) || !Number.isFinite(Date.parse(row[key]))) invalid();
  }
  if (Date.parse(String(row.updatedAt)) < Date.parse(String(row.createdAt))) invalid();
  return { profile: { userId: owner, version: row.version, ...fields }, photoAssetId: row.photoAssetId };
}

// 계정별 제출 원문을 발송 전에 보관하고 유실된 명령을 같은 ID·버전·사진 참조로 복구한다.
export function createConnectedProfileSource(connection: Connection, vault: AuthSessionVault, newId: () => string): ProfileSource {
  const snapshots = new Map<string, Snapshot>();
  let queue: Promise<unknown> = Promise.resolve();
  function serial<T>(task: () => Promise<T>): Promise<T> {
    const result = queue.then(task); queue = result.catch(() => undefined); return result;
  }
  async function journal(): Promise<Pending[]> {
    const raw = await vault.read();
    if (raw === null) return [];
    const rows: unknown = JSON.parse(raw);
    if (!Array.isArray(rows) || rows.length > 100) invalid();
    const users = new Set<string>();
    return rows.map(value => {
      const row = record(value); const body = record(row.body);
      if (!isId(row.userId) || users.has(row.userId) || !isId(body.operationId) || !positive(body.expectedVersion)
        || Object.keys(body).sort().join(',') !== 'bio,expectedVersion,name,operationId,photoAssetId,pronouns') invalid();
      users.add(row.userId);
      const snapshot = parseSnapshot({ ...body, userId: row.userId, version: body.expectedVersion,
        createdAt: '2000-01-01T00:00:00Z', updatedAt: '2000-01-01T00:00:00Z' }, row.userId);
      return { userId: row.userId, body: { operationId: body.operationId, expectedVersion: body.expectedVersion,
        name: snapshot.profile.name, bio: snapshot.profile.bio, pronouns: snapshot.profile.pronouns ?? [], photoAssetId: snapshot.photoAssetId } };
    });
  }
  async function persist(rows: Pending[]) {
    if (rows.length > 100) throw new Error('LOCAL_COMMAND_LIMIT');
    await vault.write(rows.length ? JSON.stringify(rows) : null);
  }
  async function remove(owner: string) { await persist((await journal()).filter(row => row.userId !== owner)); }
  async function send(api: Api, pending: Pending): Promise<Profile> {
    api.assertCurrent();
    try {
      const response = record(await api.request('/v1/me/profile', { method: 'PUT', body: pending.body }));
      api.assertCurrent();
      if (response.operationId !== pending.body.operationId || !positive(response.appliedVersion) || typeof response.replayed !== 'boolean'
        || response.appliedVersion !== pending.body.expectedVersion + 1) invalid();
      const current = parseSnapshot(response.current, pending.userId);
      if (current.profile.version! < response.appliedVersion || !response.replayed && (current.profile.version !== response.appliedVersion
        || current.photoAssetId !== pending.body.photoAssetId || !areProfileFieldsEqual(current.profile, pending.body))) invalid();
      await remove(pending.userId); api.assertCurrent(); snapshots.set(pending.userId, current);
      return { ...current.profile, replayed: response.replayed };
    } catch (error) {
      api.assertCurrent();
      if (error instanceof AuthConnectionError && [400, 403, 404, 409, 422].includes(error.status)) {
        await remove(pending.userId); snapshots.delete(pending.userId);
        throw new Error('reload-required');
      }
      throw error;
    }
  }
  return {
    readProfile(userId) {
      const api = connection.accountApi(userId);
      return serial(async () => {
        api.assertCurrent();
        const pending = (await journal()).find(row => row.userId === userId);
        if (pending) {
          try { await send(api, pending); } catch (error) {
            if (!(error instanceof Error && error.message === 'reload-required')) throw error;
          }
        }
        const current = parseSnapshot(await api.request('/v1/me/profile'), userId);
        api.assertCurrent(); snapshots.set(userId, current); return current.profile;
      });
    },
    saveProfile({ userId, fields, expectedVersion }) {
      const api = connection.accountApi(userId);
      return serial(async () => {
        api.assertCurrent();
        if (fields.photo != null) throw new Error('photo-not-connected');
        if (validateProfileFields(fields) || !validText(fields.name) || !validText(fields.bio)) throw new Error('INVALID_INPUT');
        const normalized: ProfileFields = { ...normalizeProfileFields(fields), pronouns: fields.pronouns ?? [], photo: null };
        const rows = await journal(); api.assertCurrent();
        const pending = rows.find(row => row.userId === userId);
        if (pending) {
          const same = areProfileFieldsEqual(pending.body, normalized);
          const recovered = await send(api, pending);
          if (!same) throw new Error('reload-required');
          return recovered;
        }
        const previous = snapshots.get(userId);
        if (!previous || !positive(expectedVersion) || previous.profile.version !== expectedVersion) throw new Error('reload-required');
        const body: Body = { operationId: newId(), expectedVersion, name: normalized.name, bio: normalized.bio,
          pronouns: normalized.pronouns ?? [], photoAssetId: previous.photoAssetId };
        if (!isId(body.operationId)) throw new Error('INVALID_OPERATION_ID');
        const command = { userId, body };
        await persist([...rows, command]); api.assertCurrent();
        return send(api, command);
      });
    },
  };
}
