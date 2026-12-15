import { StrictMode } from 'react';
import { Pressable, Text } from 'react-native';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { act, fireEvent, render, screen, userEvent } from '@testing-library/react-native';
import { AuthProvider, useAuth } from './AuthProvider';
import { AuthDialogs } from './AuthDialogs';
import { AccountScreen } from './AccountScreen';
import { createConnectedAuthSource } from './data/createConnectedAuthSource';
import type { AuthGateway } from './data/supabaseAuthGateway';
import { deferred } from '../feed/tests/helpers';

function Home() {
  const { state, store } = useAuth();
  return <>{state.user ? <><Text>{state.user.name}</Text><Pressable role="button" accessibilityLabel="로그아웃" onPress={store.openLogout}><Text>로그아웃</Text></Pressable></> : <AccountScreen />}<AuthDialogs /></>;
}
function fixture() {
  const subject = '10000000-0000-4000-8000-000000000001'; let count = 0; let stored: string | null = null;
  const gateway: AuthGateway = { requestCode: jest.fn(async () => undefined),
    verifyCode: jest.fn(async () => ({ subject, sessionId: subject, accessToken: 'synthetic', refreshToken: 'synthetic', expiresAt: Date.now() + 3600000 })),
    validate: jest.fn(async () => undefined), refresh: jest.fn(), logout: jest.fn(async () => undefined) };
  const fetcher = jest.fn<ReturnType<typeof fetch>, Parameters<typeof fetch>>(async () => new Response(JSON.stringify({ state: 'ready',
    userId: '20000000-0000-4000-8000-000000000001', accountKind: 'existing', email: 'test@example.test',
    profile: { userId: '20000000-0000-4000-8000-000000000001', name: '서버 독자', bio: '', pronouns: [], photoAssetId: null, version: 1 } })));
  const connection = createConnectedAuthSource({ config: { authUrl: 'https://auth.example.test', apiOrigin: 'https://api.example.test', publishableKey: 'sb_publishable_synthetic' },
    gateway, fetcher, vault: { read: async () => stored, write: async value => { stored = value; } },
    newId: () => `30000000-0000-4000-8000-${String(++count).padStart(12, '0')}` });
  return { ...connection, gateway, fetcher };
}

it('실제 모드의 기존 이메일 화면은 예시 코드 없이 인증하고 로그아웃 실패와 재시도를 구분한다', async () => {
  const f = fixture(); const user = userEvent.setup();
  const view = await render(<StrictMode><SafeAreaProvider><AuthProvider source={f.auth}><Home /></AuthProvider></SafeAreaProvider></StrictMode>);
  await user.press(screen.getByRole('button', { name: '로그인 시작' }));
  await user.press(screen.getByRole('button', { name: 'Sign in with Email' }));
  await fireEvent.changeText(screen.getByLabelText('이메일'), 'test@example.test');
  await user.press(screen.getByRole('button', { name: '이메일 로그인 계속' }));
  expect(screen.queryByText(/모의 코드:/)).not.toBeOnTheScreen();
  await fireEvent.changeText(screen.getByLabelText('인증 코드 6자리'), '123456');
  await user.press(screen.getByRole('button', { name: '코드 검증' }));
  expect(await screen.findByText('서버 독자')).toBeVisible();
  jest.mocked(f.gateway.logout).mockRejectedValueOnce(new Error('synthetic network error'));
  await user.press(screen.getByRole('button', { name: '로그아웃' }));
  await user.press(screen.getByRole('button', { name: '로그아웃 확인' }));
  expect(screen.getByRole('alert')).toBeVisible();
  await user.press(screen.getByRole('button', { name: '로그아웃 다시 시도' }));
  expect(await screen.findByRole('button', { name: 'Sign in' })).toBeVisible();
  expect(f.gateway.verifyCode).toHaveBeenCalledTimes(1); await view.unmount();
});

it('서버 계정 조회 중 닫은 로그인은 늦은 성공으로 화면과 다음 시도를 바꾸지 않는다', async () => {
  const f = fixture(); const late = deferred<Response>(); f.fetcher.mockReturnValueOnce(late.promise);
  const user = userEvent.setup(); const view = await render(<SafeAreaProvider><AuthProvider source={f.auth}><Home /></AuthProvider></SafeAreaProvider>);
  await user.press(screen.getByRole('button', { name: '로그인 시작' })); await user.press(screen.getByRole('button', { name: 'Sign in with Email' }));
  await fireEvent.changeText(screen.getByLabelText('이메일'), 'test@example.test'); await user.press(screen.getByRole('button', { name: '이메일 로그인 계속' }));
  await fireEvent.changeText(screen.getByLabelText('인증 코드 6자리'), '123456'); await user.press(screen.getByRole('button', { name: '코드 검증' }));
  await user.press(screen.getByRole('button', { name: '이메일 로그인 닫기' }));
  await act(async () => late.resolve(new Response('{}')));
  expect(screen.getByText('로그인하지 않은 상태예요.')).toBeVisible(); expect(f.getUser()).toBeNull(); await view.unmount();
});
