export type AuthConnection = Readonly<{ authUrl: string; publishableKey: string; apiOrigin: string }>;

// 공개 설정에도 서버 비밀 키나 임의 경로가 섞이지 않도록 연결 경계를 먼저 검사한다.
export function parseAuthConnection(input: {
  authUrl?: string; publishableKey?: string; apiOrigin?: string;
}, allowLoopback = false): AuthConnection {
  function origin(value: string | undefined): string {
    if (!value || value.includes('${')) throw new Error('AUTH_NOT_CONFIGURED');
    const url = new URL(value);
    if (url.username || url.password || url.search || url.hash || !['', '/'].includes(url.pathname)
      || !(url.protocol === 'https:' || allowLoopback && url.protocol === 'http:'
        && ['localhost', '127.0.0.1', '[::1]'].includes(url.hostname))) throw new Error('AUTH_NOT_CONFIGURED');
    return url.origin;
  }
  const authUrl = origin(input.authUrl);
  const apiOrigin = origin(input.apiOrigin);
  const publishableKey = input.publishableKey ?? '';
  if (!/^sb_publishable_[A-Za-z0-9_-]+$/u.test(publishableKey)) throw new Error('AUTH_NOT_CONFIGURED');
  return { authUrl, apiOrigin, publishableKey };
}

export class AuthConnectionError extends Error {
  constructor(readonly code: string, readonly status = 0, readonly retryAfterSeconds: number | null = null) {
    super(code);
  }
}

// 네트워크 실패와 공급자 원문을 분리하고 응답 본문 수신까지 한 번의 기한으로 제한한다.
export function createAuthFetch(fetcher: typeof fetch, timeoutMs = 10000, maxResponseBytes = 262144): typeof fetch {
  return async (input, init) => {
    const controller = new AbortController();
    let rejectDeadline: (error: AuthConnectionError) => void = () => {};
    const deadline = new Promise<never>((_resolve, reject) => { rejectDeadline = reject; });
    const abort = () => { controller.abort(); rejectDeadline(new AuthConnectionError('CONNECTION_UNAVAILABLE')); };
    init?.signal?.addEventListener('abort', abort, { once: true });
    if (init?.signal?.aborted) controller.abort();
    const timer = setTimeout(abort, timeoutMs);
    try {
      return await Promise.race([deadline, (async () => {
        const response = await fetcher(input, { ...init, signal: controller.signal, redirect: 'error', cache: 'no-store' });
        if (Number(response.headers.get('Content-Length')) > maxResponseBytes) throw new AuthConnectionError('INVALID_RESPONSE');
        const body = await response.text();
        let bytes = 0;
        for (const point of body) {
          const value = point.codePointAt(0)!;
          bytes += value <= 0x7f ? 1 : value <= 0x7ff ? 2 : value <= 0xffff ? 3 : 4;
          if (bytes > maxResponseBytes) throw new AuthConnectionError('INVALID_RESPONSE');
        }
        return new Response(response.status === 204 ? null : body, { status: response.status, headers: response.headers });
      })()]);
    } catch (error) {
      if (error instanceof AuthConnectionError) throw error;
      throw new AuthConnectionError('CONNECTION_UNAVAILABLE');
    } finally {
      controller.abort();
      clearTimeout(timer);
      init?.signal?.removeEventListener('abort', abort);
    }
  };
}
