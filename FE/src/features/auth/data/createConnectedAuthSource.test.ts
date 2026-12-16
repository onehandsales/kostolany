import { createConnectedAuthSource } from './createConnectedAuthSource';
import { AuthConnectionError, parseAuthConnection } from './authConnection';
import type { AuthGateway, AuthSession } from './supabaseAuthGateway';
import { createAuthStore } from '../createAuthStore';
import { createEmailAttempt } from '../createEmailAttempt';
import { deferred } from '../../feed/tests/helpers';
import { parseCurrentAccount, parseOnboarding } from './accountResponse';

const subject = '10000000-0000-4000-8000-000000000001';
const userId = '20000000-0000-4000-8000-000000000001';
const config = { authUrl: 'https://auth.example.test', apiOrigin: 'https://api.example.test', publishableKey: 'sb_publishable_example' };
const session: AuthSession = { subject, sessionId: '40000000-0000-4000-8000-000000000001', accessToken: 'access-secret', refreshToken: 'refresh-secret', expiresAt: 2000000 };
const ready = { state: 'ready', userId, accountKind: 'new', email: 'test@example.test',
  profile: { userId, name: '실제 계정', bio: '', pronouns: [], photoAssetId: null, version: 1 } };
const empty = { state: 'needsInitialization', userId: null, accountKind: null, email: ready.email, profile: null };

function fixture() {
  let sequence = 0; let persisted: string | null = null; let time = 1000;
  const gateway: AuthGateway = { requestCode: jest.fn(async () => undefined), verifyCode: jest.fn(async () => session),
    refresh: jest.fn(async () => ({ ...session, accessToken: 'new-access' })), validate: jest.fn(async () => undefined), logout: jest.fn(async () => undefined) };
  const fetcher = jest.fn<ReturnType<typeof fetch>, Parameters<typeof fetch>>(async () => new Response(JSON.stringify(ready), { status: 200 }));
  const vault = { read: jest.fn(async () => persisted), write: jest.fn(async (value: string | null) => { persisted = value; }) };
  const options = { config, gateway, vault, fetcher, now: () => time,
    newId: () => `30000000-0000-4000-8000-${String(++sequence).padStart(12, '0')}` };
  const connection = createConnectedAuthSource(options);
  return { ...connection, options, gateway, fetcher, vault, getSaved: () => persisted, setTime: (value: number) => { time = value; } };
}
async function candidate(f: ReturnType<typeof fixture>) {
  const email = f.auth.email!; const signal = new AbortController().signal;
  const attemptId = email.begin();
  const challenge = await email.request({ attemptId, email: ready.email, name: '실제 계정', joining: true }, signal);
  const id = await email.verify({ attemptId, challengeId: challenge.id, code: '123456' }, signal);
  return { id, challenge, signal };
}

it('실제 이메일은 fixture 제한 없이 검증하고 Auth subject와 다른 앱 UUID를 확정한다', async () => {
  const f = fixture(); const auth = createAuthStore(f.auth); auth.openLogin({ kind: 'profile' });
  const attempt = createEmailAttempt(auth.emailSource, auth, true); const stop = attempt.activate();
  attempt.input('name', '실제 계정'); attempt.input('email', ready.email); await attempt.request();
  expect(attempt.getSnapshot().challenge).toMatchObject({ mockCode: '', userId: '', expiresAt: 0 });
  attempt.input('code', '123456'); await attempt.verify();
  expect(auth.getSnapshot().user).toMatchObject({ id: userId, email: ready.email });
  expect(f.gateway.requestCode).toHaveBeenCalledWith(ready.email, true);
  expect(f.fetcher).toHaveBeenCalledTimes(1); stop();
});

it('초기화 응답을 잃으면 OTP 재검증 없이 같은 operation과 이름으로 복구한다', async () => {
  const f = fixture(); let calls = 0;
  f.fetcher.mockImplementation(async (_url, init) => {
    if (init?.method === 'PUT' && ++calls === 1) throw new Error('lost');
    return new Response(JSON.stringify(init?.method === 'PUT' ? ready : empty));
  });
  const input = await candidate(f);
  await expect(f.auth.signIn({ userId: input.id, scenario: 'success', provider: 'Email' })).rejects.toThrow();
  await f.auth.email!.verify({ attemptId: input.id, challengeId: input.challenge.id, code: '123456' }, input.signal);
  const result = await f.auth.signIn({ userId: input.id, scenario: 'success', provider: 'Email' });
  expect(result.status).toBe('success'); expect(f.gateway.verifyCode).toHaveBeenCalledTimes(1);
  const puts = f.fetcher.mock.calls.filter(([, init]) => init?.method === 'PUT');
  expect(puts).toHaveLength(2); expect(puts[0]?.[1]?.body).toBe(puts[1]?.[1]?.body);
});

