import { createContext, useContext, useEffect, useMemo, useState, useSyncExternalStore, type ReactNode } from 'react';

import { useNotificationPermission } from '../notifications/NotificationPermissionProvider';
import { useAuth } from '../auth/AuthProvider';
import { DirectoryProvider } from '../community/DirectoryProvider';
import { TopicProvider } from '../topics/TopicProvider';
import { MembershipProvider } from '../membership/MembershipProvider';
import type { MembershipSource } from '../membership/types';
import { RelationshipProvider, useRelationships } from '../community/RelationshipProvider';
import type { DirectorySource } from '../community/types';
import type { TopicSource } from '../topics/types';
import { useModeration } from '../moderation/ModerationContext';
import { createOnboardingSession, type OnboardingSession } from './createOnboardingSession';
import { createMockOnboardingSource, type OnboardingSource } from './onboardingSource';
import { createMockNotificationPermission, type NotificationPermissionSource } from './notificationPermission';
import { OnboardingScreen } from './OnboardingScreen';

// 온보딩의 미구매 완료와 미연결 스토어의 모의 구매 성공을 분리한다.
const unavailableMembership: MembershipSource = {
  getSnapshot: () => noMembership, subscribe: () => () => {},
  purchase: async () => { throw new Error('PURCHASE_NOT_CONNECTED'); },
};
const noMembership: ReturnType<MembershipSource['getSnapshot']> = [];
const Context = createContext<OnboardingSession | null>(null);
const emptySubscribe = () => () => {};
type OnboardingProviderProps = {
  children: ReactNode;
  source?: OnboardingSource;
  permissionSource?: NotificationPermissionSource;
  topicSource?: TopicSource;
  directorySource?: DirectorySource;
};
export function OnboardingProvider({ children, source, permissionSource, topicSource, directorySource }: OnboardingProviderProps) {
  const auth = useAuth();
  const [fallback] = useState(createMockOnboardingSource);
  const [permission] = useState(createMockNotificationPermission);
  const sharedPermission = useNotificationPermission();
  const current = source ?? fallback;
  const relationships = useRelationships();
  const moderation = useModeration();
  const userId = auth.state.user?.id ?? null;
  const revision = auth.state.revision;
  const boundary = useMemo(() => ({ source: current, auth: auth.store, userId, revision,
    relationships: relationships.store, moderation: moderation.store, topicSource, directorySource,
    permission: permissionSource ?? sharedPermission ?? permission }),
  [current, auth.store, userId, revision, relationships.store, moderation.store, topicSource, directorySource,
    permissionSource, sharedPermission, permission]);
  const session = useMemo(() => boundary.userId
    ? createOnboardingSession(boundary.source, boundary.auth, boundary.userId) : null, [boundary]);
  useEffect(() => session?.activate(), [session]);
  const snapshot = () => session?.getSnapshot() ?? null;
  const state = useSyncExternalStore(session?.subscribe ?? emptySubscribe, snapshot, snapshot);
  const visible = state?.isOpen;
  return (
    <Context.Provider value={session}>
      {children}
      {session && state && visible && !auth.state.dialog && (
        current.services ? <TopicProvider key={`${session.scope}:${state.record?.step}`} source={current.services.topics}>
          <DirectoryProvider source={current.services.directory}>
            <RelationshipProvider source={current.services.relationships} userId={userId} revision={revision}>
              <MembershipProvider source={unavailableMembership}>
                <OnboardingScreen session={session} permission={boundary.permission} connected />
              </MembershipProvider>
            </RelationshipProvider>
          </DirectoryProvider>
        </TopicProvider> : <OnboardingScreen key={session.scope} session={session} permission={boundary.permission} />
      )}
    </Context.Provider>
  );
}
export function useOnboarding() {
  const session = useContext(Context);
  const snapshot = () => session?.getSnapshot() ?? null;
  const state = useSyncExternalStore(session?.subscribe ?? emptySubscribe, snapshot, snapshot);
  return { session, state, canResume: Boolean(state && (state.status === 'idle' || state.status === 'error'
    || state.record?.accountKind === 'new' && state.record.step !== 'complete')) };
}
