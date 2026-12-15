import { AuthClient } from '@supabase/auth-js';
import { AuthConnectionError, createAuthFetch, type AuthConnection } from './authConnection';
import { record, uuidPattern } from './accountResponse';

export type AuthSession = Readonly<{ subject: string; sessionId: string; accessToken: string; refreshToken: string; expiresAt: number }>;
export type AuthGateway = {
  requestCode: (email: string, joining: boolean) => Promise<void>;
  verifyCode: (email: string, code: string) => Promise<AuthSession>;
  refresh: (session: AuthSession) => Promise<AuthSession>;
  validate: (session: AuthSession) => Promise<void>;
  logout: (session: AuthSession) => Promise<void>;
};

export function parseAuthSession(value: unknown): AuthSession {
  const row = record(value);
  if (typeof row.subject !== 'string' || !uuidPattern.test(row.subject)
    || typeof row.accessToken !== 'string' || !row.accessToken || row.accessToken.length > 32768
    || typeof row.refreshToken !== 'string' || !row.refreshToken || row.refreshToken.length > 8192
    || typeof row.sessionId !== 'string' || !uuidPattern.test(row.sessionId)
    || typeof row.expiresAt !== 'number' || !Number.isSafeInteger(row.expiresAt) || row.expiresAt <= 0) {
    throw new AuthConnectionError('INVALID_RESPONSE');
  }
  return { subject: row.subject, sessionId: row.sessionId, accessToken: row.accessToken, refreshToken: row.refreshToken, expiresAt: row.expiresAt };
}
// JWT 내용은 요청 수명 결속에만 사용하며 실제 권한은 Auth와 Spring의 서명 검증이 판단한다.
function sessionResponse(value: unknown, issuer: string): AuthSession {
  const row = record(value); const user = record(row.user);
  if (typeof row.access_token !== 'string' || row.access_token.length > 32768) throw new AuthConnectionError('INVALID_RESPONSE');
  let claims: Record<string, unknown>;
  try {
    const segments = row.access_token.split('.');
    if (segments.length !== 3 || !/^[A-Za-z0-9_-]+$/u.test(segments[1]!)) throw new Error();
    const part = segments[1]!.replace(/-/gu, '+').replace(/_/gu, '/');
    const binary = atob(part.padEnd(Math.ceil(part.length / 4) * 4, '='));
    claims = record(JSON.parse(decodeURIComponent(Array.from(binary, c => `%${c.charCodeAt(0).toString(16).padStart(2, '0')}`).join(''))));
  } catch { throw new AuthConnectionError('INVALID_RESPONSE'); }
  if (claims.iss !== issuer || claims.sub !== user.id || claims.role !== 'authenticated' || claims.is_anonymous === true) {
    throw new AuthConnectionError('INVALID_RESPONSE');
  }
  const expiresAt = typeof row.expires_at === 'number' ? row.expires_at * 1000
    : typeof row.expires_in === 'number' ? Date.now() + row.expires_in * 1000 : null;
  return parseAuthSession({ subject: user.id, sessionId: claims.session_id, accessToken: row.access_token, refreshToken: row.refresh_token, expiresAt });
}

// SDK의 자동 전역 세션 반영을 끄고 검증된 후보를 현재 앱 시도에서만 승격한다.
export function createSupabaseAuthGateway(config: AuthConnection, fetcher: typeof fetch = fetch): AuthGateway {
  const bounded = createAuthFetch(fetcher);
  let retryAt = 0;
  let retryStatus = 429;
  function cooldown(): never {
    throw new AuthConnectionError(retryStatus === 429 ? 'RATE_LIMITED' : 'CONNECTION_UNAVAILABLE', retryStatus, Math.max(1, Math.ceil((retryAt - Date.now()) / 1000)));
  }
  const http: typeof fetch = async (url, init) => {
    if (Date.now() < retryAt) cooldown();
    const response = await bounded(url, init);
    if (response.status === 429 || response.status === 503 && response.headers.has('Retry-After')) {
      const value = response.headers.get('Retry-After');
      const delay = value && /^\d+$/u.test(value) ? Number(value) * 1000 : value ? Date.parse(value) - Date.now() : 60000;
      retryAt = Date.now() + (Number.isFinite(delay) && delay > 0 ? delay : 60000);
      retryStatus = response.status;
    }
    return response;
  };
  const headers = { apikey: config.publishableKey };
  const createClient = () => new AuthClient({ url: `${config.authUrl}/auth/v1`, headers, fetch: http,
    persistSession: false, autoRefreshToken: false, detectSessionInUrl: false, debug: false });
  function fail(status: number | undefined, code?: string): never {
    if (Date.now() < retryAt) cooldown();
    if (status === 429) throw new AuthConnectionError('RATE_LIMITED', 429);
    if (status && status >= 500) throw new AuthConnectionError('CONNECTION_UNAVAILABLE', status);
    if (status === 401 || status === 403 || ['refresh_token_not_found', 'refresh_token_already_used', 'session_not_found'].includes(code ?? '')) {
      throw new AuthConnectionError('SESSION_EXPIRED', status);
    }
    throw new AuthConnectionError(status && status < 500 ? 'AUTH_REJECTED' : 'CONNECTION_UNAVAILABLE', status);
  }
  return {
    async requestCode(email, joining) {
      const client = createClient();
      try {
        await client.initialize();
        const { error } = await client.signInWithOtp({ email, options: { shouldCreateUser: joining } });
        if (error) fail(error.status, error.code);
      } finally { await client.dispose(); }
    },
    async verifyCode(email, code) {
      const client = createClient();
      try {
        await client.initialize();
        const { data, error } = await client.verifyOtp({ email, token: code, type: 'email' });
        if (error) fail(error.status, error.code);
        return sessionResponse(data.session, `${config.authUrl}/auth/v1`);
      } finally { await client.dispose(); }
    },
    async validate(session) {
      const client = createClient();
      try {
        await client.initialize();
        const { data, error } = await client.getUser(session.accessToken);
        if (error) fail(error.status, error.code);
        if (data.user?.id !== session.subject) throw new AuthConnectionError('SESSION_EXPIRED');
      } finally { await client.dispose(); }
    },
    async refresh(session) {
      // SDK 내부의 반복 refresh 대신 한 번만 송신하고 회전 결과 유실은 동일 세션의 수동 복구에 남긴다.
      const response = await http(`${config.authUrl}/auth/v1/token?grant_type=refresh_token`, {
        method: 'POST', headers: { ...headers, 'Content-Type': 'application/json' },
        body: JSON.stringify({ refresh_token: session.refreshToken }),
      });
      if (!response.ok) {
        const body: unknown = await response.json();
        const error = record(body);
        fail(response.status, typeof error.code === 'string' ? error.code : typeof error.error_code === 'string' ? error.error_code : undefined);
      }
      const next = sessionResponse(await response.json(), `${config.authUrl}/auth/v1`);
      if (next.subject !== session.subject || next.sessionId !== session.sessionId) throw new AuthConnectionError('SESSION_EXPIRED');
      return next;
    },
    async logout(session) {
      const response = await http(`${config.authUrl}/auth/v1/logout?scope=local`, {
        method: 'POST', headers: { ...headers, Authorization: `Bearer ${session.accessToken}` },
      });
      if (response.status === 204) return;
      if (response.status === 401 || response.status === 403) {
        try { await this.validate(session); } catch (error) {
          if (error instanceof AuthConnectionError && error.code === 'SESSION_EXPIRED') return;
          throw error;
        }
      }
      fail(response.status);
    },
  };
}
