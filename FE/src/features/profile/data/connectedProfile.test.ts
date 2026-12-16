import { AuthConnectionError } from '../../auth/data/authConnection';
import type { createConnectedAuthSource } from '../../auth/data/createConnectedAuthSource';
import { deferred } from '../../feed/tests/helpers';
import { createConnectedProfileSource } from './createConnectedProfileSource';
import type { ProfileFields } from '../types';

const id = (n: number) => `10000000-0000-4000-8000-${String(n).padStart(12, '0')}`;
const fields = (name = '새 이름'): ProfileFields => ({ name, bio: '소개', pronouns: ['he', 'him'], photo: null });
function fixture() {
  let owner = id(1); let epoch = 0; let sequence = 100; let stored: string | null = null; let lose = false;
  const initial = (userId: string) => ({ userId, name: '원래 이름', bio: '', pronouns: [] as string[], photoAssetId: id(8), version: 1,
    createdAt: '2026-12-16T00:00:00Z', updatedAt: '2026-12-16T00:00:00Z' });
  const states = new Map([[id(1), initial(id(1))], [id(2), initial(id(2))]]);
  const receipts = new Map<string, { body: string; version: number }>();
  const handler = jest.fn(async (userId: string, path: string, input?: { method: 'POST' | 'PUT'; body: object }): Promise<unknown> => {
    expect(path).toBe('/v1/me/profile');
    const previous = states.get(userId)!;
    if (!input) return { ...previous };
    const body = input.body as ReturnType<typeof initial> & { operationId: string; expectedVersion: number };
    const key = userId + body.operationId; const receipt = receipts.get(key);
    if (receipt && receipt.body !== JSON.stringify(body)) throw new AuthConnectionError('OPERATION_CONFLICT', 409);
    if (!receipt && previous.version !== body.expectedVersion) throw new AuthConnectionError('VERSION_CONFLICT', 409);
    const current = receipt ? previous : { ...previous, name: body.name, bio: body.bio, pronouns: body.pronouns,
      photoAssetId: body.photoAssetId, version: previous.version + 1 };
    states.set(userId, current);
    const appliedVersion = receipt?.version ?? current.version;
    receipts.set(key, { body: JSON.stringify(body), version: appliedVersion });
    if (lose) { lose = false; throw new AuthConnectionError('CONNECTION_UNAVAILABLE'); }
    return { operationId: body.operationId, appliedVersion, replayed: !!receipt, current };
  });
  const connection: Pick<ReturnType<typeof createConnectedAuthSource>, 'accountApi'> = {
    accountApi(userId) {
      const generation = epoch;
      const assertCurrent = () => { if (owner !== userId || epoch !== generation) throw new AuthConnectionError('CANCELLED'); };
      assertCurrent();
      return { assertCurrent, async request(path, input) { assertCurrent(); const value = await handler(userId, path, input); assertCurrent(); return value; } };
    },
  };
  const vault = { read: jest.fn(async () => stored), write: jest.fn(async (value: string | null) => { stored = value; }) };
  const make = () => createConnectedProfileSource(connection, vault, () => id(++sequence));
  return { make, source: make(), handler, vault, states, receipts, getStored: () => stored,
    lose() { lose = true; }, switchAccount(userId: string) { owner = userId; epoch++; },
    advance() { states.set(id(1), { ...states.get(id(1))!, name: '다른 기기의 최신', version: 4 }); } };
}
it('본인 프로필을 조회하고 전체 snapshot 저장에서 미표시 사진 ID와 대명사 순서를 보존한다', async () => {
  const f = fixture(); expect(await f.source.readProfile(id(1))).toMatchObject({ version: 1, photo: null });
  expect(f.vault.write).not.toHaveBeenCalled();
  expect(await f.source.saveProfile({ userId: id(1), commandId: 1, expectedVersion: 1, fields: fields('  새  이름 ') }))
    .toMatchObject({ name: '새 이름', version: 2, replayed: false });
  expect(f.handler.mock.calls[1]?.[2]?.body).toEqual({ operationId: id(101), expectedVersion: 1,
    name: '새 이름', bio: '소개', pronouns: ['he', 'him'], photoAssetId: id(8) });
  expect(f.getStored()).toBeNull();
});
it('응답 유실 재시도는 같은 ID·본문으로 당시 적용 버전과 현재 프로필을 복구한다', async () => {
  const f = fixture(); await f.source.readProfile(id(1)); f.lose();
  const input = { userId: id(1), commandId: 1, expectedVersion: 1, fields: fields() };
  await expect(f.source.saveProfile(input)).rejects.toThrow(); f.advance();
  expect(await f.source.saveProfile({ ...input, commandId: 2 })).toMatchObject({ name: '다른 기기의 최신', version: 4, replayed: true });
  expect(f.handler.mock.calls[1]?.[2]).toEqual(f.handler.mock.calls[2]?.[2]);
  expect(f.receipts.size).toBe(1); expect(f.getStored()).toBeNull();
});
it('앱 재시작 뒤 조회는 본인의 미확정 명령을 먼저 확인하고 현재 원본을 읽는다', async () => {
  const f = fixture(); await f.source.readProfile(id(1)); f.lose();
  await expect(f.source.saveProfile({ userId: id(1), commandId: 1, expectedVersion: 1, fields: fields() })).rejects.toThrow();
  expect(await f.make().readProfile(id(1))).toMatchObject({ name: '새 이름', version: 2 });
  expect(f.receipts.size).toBe(1); expect(f.getStored()).toBeNull();
});
it('유실 뒤 다른 입력은 이전 명령만 복구하고 자동으로 새 버전을 붙여 덮어쓰지 않는다', async () => {
  const f = fixture(); await f.source.readProfile(id(1)); f.lose();
  await expect(f.source.saveProfile({ userId: id(1), commandId: 1, expectedVersion: 1, fields: fields() })).rejects.toThrow();
  await expect(f.source.saveProfile({ userId: id(1), commandId: 2, expectedVersion: 1, fields: fields('다른 입력') })).rejects.toThrow('reload-required');
  expect(f.states.get(id(1))?.name).toBe('새 이름'); expect(f.receipts.size).toBe(1);
});
it('다른 기기의 저장은 CAS 충돌이며 새 조회와 명시적 Save 후에만 변경한다', async () => {
  const f = fixture(); await f.source.readProfile(id(1)); f.advance();
  await expect(f.source.saveProfile({ userId: id(1), commandId: 1, expectedVersion: 1, fields: fields() })).rejects.toThrow('reload-required');
  expect(f.states.get(id(1))?.version).toBe(4); expect(f.getStored()).toBeNull();
  await f.source.readProfile(id(1));
  expect(await f.source.saveProfile({ userId: id(1), commandId: 2, expectedVersion: 4, fields: fields() })).toMatchObject({ version: 5 });
});
it('명령 저널 쓰기 실패는 HTTP 발송을 막고 비밀 토큰이나 인증값을 저널에 추가하지 않는다', async () => {
  const f = fixture(); await f.source.readProfile(id(1)); f.vault.write.mockRejectedValueOnce(new Error('storage'));
  await expect(f.source.saveProfile({ userId: id(1), commandId: 1, expectedVersion: 1, fields: fields() })).rejects.toThrow('storage');
  expect(f.handler).toHaveBeenCalledTimes(1); expect(f.receipts.size).toBe(0);
});
it('A의 미확정 명령은 B 조회로 보내거나 삭제하지 않고 A로 돌아왔을 때 복구한다', async () => {
  const f = fixture(); await f.source.readProfile(id(1)); f.lose();
  await expect(f.source.saveProfile({ userId: id(1), commandId: 1, expectedVersion: 1, fields: fields() })).rejects.toThrow();
  const journal = f.getStored(); f.switchAccount(id(2));
  expect(await f.source.readProfile(id(2))).toMatchObject({ userId: id(2), version: 1 });
  expect(f.getStored()).toBe(journal); f.switchAccount(id(1));
  expect(await f.source.readProfile(id(1))).toMatchObject({ version: 2 }); expect(f.getStored()).toBeNull();
});
it('A→B→A의 오래된 조회 응답을 폐기하고 다음 읽기의 현재 버전만 사용한다', async () => {
  const f = fixture(); const gate = deferred<unknown>();
  f.handler.mockReturnValueOnce(gate.promise);
  const read = f.source.readProfile(id(1)); await Promise.resolve(); await Promise.resolve();
  f.switchAccount(id(2)); f.switchAccount(id(1)); gate.resolve(f.states.get(id(1)));
  await expect(read).rejects.toThrow('CANCELLED');
  expect(await f.source.readProfile(id(1))).toMatchObject({ version: 1 });
});
it('타인 요청과 미연결 로컬 사진 저장은 HTTP를 보내지 않는다', async () => {
  const f = fixture(); expect(() => f.source.readProfile(id(2))).toThrow('CANCELLED');
  await f.source.readProfile(id(1));
  await expect(f.source.saveProfile({ userId: id(1), commandId: 1, expectedVersion: 1,
    fields: { ...fields(), photo: { id: 'local', uri: 'file:///synthetic.jpg', width: 1, height: 1 } } })).rejects.toThrow('photo-not-connected');
  expect(f.handler).toHaveBeenCalledTimes(1);
});
it.each([
  { userId: id(2) }, { version: 0 }, { version: Number.MAX_SAFE_INTEGER + 1 }, { name: '' },
  { name: '\ud800' }, { pronouns: ['he', 'he'] }, { pronouns: null }, { photoAssetId: 'file:///private' }, { updatedAt: null },
])('잘못된 서버 프로필은 성공이나 빈 값으로 바꾸지 않는다: %j', async patch => {
  const f = fixture(); f.handler.mockResolvedValueOnce({ ...f.states.get(id(1)), ...patch });
  await expect(f.source.readProfile(id(1))).rejects.toThrow('INVALID_RESPONSE'); expect(f.vault.write).not.toHaveBeenCalled();
});
it('503 조회 실패를 빈 프로필로 만들지 않는다', async () => {
  const f = fixture(); f.handler.mockRejectedValueOnce(new AuthConnectionError('WRITE_RETRY_REQUIRED', 503));
  await expect(f.source.readProfile(id(1))).rejects.toThrow('WRITE_RETRY_REQUIRED');
});