it('앱 재실행은 보안 저장 후보를 검증하고 원래 bootstrap 명령을 복구한다', async () => {
  const f = fixture(); const input = await candidate(f);
  f.fetcher.mockResolvedValue(new Response(JSON.stringify(empty)));
  await expect(f.auth.signIn({ userId: input.id, scenario: 'success', provider: 'Email' })).rejects.toThrow();
  const original = f.getSaved();
  f.fetcher.mockImplementation(async (_url, init) => new Response(JSON.stringify(init?.method === 'PUT' ? ready : empty)));
  const restarted = createConnectedAuthSource(f.options);
  expect(await restarted.auth.restore!()).toMatchObject({ id: userId });
  expect(f.getSaved()).toBe(original); expect(f.gateway.validate).toHaveBeenCalledTimes(1);
});

it('닫은 인증의 늦은 검증 결과는 저장되거나 다음 계정 후보를 덮지 않는다', async () => {
  const f = fixture(); const pending = deferred<AuthSession>();
  jest.mocked(f.gateway.verifyCode).mockReturnValueOnce(pending.promise);
  const email = f.auth.email!; const signal = new AbortController().signal; const id = email.begin();
  const challenge = await email.request({ attemptId: id, email: ready.email, name: '', joining: false }, signal);
  const verify = email.verify({ attemptId: id, challengeId: challenge.id, code: '123456' }, signal);
  const rejection = expect(verify).rejects.toThrow('CANCELLED'); email.cancel(id);
  const current = await candidate(f); pending.resolve(session); await rejection;
  await f.auth.signIn({ userId: current.id, scenario: 'success', provider: 'Email' });
  expect(f.getUser()?.id).toBe(userId);
});

it('동시 갱신은 한 번만 송신하고 일시 장애는 보안 저장 세션을 지우지 않는다', async () => {
  const f = fixture(); const input = await candidate(f);
  await f.auth.signIn({ userId: input.id, scenario: 'success', provider: 'Email' }); f.setTime(session.expiresAt);
  const wait = deferred<AuthSession>(); jest.mocked(f.gateway.refresh).mockReturnValueOnce(wait.promise);
  const one = f.auth.refresh!(); const two = f.auth.refresh!();
  wait.reject(new AuthConnectionError('CONNECTION_UNAVAILABLE'));
  await expect(one).rejects.toThrow('CONNECTION_UNAVAILABLE'); await expect(two).rejects.toThrow('CONNECTION_UNAVAILABLE');
  expect(f.gateway.refresh).toHaveBeenCalledTimes(1); expect(f.getSaved()).not.toBeNull(); expect(f.getUser()).not.toBeNull();
});

it('확정된 갱신 만료는 현재 개인 세션과 저장 후보를 제거한다', async () => {
  const f = fixture(); const input = await candidate(f);
  await f.auth.signIn({ userId: input.id, scenario: 'success', provider: 'Email' });
  const listener = jest.fn(); f.auth.subscribeSession!(listener); f.setTime(session.expiresAt);
  jest.mocked(f.gateway.refresh).mockRejectedValue(new AuthConnectionError('SESSION_EXPIRED'));
  await expect(f.auth.refresh!()).rejects.toThrow('SESSION_EXPIRED');
  expect(listener).toHaveBeenCalledWith(null); expect(f.getSaved()).toBeNull(); expect(f.getUser()).toBeNull();
});

