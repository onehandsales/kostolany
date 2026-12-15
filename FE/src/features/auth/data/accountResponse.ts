import type { OnboardingRecord } from '../../onboarding/onboardingSource';
import { validOnboarding } from '../../onboarding/onboardingSource';
import { AuthConnectionError } from './authConnection';

export type AccountProfile = Readonly<{
  name: string; bio: string; pronouns: readonly string[]; photoAssetId: string | null; version: number;
}>;
export type CurrentAccount =
  | Readonly<{ state: 'needsInitialization'; userId: null; accountKind: null; profile: null; email: string | null }>
  | Readonly<{ state: 'ready'; userId: string; accountKind: 'new' | 'existing'; profile: AccountProfile; email: string | null }>;
export const uuidPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/iu;

export function record(value: unknown): Record<string, unknown> {
  if (!value || typeof value !== 'object' || Array.isArray(value)) throw new AuthConnectionError('INVALID_RESPONSE');
  return value as Record<string, unknown>;
}
function invalid(): never { throw new AuthConnectionError('INVALID_RESPONSE'); }

// 서버의 미초기화와 정상 계정을 구분하고 타입 선언만으로 외부 JSON을 신뢰하지 않는다.
export function parseCurrentAccount(value: unknown): CurrentAccount {
  const row = record(value);
  if (!(row.email === null || typeof row.email === 'string' && row.email.length <= 1024)) invalid();
  if (row.state === 'needsInitialization') {
    if (row.userId !== null || row.accountKind !== null || row.profile !== null) invalid();
    return { state: row.state, email: row.email, userId: null, accountKind: null, profile: null };
  }
  if (row.state !== 'ready' || typeof row.userId !== 'string' || !uuidPattern.test(row.userId)
    || !['new', 'existing'].includes(String(row.accountKind))) invalid();
  const profile = record(row.profile);
  if (profile.userId !== row.userId || typeof profile.name !== 'string' || !profile.name.trim() || [...profile.name].length > 50
    || typeof profile.bio !== 'string' || [...profile.bio].length > 160
    || !Array.isArray(profile.pronouns) || profile.pronouns.length > 4 || new Set(profile.pronouns).size !== profile.pronouns.length
    || !profile.pronouns.every(p => typeof p === 'string' && ['he', 'her', 'him', 'it', 'she', 'them', 'they', 'xe', 'xem', 'xer', 'ze', 'zem', 'zim'].includes(p))
    || !(profile.photoAssetId === null || typeof profile.photoAssetId === 'string' && uuidPattern.test(profile.photoAssetId))
    || typeof profile.version !== 'number' || !Number.isSafeInteger(profile.version) || profile.version < 1) invalid();
  return { state: 'ready', userId: row.userId, accountKind: row.accountKind as 'new' | 'existing', email: row.email,
    profile: { name: profile.name, bio: profile.bio, pronouns: profile.pronouns,
      photoAssetId: profile.photoAssetId, version: profile.version } };
}

// 기존 계정의 null 단계는 화면 모델의 완료로만 변환하며 서버에 저장하지 않는다.
export function parseOnboarding(value: unknown, userId: string): OnboardingRecord {
  const row = record(value);
  const candidate = { ...row, userId, step: row.accountKind === 'existing' && row.step === null ? 'complete' : row.step };
  if (typeof row.eligible !== 'boolean' || row.eligible !== (row.accountKind === 'new' && row.step !== 'complete')
    || !validOnboarding(candidate as OnboardingRecord, userId)
    || row.started === false && row.version !== 0 || row.started === true && row.version === 0) invalid();
  return candidate as OnboardingRecord;
}
