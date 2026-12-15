import { createSupabaseAuthGateway, type AuthSession } from './supabaseAuthGateway';

const config = { authUrl: 'https://auth.example.test', apiOrigin: 'https://api.example.test', publishableKey: 'sb_publishable_synthetic' };
const subject = '10000000-0000-4000-8000-000000000001';
const sessionId = '20000000-0000-4000-8000-000000000001';
function token(id = sessionId) {
  return ['header', JSON.stringify({ iss: `${config.authUrl}/auth/v1`, sub: subject, session_id: id, role: 'authenticated' }), 'signature']
    .map(value => Buffer.from(value).toString('base64url')).join('.');
}
function sessionBody(id = sessionId) {
  return { access_token: token(id), refresh_token: 'synthetic-refresh', token_type: 'bearer', expires_in: 3600,
    expires_at: Math.floor(Date.now() / 1000) + 3600, user: { id: subject, email: 'synthetic@example.test' } };
}
const previous: AuthSession = { subject, sessionId, accessToken: token(), refreshToken: 'synthetic-refresh', expiresAt: 1 };

it('공식 SDK는 로그인과 가입의 생성 허용을 분리하고 검증 후보에 같은 세션을 결속한다', async () => {
  const calls: { url: string; init?: RequestInit }[] = [];
  const fetcher: typeof fetch = async (url, init) => {
    calls.push({ url: String(url), init });
    return new Response(JSON.stringify(String(url).endsWith('/verify') ? sessionBody() : {}), { headers: { 'Content-Type': 'application/json' } });
  };
  const gateway = createSupabaseAuthGateway(config, fetcher);
  await gateway.requestCode('synthetic@example.test', false); await gateway.requestCode('synthetic@example.test', true);
  expect(JSON.parse(String(calls[0]?.init?.body)).create_user).toBe(false);
  expect(JSON.parse(String(calls[1]?.init?.body)).create_user).toBe(true);
  expect(await gateway.verifyCode('synthetic@example.test', '123456')).toMatchObject({ subject, sessionId });
  expect(calls).toHaveLength(3);
});

it('같은 계정의 다른 Auth 세션으로 갱신하면 기존 명령에 새 bearer를 사용하지 않는다', async () => {
  const fetcher = jest.fn<ReturnType<typeof fetch>, Parameters<typeof fetch>>(async () => new Response(JSON.stringify(sessionBody('20000000-0000-4000-8000-000000000002'))));
  await expect(createSupabaseAuthGateway(config, fetcher).refresh(previous)).rejects.toThrow('SESSION_EXPIRED');
  expect(fetcher).toHaveBeenCalledTimes(1);
});

it('일시 갱신 실패는 자동으로 다시 송신하지 않고 429의 허용 시각을 지킨다', async () => {
  jest.useFakeTimers();
  try {
    const fetcher = jest.fn<ReturnType<typeof fetch>, Parameters<typeof fetch>>(async () => new Response('{}', { status: 429, headers: { 'Retry-After': '2' } }));
    const gateway = createSupabaseAuthGateway(config, fetcher);
    await expect(gateway.refresh(previous)).rejects.toThrow('RATE_LIMITED');
    await expect(gateway.refresh(previous)).rejects.toThrow('RATE_LIMITED'); expect(fetcher).toHaveBeenCalledTimes(1);
    await jest.advanceTimersByTimeAsync(2000); fetcher.mockResolvedValueOnce(new Response(JSON.stringify(sessionBody())));
    await expect(gateway.refresh(previous)).resolves.toMatchObject({ subject, sessionId }); expect(fetcher).toHaveBeenCalledTimes(2);
  } finally { jest.useRealTimers(); }
});

it('로그아웃 거절만으로 제거하지 않고 현재 사용자 조회가 확정 만료인 때만 완료한다', async () => {
  const calls: string[] = [];
  const fetcher: typeof fetch = async url => {
    calls.push(String(url));
    return new Response(JSON.stringify({ code: 'bad_jwt', msg: 'synthetic rejection' }), { status: 401 });
  };
  await expect(createSupabaseAuthGateway(config, fetcher).logout(previous)).resolves.toBeUndefined();
  expect(calls).toEqual([`${config.authUrl}/auth/v1/logout?scope=local`, `${config.authUrl}/auth/v1/user`]);
  const unavailable: typeof fetch = async url => new Response('{}', { status: String(url).includes('/logout') ? 401 : 503 });
  await expect(createSupabaseAuthGateway(config, unavailable).logout(previous)).rejects.toThrow('CONNECTION_UNAVAILABLE');
});

it('현행 공급자의 code 필드가 refresh 원본 부재를 확인하면 세션 만료로 구분한다', async () => {
  const fetcher: typeof fetch = async () => new Response(JSON.stringify({ code: 'refresh_token_not_found', message: 'synthetic' }), { status: 400 });
  await expect(createSupabaseAuthGateway(config, fetcher).refresh(previous)).rejects.toThrow('SESSION_EXPIRED');
  const unavailable: typeof fetch = async () => new Response(JSON.stringify({ code: 'refresh_token_not_found' }), { status: 503 });
  await expect(createSupabaseAuthGateway(config, unavailable).refresh(previous)).rejects.toThrow('CONNECTION_UNAVAILABLE');
});