it('로그아웃 응답 유실은 저장 상태를 유지하고 갱신 없이 같은 세션의 해제를 재확인한다', async () => {
  const f = fixture(); const input = await candidate(f);
  await f.auth.signIn({ userId: input.id, scenario: 'success', provider: 'Email' });
  jest.mocked(f.gateway.logout).mockRejectedValueOnce(new AuthConnectionError('CONNECTION_UNAVAILABLE'));
  await expect(f.auth.signOut({ userId, scenario: 'success' })).rejects.toThrow();
  expect(f.getUser()?.id).toBe(userId); expect(JSON.parse(f.getSaved()!).logoutPending).toBe(true);
  await expect(f.auth.refresh!()).rejects.toThrow('SESSION_RECHECK_REQUIRED');
  expect(f.gateway.refresh).not.toHaveBeenCalled();
  const restarted = createConnectedAuthSource(f.options);
  expect(await restarted.auth.restore!()).toBeNull(); expect(f.getSaved()).toBeNull();
  expect(f.gateway.logout).toHaveBeenCalledTimes(2);
});

it('계정·온보딩 조회는 실제 응답만 사용하고 미연결 저장을 성공으로 만들지 않는다', async () => {
  const f = fixture(); const input = await candidate(f);
  await f.auth.signIn({ userId: input.id, scenario: 'success', provider: 'Email' });
  await expect(f.profile.readProfile(subject)).rejects.toThrow('CANCELLED');
  await expect(f.profile.readProfile(userId)).resolves.toMatchObject({ userId, name: ready.profile.name });
  await expect(f.onboarding.save(userId, { operationId: subject, expectedVersion: 0, step: 'welcome' }, new AbortController().signal))
    .rejects.toThrow('ONBOARDING_WRITE_NOT_CONNECTED');
});

it('미초기화 null 조합·다른 계정 프로필·잘못된 구성은 정상 응답으로 읽지 않는다', () => {
  expect(() => parseCurrentAccount({ ...empty, userId })).toThrow('INVALID_RESPONSE');
  expect(() => parseCurrentAccount({ ...ready, profile: { ...ready.profile, version: 0 } })).toThrow('INVALID_RESPONSE');
  expect(() => parseCurrentAccount({ ...ready, profile: { ...ready.profile, userId: subject } })).toThrow('INVALID_RESPONSE');
  expect(() => parseOnboarding({}, userId)).toThrow('INVALID_RESPONSE');
  expect(parseAuthConnection(config)).toEqual(config);
  expect(() => parseAuthConnection({ ...config, publishableKey: 'sb_secret_secret' })).toThrow('AUTH_NOT_CONFIGURED');
  expect(() => parseAuthConnection({ ...config, apiOrigin: 'https://api.example.test/private' })).toThrow('AUTH_NOT_CONFIGURED');
});

it('명시 로그아웃 완료는 기존 가입 진입을 유지하고 세션 이벤트와 중복 확정하지 않는다', async () => {
  const f = fixture(); const store = createAuthStore(f.auth); const stop = store.observeSession();
  store.openLogin({ kind: 'profile' }); const input = await candidate(f);
  await store.signIn(input.id, 'success', 'Email'); store.openLogout(); await store.signOut();
  expect(store.getSnapshot()).toMatchObject({ user: null, revision: 2, dialog: { kind: 'login', joining: true } }); stop?.();
});

it('bootstrap의 401 뒤에는 같은 명령을 한 번만 재전송한다', async () => {
  const f = fixture(); let writes = 0;
  f.fetcher.mockImplementation(async (_url, init) => new Response(JSON.stringify(init?.method !== 'PUT' ? empty
    : ++writes === 1 ? { code: 'AUTH_INVALID' } : ready), { status: init?.method === 'PUT' && writes === 1 ? 401 : 200 }));
  const input = await candidate(f); await f.auth.signIn({ userId: input.id, scenario: 'success', provider: 'Email' });
  expect(f.gateway.refresh).toHaveBeenCalledTimes(1);
  const puts = f.fetcher.mock.calls.filter(([, init]) => init?.method === 'PUT');
  expect(puts).toHaveLength(2); expect(puts[0]?.[1]?.body).toBe(puts[1]?.[1]?.body);
});

