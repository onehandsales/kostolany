import type { EmailAuthSource, EmailChallenge, EmailRequest } from '../emailAuthSource';
import type { AuthSource, AuthUser } from '../types';
import type { OnboardingSource } from '../../onboarding/onboardingSource';
import type { ProfileSource } from '../../profile/types';
import { AuthConnectionError, createAuthFetch, type AuthConnection } from './authConnection';
import { parseCurrentAccount, parseOnboarding, record, uuidPattern, type CurrentAccount } from './accountResponse';
import { parseAuthSession, type AuthGateway, type AuthSession } from './supabaseAuthGateway';
import type { AuthSessionVault } from './authSessionVault';

type SavedSession = {
  version: 1; session: AuthSession; bootstrap: { operationId: string; initialName?: string }; logoutPending: boolean;
};
type Attempt = { generation: number; input?: EmailRequest; challenge?: EmailChallenge; candidate?: SavedSession };

// 인증 후보와 앱 계정을 분리하고 현재 시도만 저장·복원·업무 응답을 반영하도록 조율한다.
export function createConnectedAuthSource(options: {
  config: AuthConnection; gateway: AuthGateway; vault: AuthSessionVault; newId: () => string;
  fetcher?: typeof fetch; now?: () => number;
}) {
  const { gateway, vault, newId } = options;
  const now = options.now ?? Date.now;
  const http = createAuthFetch(options.fetcher ?? fetch, 10000, 1048576);
  const attempts = new Map<string, Attempt>();
  const listeners = new Set<(user: AuthUser | null) => void>();
  let epoch = 0;
  let saved: SavedSession | null = null;
  let account: Extract<CurrentAccount, { state: 'ready' }> | null = null;
  let persistence = Promise.resolve();
  let refreshWork: { epoch: number; promise: Promise<void> } | null = null;
  let restoreWork: { epoch: number; promise: Promise<AuthUser | null> } | null = null;
  let refreshAfter = 0;
  let apiRetryAt = 0;
  function current(generation: number) {
    if (generation !== epoch) throw new AuthConnectionError('CANCELLED');
  }
  function persist(generation: number, value: SavedSession | null) {
    const task = persistence.then(async () => {
      current(generation);
      await vault.write(value ? JSON.stringify(value) : null);
      current(generation);
    });
    persistence = task.catch(() => undefined);
    return task;
  }
  function user(): AuthUser | null {
    return account ? { id: account.userId, name: account.profile.name, email: account.email, accountKind: account.accountKind } : null;
  }
  async function expire(generation: number) {
    current(generation); epoch++; saved = null; account = null;
    listeners.forEach(listener => listener(null));
    await persist(epoch, null);
  }
  async function refresh(force = false) {
    const generation = epoch; const previous = saved;
    if (!previous || previous.logoutPending) throw new AuthConnectionError('SESSION_RECHECK_REQUIRED');
    if (!force && previous.session.expiresAt > now() + 30000) return;
    if (refreshWork?.epoch === generation) return refreshWork.promise;
    if (now() < refreshAfter) throw new AuthConnectionError('CONNECTION_UNAVAILABLE');
    const promise = (async () => {
      try {
        const session = await gateway.refresh(previous.session);
        current(generation);
        if (session.subject !== previous.session.subject || session.sessionId !== previous.session.sessionId) throw new AuthConnectionError('SESSION_EXPIRED');
        const next = { ...previous, session };
        await persist(generation, next); saved = next; refreshAfter = 0;
      } catch (error) {
        if (error instanceof AuthConnectionError && error.code === 'SESSION_EXPIRED' && generation === epoch) await expire(generation);
        else if (generation === epoch) refreshAfter = now() + Math.max(30000,
          error instanceof AuthConnectionError ? (error.retryAfterSeconds ?? 0) * 1000 : 0);
        throw error;
      }
    })();
    refreshWork = { epoch: generation, promise };
    try { await promise; } finally { if (refreshWork?.promise === promise) refreshWork = null; }
  }
  async function request(path: string, body?: object, method = body ? 'PUT' : 'GET', signal?: AbortSignal) {
    const generation = epoch;
    if (now() < apiRetryAt) throw new AuthConnectionError('API_UNAVAILABLE', 503, Math.ceil((apiRetryAt - now()) / 1000));
    await refresh(); current(generation);
    if (!saved) throw new AuthConnectionError('SESSION_EXPIRED');
    const send = () => http(`${options.config.apiOrigin}${path}`, {
      method, signal, headers: { Authorization: `Bearer ${saved?.session.accessToken}`,
        ...(body ? { 'Content-Type': 'application/json' } : {}) }, body: body ? JSON.stringify(body) : undefined,
    });
    let response = await send();
    current(generation);
    if (response.status === 401) {
      await refresh(true); current(generation);
      response = await send();
    }
    current(generation);
    if (response.status === 429 || response.status === 503) {
      const retry = response.headers.get('Retry-After');
      const delay = retry && /^\d+$/u.test(retry) ? Number(retry) * 1000 : retry ? Date.parse(retry) - now() : 0;
      if (Number.isFinite(delay) && delay > 0) apiRetryAt = now() + delay;
    }
    const value: unknown = await response.json();
    if (!response.ok) {
      const error = record(value);
      const code = typeof error.code === 'string' && /^[A-Z_]{1,80}$/u.test(error.code) ? error.code : 'API_UNAVAILABLE';
      throw new AuthConnectionError(code, response.status);
    }
    return value;
  }
  async function resolveAccount(generation: number): Promise<AuthUser> {
    let result = parseCurrentAccount(await request('/v1/me'));
    current(generation);
    if (result.state === 'needsInitialization') {
      if (!saved) throw new AuthConnectionError('SESSION_EXPIRED');
      result = parseCurrentAccount(await request('/v1/me/bootstrap', saved.bootstrap));
    }
    current(generation);
    if (result.state !== 'ready') throw new AuthConnectionError('INVALID_RESPONSE');
    account = result;
    return { id: result.userId, name: result.profile.name, email: result.email, accountKind: result.accountKind };
  }
  function live(attemptId: string, signal: AbortSignal): Attempt {
    const attempt = attempts.get(attemptId);
    if (!attempt || attempt.generation !== epoch || signal.aborted) throw new AuthConnectionError('CANCELLED');
    return attempt;
  }
  const email: EmailAuthSource = {
    mode: 'connected',
    begin() {
      const id = newId(); epoch++;
      account = null;
      apiRetryAt = 0; refreshAfter = 0;
      attempts.clear(); attempts.set(id, { generation: epoch }); return id;
    },
    cancel(attemptId) {
      const attempt = attempts.get(attemptId); attempts.delete(attemptId);
      if (attempt?.generation === epoch && !account) {
        epoch++; saved = null;
        void persist(epoch, null).catch(() => undefined);
      }
    },
    async request(input, signal) {
      const attempt = live(input.attemptId, signal);
      const emailAddress = input.email.trim();
      if (!emailAddress || emailAddress.length > 1024 || input.joining && (!input.name.trim() || input.name.length > 40)) {
        throw new AuthConnectionError('INVALID_INPUT');
      }
      attempt.challenge = undefined; attempt.candidate = undefined;
      await gateway.requestCode(emailAddress, input.joining);
      live(input.attemptId, signal);
      // 기존 화면의 모의 필드는 실제 계정·코드·TTL 근거로 채우거나 표시하지 않는다.
      const challenge: EmailChallenge = { id: newId(), attemptId: input.attemptId, userId: '',
        email: emailAddress, expiresAt: 0, mockCode: '' };
      attempt.input = { ...input, email: emailAddress }; attempt.challenge = challenge;
      return challenge;
    },
    async verify(input, signal) {
      const attempt = live(input.attemptId, signal);
      if (!attempt.input || attempt.challenge?.id !== input.challengeId || !/^\d{6}$/u.test(input.code)) throw new AuthConnectionError('INVALID_CODE');
      // 초기화 재시도는 이미 검증한 후보를 사용하며 소비한 OTP를 다시 보내지 않는다.
      if (!attempt.candidate) {
        const session = await gateway.verifyCode(attempt.input.email, input.code);
        live(input.attemptId, signal);
        attempt.candidate = { version: 1, session, logoutPending: false,
          bootstrap: { operationId: newId(), ...(attempt.input.joining ? { initialName: attempt.input.name } : {}) } };
      }
      return input.attemptId;
    },
  };
  const auth: AuthSource = {
    mode: 'connected', email,
    cancelPending() {
      const hadAttempt = attempts.size > 0;
      epoch++; attempts.clear();
      if (account || saved?.logoutPending) return;
      if (hadAttempt) { saved = null; void persist(epoch, null).catch(() => undefined); }
      // 앱 재시작의 복원 정리는 저장된 세션을 지우지 않으며 명시 이메일 취소가 후보를 폐기한다.
    },
    async signIn({ userId: attemptId, provider }) {
      if (provider !== 'Email') throw new AuthConnectionError('PROVIDER_NOT_CONNECTED');
      const attempt = attempts.get(attemptId);
      if (!attempt?.candidate) throw new AuthConnectionError('SESSION_EXPIRED');
      current(attempt.generation);
      if (saved?.bootstrap.operationId !== attempt.candidate.bootstrap.operationId) saved = attempt.candidate;
      await persist(attempt.generation, saved);
      const result = await resolveAccount(attempt.generation);
      return { status: 'success', user: result };
    },
    async signOut({ userId }) {
      if (!saved || account?.userId !== userId) throw new AuthConnectionError('SESSION_EXPIRED');
      const generation = ++epoch;
      saved = { ...saved, logoutPending: true };
      await persist(generation, saved);
      await gateway.logout(saved.session); current(generation);
      await persist(generation, null); saved = null; account = null; attempts.clear(); refreshAfter = 0;
      // 명시 로그아웃의 화면 전이는 호출한 store가 한 번만 확정한다.
    },
    restore() {
      if (restoreWork?.epoch === epoch) return restoreWork.promise;
      const generation = epoch;
      const work = (async () => {
        await persistence;
        const raw = await vault.read(); current(generation);
        if (!raw) return null;
        const value = record(JSON.parse(raw)); const bootstrap = record(value.bootstrap);
        if (value.version !== 1 || typeof value.logoutPending !== 'boolean'
          || typeof bootstrap.operationId !== 'string' || !uuidPattern.test(bootstrap.operationId)
          || bootstrap.initialName !== undefined && (typeof bootstrap.initialName !== 'string' || bootstrap.initialName.length > 40)) {
          throw new AuthConnectionError('SESSION_STORAGE_INVALID');
        }
        saved = { version: 1, session: parseAuthSession(value.session), logoutPending: value.logoutPending,
          bootstrap: { operationId: bootstrap.operationId, ...(typeof bootstrap.initialName === 'string' ? { initialName: bootstrap.initialName } : {}) } };
        if (saved.logoutPending) {
          await gateway.logout(saved.session); current(generation);
          await persist(generation, null); saved = null; account = null; return null;
        }
        await refresh(); current(generation);
        if (!saved) return null;
        try { await gateway.validate(saved.session); } catch (error) {
          if (error instanceof AuthConnectionError && error.code === 'SESSION_EXPIRED') await expire(generation);
          throw error;
        }
        return resolveAccount(generation);
      })();
      restoreWork = { epoch: generation, promise: work };
      void work.finally(() => { if (restoreWork?.promise === work) restoreWork = null; }).catch(() => undefined);
      return work;
    },
    async refresh() { if (account) await refresh(); },
    subscribeSession(listener) { listeners.add(listener); return () => { listeners.delete(listener); }; },
  };
  const onboarding: OnboardingSource = {
    async read(userId, signal) {
      const generation = epoch;
      if (account?.userId !== userId || signal.aborted) throw new AuthConnectionError('CANCELLED');
      const value = await request('/v1/me/onboarding'); current(generation);
      if (signal.aborted) throw new AuthConnectionError('CANCELLED');
      return parseOnboarding(value, userId);
    },
    async save() { throw new AuthConnectionError('ONBOARDING_WRITE_NOT_CONNECTED'); },
  };
  const profile: ProfileSource = {
    async readProfile(userId) {
      const generation = epoch;
      if (account?.userId !== userId) throw new AuthConnectionError('CANCELLED');
      const value = parseCurrentAccount(await request('/v1/me')); current(generation);
      if (value.state !== 'ready' || value.userId !== userId) throw new AuthConnectionError('INVALID_RESPONSE');
      // 사진 접근 연결 전에는 미조회 사진을 임의 URL이나 다른 계정의 fixture로 대체하지 않는다.
      return { userId, name: value.profile.name, bio: value.profile.bio, pronouns: value.profile.pronouns, photo: null };
    },
    async saveProfile() { throw new AuthConnectionError('PROFILE_WRITE_NOT_CONNECTED'); },
  };
  // 호출을 만든 인증 세대를 고정해 대기 중 계정이 바뀌어도 새 계정으로 보내지 않는다.
  function accountApi(userId: string) {
    const generation = epoch;
    const assertCurrent = () => {
      current(generation);
      if (account?.userId !== userId || saved?.logoutPending) throw new AuthConnectionError('CANCELLED');
    };
    assertCurrent();
    return { assertCurrent, async request(path: string, input?: { method: 'POST' | 'PUT'; body: object }, signal?: AbortSignal) {
      assertCurrent();
      if (signal?.aborted) throw new AuthConnectionError('CANCELLED');
      const value = await request(path, input?.body, input?.method ?? 'GET', signal);
      assertCurrent();
      if (signal?.aborted) throw new AuthConnectionError('CANCELLED');
      return value;
    } };
  }
  return { auth, onboarding, profile, getUser: user, accountApi };
}
