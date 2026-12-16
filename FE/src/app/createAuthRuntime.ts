import { createConnectedOnboardingSource } from '../features/onboarding/data/createConnectedOnboardingSource';
import { createConnectedProfileSource } from '../features/profile/data/createConnectedProfileSource';
import { ProfilePhotoError } from '../features/profile/profilePhoto';
import { Platform } from 'react-native';
import * as Crypto from 'expo-crypto';
import * as SecureStore from 'expo-secure-store';
import type { AuthSource } from '../features/auth/types';
import type { EmailAuthSource } from '../features/auth/emailAuthSource';
import { parseAuthConnection } from '../features/auth/data/authConnection';
import { createAuthSessionVault, type SecretStorage } from '../features/auth/data/authSessionVault';
import { createConnectedAuthSource } from '../features/auth/data/createConnectedAuthSource';
import { createSupabaseAuthGateway } from '../features/auth/data/supabaseAuthGateway';

// 설정 오류는 실제 로그인 실패로 유지하고 모의 로그인으로 자동 전환하지 않는다.
export function createAuthRuntime() {
  if (process.env.EXPO_PUBLIC_AUTH_MODE === 'mock') return {};
  try {
    const config = parseAuthConnection({ authUrl: process.env.EXPO_PUBLIC_SUPABASE_URL,
      publishableKey: process.env.EXPO_PUBLIC_SUPABASE_PUBLISHABLE_KEY,
      apiOrigin: process.env.EXPO_PUBLIC_API_ORIGIN }, __DEV__);
    const memory = new Map<string, string>();
    // 개발용 웹 미리보기는 토큰을 디스크에 저장하지 않으며 재실행 복원은 네이티브 보안 저장소에서 검증한다.
    const storage: SecretStorage = Platform.OS === 'web' ? {
      get: async key => memory.get(key) ?? null,
      set: async (key, value) => { memory.set(key, value); },
      remove: async key => { memory.delete(key); },
    } : {
      get: key => SecureStore.getItemAsync(key),
      set: (key, value) => SecureStore.setItemAsync(key, value, { keychainAccessible: SecureStore.WHEN_UNLOCKED_THIS_DEVICE_ONLY }),
      remove: key => SecureStore.deleteItemAsync(key),
    };
    const namespace = `auth.v1.${encodeURIComponent(config.authUrl).replace(/%/gu, '-')}.${encodeURIComponent(config.apiOrigin).replace(/%/gu, '-')}`;
    const connection = createConnectedAuthSource({ config, gateway: createSupabaseAuthGateway(config),
      vault: createAuthSessionVault(storage, namespace, Crypto.randomUUID), newId: Crypto.randomUUID });
    const onboarding = createConnectedOnboardingSource(connection,
      createAuthSessionVault(storage, `${namespace}.onboarding.v1`, Crypto.randomUUID), Crypto.randomUUID);
    const profile = createConnectedProfileSource(connection,
      createAuthSessionVault(storage, `${namespace}.profile.v1`, Crypto.randomUUID), Crypto.randomUUID);
    return { authSource: connection.auth, onboardingSource: onboarding, profileSource: profile,
      profilePhotoPicker: async () => { throw new ProfilePhotoError('unsupported'); } };
  } catch {
    const fail = async (): Promise<never> => { throw new Error('AUTH_NOT_CONFIGURED'); };
    const email: EmailAuthSource = { mode: 'connected', begin: Crypto.randomUUID, cancel() {}, request: fail, verify: fail };
    const authSource: AuthSource = { mode: 'connected', email, restore: fail, signIn: fail, signOut: fail };
    return { authSource };
  }
}