it('401 갱신 대기 중 닫고 같은 계정으로 다시 로그인해도 이전 payload를 재전송하지 않는다', async () => {
  const f = fixture(); const wait = deferred<AuthSession>();
  jest.mocked(f.gateway.refresh).mockReturnValueOnce(wait.promise);
  f.fetcher.mockResolvedValueOnce(new Response(JSON.stringify({ code: 'AUTH_INVALID' }), { status: 401 }));
  const old = await candidate(f); const pending = f.auth.signIn({ userId: old.id, scenario: 'success', provider: 'Email' });
  const rejection = expect(pending).rejects.toThrow('CANCELLED');
  while (!jest.mocked(f.gateway.refresh).mock.calls.length) await Promise.resolve();
  f.auth.cancelPending!(); const next = await candidate(f);
  await f.auth.signIn({ userId: next.id, scenario: 'success', provider: 'Email' }); wait.resolve(session); await rejection;
  expect(f.fetcher).toHaveBeenCalledTimes(2); expect(f.getUser()?.id).toBe(userId);
});

it('업무 503의 Retry-After 전에는 수동 복구도 재송신하지 않는다', async () => {
  const f = fixture(); const input = await candidate(f);
  f.fetcher.mockResolvedValueOnce(new Response(JSON.stringify({ code: 'WRITE_RETRY_REQUIRED' }), { status: 503, headers: { 'Retry-After': '60' } }));
  await expect(f.auth.signIn({ userId: input.id, scenario: 'success', provider: 'Email' })).rejects.toThrow('WRITE_RETRY_REQUIRED');
  await expect(f.auth.signIn({ userId: input.id, scenario: 'success', provider: 'Email' })).rejects.toThrow('API_UNAVAILABLE');
  expect(f.fetcher).toHaveBeenCalledTimes(1); f.setTime(61000);
  await expect(f.auth.signIn({ userId: input.id, scenario: 'success', provider: 'Email' })).resolves.toMatchObject({ status: 'success' });
  expect(f.fetcher).toHaveBeenCalledTimes(2);
});

it('인증 source 수명 종료 뒤 늦은 refresh는 보안 저장의 현재 세션을 덮지 않는다', async () => {
  const f = fixture(); const input = await candidate(f);
  await f.auth.signIn({ userId: input.id, scenario: 'success', provider: 'Email' });
  const previous = f.getSaved(); const wait = deferred<AuthSession>(); f.setTime(session.expiresAt);
  jest.mocked(f.gateway.refresh).mockReturnValueOnce(wait.promise);
  const pending = f.auth.refresh!(); const rejected = expect(pending).rejects.toThrow('CANCELLED');
  f.auth.cancelPending!(); wait.resolve({ ...session, accessToken: 'late-access' }); await rejected;
  expect(f.getSaved()).toBe(previous);
});

it('온보딩 인증 요청은 401 뒤 같은 명령을 한 번만 갱신 재전송한다', async () => {
  const f = fixture(); const input = await candidate(f);
  await f.auth.signIn({ userId: input.id, scenario: 'success', provider: 'Email' });
  f.fetcher.mockResolvedValueOnce(new Response(JSON.stringify({ code: 'UNAUTHORIZED' }), { status: 401 }))
    .mockResolvedValueOnce(new Response(JSON.stringify({ accepted: true })));
  const api = f.accountApi(userId); const body = { operationId: '30000000-0000-4000-8000-000000000099', expectedVersion: 0, nextStep: 'interests' };
  expect(await api.request('/v1/me/onboarding/transitions', { method: 'POST', body })).toEqual({ accepted: true });
  const writes = f.fetcher.mock.calls.filter(([, init]) => init?.method === 'POST');
  expect(writes).toHaveLength(2); expect(writes[0]?.[1]?.body).toBe(writes[1]?.[1]?.body);
  expect(f.gateway.refresh).toHaveBeenCalledTimes(1);
  await f.auth.signOut({ userId, scenario: 'success' });
  await expect(api.request('/v1/me/onboarding')).rejects.toThrow('CANCELLED');
});

it('업무 페이지는 1MiB 응답 경계를 적용하고 초과는 안전하게 거절한다', async () => {
  const f = fixture(); const input = await candidate(f); await f.auth.signIn({ userId: input.id, scenario: 'success', provider: 'Email' });
  const api = f.accountApi(userId);
  f.fetcher.mockResolvedValueOnce(new Response(JSON.stringify({ bio: '가'.repeat(100000) })));
  expect((await api.request('/v1/recommendations') as { bio: string }).bio).toHaveLength(100000);
  f.fetcher.mockResolvedValueOnce(new Response(JSON.stringify({ bio: '가'.repeat(400000) })));
  await expect(api.request('/v1/recommendations')).rejects.toThrow('INVALID_RESPONSE');
});
