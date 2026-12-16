import { createConnectedOnboardingSource } from './createConnectedOnboardingSource';
import { AuthConnectionError } from '../../auth/data/authConnection';
import type { createConnectedAuthSource } from '../../auth/data/createConnectedAuthSource';
import type { OnboardingCommand } from '../onboardingSource';
import { pages } from './onboardingResponses';

it.each([
  '10000000-0000-5000-8000-000000000001',
  '10000000-0000-4000-0000-000000000001',
])('서버에 등록된 카탈로그도 UUID v4 계약을 지키지 않으면 선택 전에 거절한다: %s', async (invalidId) => {
  const f = fixture();
  f.handler.mockResolvedValueOnce(page([{ id: invalidId, name: 'Topic', version: 1, catalogPosition: 0 }]));
  await expect(f.source.services!.topics()).rejects.toThrow('INVALID_RESPONSE');
  expect(f.handler).toHaveBeenCalledTimes(1);
  expect(f.vault.write).not.toHaveBeenCalled();
});

const id = (n: number) => `10000000-0000-4000-8000-${String(n).padStart(12, '0')}`;
const signal = () => new AbortController().signal;
const initial = { accountKind: 'new', eligible: true, started: false, step: 'welcome', showWelcome: true,
  showMembership: true, notificationChoice: null, version: 0, startedAt: null, updatedAt: null, completedAt: null };
const page = (items: unknown[], nextCursor: string | null = null, snapshot = 'a'.repeat(64), total = items.length) =>
  ({ items, nextCursor, snapshot, total, showTotal: true });
function fixture() {
  let owner = id(1); let epoch = 0; let stored: string | null = null; let seq = 100;
  let state = { ...initial }; const follows = new Map<string, { target: { kind: string; id: string }; active: boolean; emailEnabled: boolean; version: number }>();
  const receipts = new Map<string, { payload: string; appliedVersion: number }>(); let lose = false;
  const handler = jest.fn(async (path: string, input?: { method: 'POST' | 'PUT'; body: object }): Promise<unknown> => {
    if (input) {
      const body = input.body as Record<string, unknown>; const key = String(body.operationId); const receipt = receipts.get(key);
      if (receipt && receipt.payload !== JSON.stringify(body)) throw new AuthConnectionError('OPERATION_CONFLICT', 409);
      let current: unknown; let appliedVersion: number;
      if (path.endsWith('/transitions')) {
        if (!receipt) {
          if (body.expectedVersion !== state.version) throw new AuthConnectionError('VERSION_CONFLICT', 409);
          state = { ...state, started: true, version: state.version + 1, step: String(body.nextStep), eligible: body.nextStep !== 'complete' };
        }
        current = state; appliedVersion = receipt?.appliedVersion ?? state.version;
      } else {
        const parts = path.split('/'); const target = { kind: parts[4]!, id: parts[5]! };
        const previous = follows.get(target.id) ?? { target, active: false, emailEnabled: false, version: 0 };
        if (!receipt && previous.version !== body.expectedVersion) throw new AuthConnectionError('VERSION_CONFLICT', 409);
        const next = receipt ? previous : { ...previous, active: Boolean(body.following), version: previous.version + 1 };
        follows.set(target.id, next); appliedVersion = receipt?.appliedVersion ?? next.version;
        current = { status: 'available', value: next };
      }
      receipts.set(key, { payload: JSON.stringify(body), appliedVersion });
      if (lose) { lose = false; throw new AuthConnectionError('CONNECTION_UNAVAILABLE'); }
      return { operationId: key, replayed: !!receipt, appliedVersion, current };
    }
    if (path === '/v1/me/onboarding') return state;
    if (path.startsWith('/v1/me/follows')) {
      const url = new URL(path, 'https://example.test'); const target = url.searchParams.get('targetIds');
      return page(target ? [follows.get(target) ?? { target: { kind: url.searchParams.get('kind'), id: target }, active: false, emailEnabled: false, version: 0 }]
        : [...follows.values()].filter(r => r.active));
    }
    if (path.startsWith('/v1/topics')) return page([2, 3, 4].map((n, index) => ({ id: id(n), name: `Topic ${n}`, version: 1, catalogPosition: index })));
    if (path.startsWith('/v1/recommendations')) return page([]);
    throw new Error('unexpected-path');
  });
  const connection: Pick<ReturnType<typeof createConnectedAuthSource>, 'getUser' | 'accountApi'> = {
    getUser: () => ({ id: owner, name: 'Synthetic' }),
    accountApi(userId) {
      const generation = epoch;
      const assertCurrent = () => { if (generation !== epoch || owner !== userId) throw new AuthConnectionError('CANCELLED'); };
      assertCurrent();
      return { assertCurrent, async request(path, input) { assertCurrent(); const result = await handler(path, input); assertCurrent(); return result; } };
    },
  };
  const vault = { read: jest.fn(async () => stored), write: jest.fn(async (value: string | null) => { stored = value; }) };
  const make = () => createConnectedOnboardingSource(connection, vault, () => id(++seq)); const source = make();
  return { source, make, handler, vault, follows, receipts, getStored: () => stored, getState: () => state,
    switchAccount(next = id(2)) { owner = next; epoch++; }, lose() { lose = true; },
    advance() { state = { ...state, started: true, step: 'complete', eligible: false, version: 9 }; } };
}
const command = (step: OnboardingCommand['step'], expectedVersion = 0): OnboardingCommand =>
  ({ operationId: id(20 + expectedVersion), step, expectedVersion });

