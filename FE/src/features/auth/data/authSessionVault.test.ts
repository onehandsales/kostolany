import { createAuthSessionVault, type SecretStorage } from './authSessionVault';
import { createAuthFetch } from './authConnection';

function fixture() {
  const values = new Map<string, string>(); let sequence = 0;
  const storage: SecretStorage = { get: jest.fn(async key => values.get(key) ?? null),
    set: jest.fn(async (key, value) => { values.set(key, value); }),
    remove: jest.fn(async key => { values.delete(key); }) };
  return { values, storage, vault: createAuthSessionVault(storage, 'test.auth', () => `generation-${++sequence}`) };
}
it('큰 세션과 보조평면 문자는 작은 보안 저장 항목으로 복원하고 해제 때 원문을 제거한다', async () => {
  const f = fixture(); const value = JSON.stringify({ token: 'x'.repeat(5000), name: '독자🌏'.repeat(700) });
  await f.vault.write(value); expect(await f.vault.read()).toBe(value);
  for (const part of f.values.values()) expect(Buffer.byteLength(part, 'utf8')).toBeLessThanOrEqual(2048);
  await f.vault.write(null); expect(await f.vault.read()).toBeNull(); expect(f.values.size).toBe(0);
});
it('새 세션 일부 기록 실패는 이전 세션 포인터를 유지하고 임시 조각을 정리한다', async () => {
  const f = fixture(); await f.vault.write('previous');
  jest.mocked(f.storage.set).mockRejectedValueOnce(new Error('native failure'));
  await expect(f.vault.write('next')).rejects.toThrow('SESSION_STORAGE_UNAVAILABLE');
  expect(await f.vault.read()).toBe('previous');
  expect([...f.values.keys()].some(key => key.includes('generation-2'))).toBe(false);
});
it('동시 저장·삭제는 순서대로 확정하고 부분 손상을 guest 성공으로 숨기지 않는다', async () => {
  const f = fixture(); await Promise.all([f.vault.write('A'), f.vault.write('B'), f.vault.write(null)]);
  expect(await f.vault.read()).toBeNull();
  await f.vault.write('last'); f.values.delete('test.auth.generation-3.0');
  await expect(f.vault.read()).rejects.toThrow('SESSION_STORAGE_INVALID');
});
it('지연 본문과 timeout은 연결 오류이고 공급자 URL이나 원문을 오류에 넣지 않는다', async () => {
  const fetcher: typeof fetch = async () => { throw new Error('https://secret.example.test/token?private=value'); };
  await expect(createAuthFetch(fetcher)('https://example.test')).rejects.toThrow('CONNECTION_UNAVAILABLE');
  const large: typeof fetch = async () => new Response('x'.repeat(262145));
  await expect(createAuthFetch(large)('https://example.test')).rejects.toThrow('INVALID_RESPONSE');
});

it('포인터 확정 뒤 이전 조각 정리 실패는 이미 저장한 갱신 세션을 실패로 되돌리지 않는다', async () => {
  const f = fixture(); await f.vault.write('old');
  jest.mocked(f.storage.remove).mockRejectedValueOnce(new Error('cleanup failure'));
  await expect(f.vault.write('rotated')).resolves.toBeUndefined();
  expect(await f.vault.read()).toBe('rotated');
});

it('중단 신호를 무시하는 본문 수신도 전체 호출 기한에서 끝낸다', async () => {
  jest.useFakeTimers();
  try {
    const response = new Response('{}'); jest.spyOn(response, 'text').mockReturnValue(new Promise(() => {}));
    const fetcher: typeof fetch = async () => response;
    const pending = expect(createAuthFetch(fetcher, 100)('https://example.test')).rejects.toThrow('CONNECTION_UNAVAILABLE');
    await jest.advanceTimersByTimeAsync(100); await pending;
  } finally { jest.useRealTimers(); }
}, 1500);

it('이전 실행이 남긴 부분 세션은 재시작 때 활성 포인터와 구별해 제거한다', async () => {
  const f = fixture(); await f.vault.write('old');
  f.values.set('test.auth.pending', JSON.stringify({ previous: { id: 'generation-1', count: 1 }, next: { id: 'abandoned', count: 2 } }));
  f.values.set('test.auth.abandoned.0', 'partial-secret');
  const restarted = createAuthSessionVault(f.storage, 'test.auth', () => 'restarted');
  expect(await restarted.read()).toBe('old'); expect(f.values.has('test.auth.abandoned.0')).toBe(false);
  expect(f.values.has('test.auth.pending')).toBe(false);
});
