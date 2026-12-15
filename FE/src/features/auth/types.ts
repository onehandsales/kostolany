// 인증 결과의 앱 계정과 표시 정보를 보관하며 수정 가능한 프로필은 별도 저장소가 소유한다.
import type { EmailAuthSource } from './emailAuthSource';
export type AuthUser = Readonly<{ id: string; name: string; email?: string | null; accountKind?: 'new' | 'existing' }>;
export type AuthProviderName = 'Google' | 'Facebook' | 'Apple' | 'X' | 'Email';
export type AuthScenario = 'success' | 'cancel' | 'failure' | 'slow';
export type LogoutScenario = Exclude<AuthScenario, 'cancel'>;
export type LoginContext =
  | Readonly<{ kind: 'like' | 'bookmark' | 'highlight'; articleId: string }>
  | Readonly<{ kind: 'save-list' | 'clap-list'; listId: string }>
  | Readonly<{ kind: 'response'; targetKind: 'article' | 'list'; targetId: string }>
  | Readonly<{ kind: 'follow'; targetKind: 'writer' | 'publication' | 'topic'; targetId: string }>
  | Readonly<{ kind: 'library' | 'profile' | 'moderation' | 'recommendations' | 'write' | 'notifications' }>;
export type AuthSource = {
  mode?: 'connected';
  restore?: () => Promise<AuthUser | null>;
  refresh?: () => Promise<void>;
  cancelPending?: () => void;
  subscribeSession?: (listener: (user: AuthUser | null) => void) => () => void;
  email?: EmailAuthSource;
  signIn: (input: {
    userId: string;
    scenario: AuthScenario;
    provider?: AuthProviderName;
  }) => Promise<{ status: 'success'; user: AuthUser } | { status: 'cancelled' }>;
  signOut: (input: { userId: string; scenario: LogoutScenario }) => Promise<void>;
};
type LoginDialog = Readonly<
  { kind: 'login'; context: LoginContext; joining?: boolean; provider?: AuthProviderName } & (
    | { status: 'idle'; userId: null }
    | { status: 'pending' | 'error'; userId: string }
  )
>;
type LogoutDialog = Readonly<{ kind: 'logout'; status: 'idle' | 'pending' | 'error' }>;
export type AuthSnapshot = Readonly<
  { revision: number; sessionStatus?: 'restoring' | 'ready' | 'error' } & (
    | { user: null; dialog: LoginDialog | null }
    | { user: AuthUser; dialog: LogoutDialog | null }
  )
>;