it('서버 토픽 ID와 빈 추천을 반환하고 임시 신원을 합치지 않는다', async () => {
  const f = fixture(); expect((await f.source.services!.topics()).topics.map(t => t.id)).toEqual([id(2), id(3), id(4)]);
  expect(await f.source.services!.directory()).toEqual({ authoritative: true, identities: [], following: {} });
  expect(f.handler.mock.calls.every(([, input]) => !input)).toBe(true);
});
it('관심사별 저장과 선택 UUID 전이를 분리하고 중간 단계를 재개한다', async () => {
  const f = fixture(); const service = f.source.services!.relationships; await service.read(id(1));
  await f.source.save(id(1), command('interests'), signal());
  for (const n of [2, 3, 4]) await service.set(id(1), { operationId: id(30 + n), relationship: { target: { kind: 'topic', id: id(n) }, following: true, email: false } });
  await f.source.save(id(1), { ...command('following', 1), selectedTopicIds: [id(4), id(2), id(3)] }, signal());
  expect((await f.make().read(id(1), signal())).step).toBe('following');
  const payload = f.handler.mock.calls.find(([, input]) => (input?.body as { nextStep?: string })?.nextStep === 'following')?.[1]?.body;
  expect(payload).toMatchObject({ selectedTopicIds: [id(2), id(3), id(4)] });
  expect(f.follows.size).toBe(3); expect(f.getStored()).toBeNull();
});
it('응답 유실은 앱 재실행 뒤 같은 명령으로 복구하고 더 최신 단계를 되돌리지 않는다', async () => {
  const f = fixture(); f.lose(); await expect(f.source.save(id(1), command('interests'), signal())).rejects.toThrow('response-lost');
  expect(f.getStored()).not.toBeNull(); f.advance(); expect((await f.make().read(id(1), signal())).step).toBe('complete');
  const sent = f.handler.mock.calls.filter(([, input]) => input);
  expect(sent).toHaveLength(2); expect(sent[0]![1]!.body).toEqual(sent[1]![1]!.body);
  expect(f.getState().version).toBe(9); expect(f.getStored()).toBeNull();
});
it('부분 Follow 성공을 유지하고 새 UI 명령에도 원래 UUID로 결과 불명을 확인한다', async () => {
  const f = fixture(); const service = f.source.services!.relationships; await service.read(id(1));
  const value = { target: { kind: 'topic' as const, id: id(2) }, following: true, email: false };
  f.lose(); await expect(service.set(id(1), { operationId: id(41), relationship: value })).rejects.toThrow('response-lost');
  const result = await service.set(id(1), { operationId: id(42), relationship: value });
  expect(result.replayed).toBe(true); expect(f.follows.get(id(2))?.version).toBe(1);
  const puts = f.handler.mock.calls.filter(([, input]) => input?.method === 'PUT'); expect(puts[0]![1]!.body).toEqual(puts[1]![1]!.body);
});
it('보안 저장 실패는 HTTP 변경을 시작하지 않는다', async () => {
  const f = fixture(); f.vault.write.mockRejectedValueOnce(new Error('storage-unavailable'));
  await expect(f.source.save(id(1), command('interests'), signal())).rejects.toThrow();
  expect(f.handler).not.toHaveBeenCalled(); expect(f.getState().version).toBe(0);
});
it('타 계정은 저장 명령을 복구하지 않고 A→B→A의 늦은 결과를 버린다', async () => {
  const f = fixture(); f.lose(); await expect(f.source.save(id(1), command('interests'), signal())).rejects.toThrow();
  f.switchAccount(); const before = f.handler.mock.calls.length; await f.make().read(id(2), signal());
  expect(f.handler.mock.calls.slice(before).every(([, input]) => !input)).toBe(true); expect(f.getStored()).not.toBeNull();
  let resolve!: (value: unknown) => void; f.handler.mockImplementationOnce(() => new Promise(r => { resolve = r; }));
  const pending = f.source.services!.topics(); const rejected = expect(pending).rejects.toThrow('CANCELLED');
  f.switchAccount(id(1)); f.switchAccount(id(2)); resolve(page([])); await rejected;
});
it('버전 충돌은 자동 덮어쓰기 없이 명령을 정리하고 재조회하게 한다', async () => {
  const f = fixture(); f.advance(); await expect(f.source.save(id(1), command('interests'), signal())).rejects.toThrow('reload-required');
  expect(f.getStored()).toBeNull(); expect(f.getState().version).toBe(9);
});
it('반대 의도로 결과 불명 명령을 덮어쓰지 않는다', async () => {
  const f = fixture(); f.lose(); await expect(f.source.save(id(1), command('interests'), signal())).rejects.toThrow();
  await expect(f.source.save(id(1), command('welcome'), signal())).rejects.toThrow('reload-required');
  expect(f.getState().step).toBe('interests'); expect(f.receipts.size).toBe(1);
});
it('페이지 스냅샷이 바뀌면 부분 목록을 성공으로 반환하지 않는다', async () => {
  const request = jest.fn().mockResolvedValueOnce(page([{ id: id(1) }], 'cursor', 'a'.repeat(64), 2))
    .mockResolvedValueOnce(page([{ id: id(2) }], null, 'b'.repeat(64), 2));
  await expect(pages(request, '/v1/topics')).rejects.toThrow('COLLECTION_CHANGED'); expect(request).toHaveBeenCalledTimes(2);
});
it('필수·nullable·타입·ID의 잘못된 응답을 거절한다', async () => {
  for (const invalid of [page([{ id: id(2), name: 'Topic', version: 1 }]),
    page([{ id: 'fixture-key', name: 'Topic', version: 1, catalogPosition: 0 }]),
    { ...page([]), nextCursor: undefined }, { ...page([]), snapshot: null }]) {
    const f = fixture(); f.handler.mockResolvedValueOnce(invalid); await expect(f.source.services!.topics()).rejects.toThrow('INVALID_RESPONSE');
  }
});

it('이미 읽은 Follow 버전은 전송 직전 최신 버전으로 바꿔 덮어쓰지 않는다', async () => {
  const f = fixture(); const target = { kind: 'topic' as const, id: id(2) };
  f.follows.set(target.id, { target, active: true, emailEnabled: false, version: 1 });
  const service = f.source.services!.relationships; await service.read(id(1));
  f.follows.set(target.id, { target, active: true, emailEnabled: false, version: 2 });
  const relationship = { target, following: false, email: false };
  await expect(service.set(id(1), { operationId: id(81), relationship })).rejects.toThrow('reload-required');
  expect(f.follows.get(target.id)?.version).toBe(2);
  const put = f.handler.mock.calls.find(([, input]) => input?.method === 'PUT');
  expect(put?.[1]?.body).toMatchObject({ expectedVersion: 1 });
  await service.set(id(1), { operationId: id(82), relationship });
  expect(f.follows.get(target.id)).toMatchObject({ active: false, version: 3 });
});

it('서버 계약의 Publication 소개 4096자를 잘못된 응답으로 줄이지 않는다', async () => {
  const f = fixture(); const target = { kind: 'publication', id: id(7) };
  f.handler.mockResolvedValueOnce(page([{ target, name: 'Publication', bio: '한'.repeat(4096), photoAssetId: null,
    avatarBundleKey: null, referenceDisplay: null, relationship: { target, active: false, emailEnabled: false, version: 0 } }]));
  expect((await f.source.services!.directory()).identities[0]?.bio).toHaveLength(4096);
});
