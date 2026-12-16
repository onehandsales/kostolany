import { areProfileFieldsEqual, normalizeProfileFields, validateProfileFields } from './profileValidation';
import type { Profile, ProfileFields, ProfileSnapshot, ProfileSource, SaveResult } from './types';
import type { ProfilePhotoResources } from './profilePhoto';

type Command = { id: number; scope: string; fields: ProfileFields; expectedVersion?: number; promise: Promise<SaveResult>; resolve: (result: SaveResult) => void; release: () => void };

export function createProfileStore(source: ProfileSource, userId: string, photos?: ProfilePhotoResources) {
  let snapshot: ProfileSnapshot = { profile: null, readStatus: 'idle', isSaving: false, hasSaveError: false };
  const listeners = new Set<() => void>();
  let readGeneration = 0;
  let readScope = '';
  let commandId = 0;
  let active: Command | null = null;
  let queued: Command | null = null;
  let releasePhoto = () => {};
  let releasePendingPhoto = () => {};
  let knownProfile: Profile | null = null;
  let disposed = false;
  const commit = (profile: Profile) => {
    if (disposed) return;
    const releasePrevious = releasePhoto;
    releasePhoto = photos?.retain(profile.photo) ?? (() => {});
    knownProfile = { userId: profile.userId, ...(profile.version === undefined ? {} : { version: profile.version }), ...normalizeProfileFields(profile) };
    publish({ profile: knownProfile, readStatus: 'ready' });
    releasePrevious();
    releasePendingPhoto(); releasePendingPhoto = () => {};
  };
  const publish = (patch: Partial<ProfileSnapshot>) => {
    snapshot = { ...snapshot, ...patch };
    listeners.forEach((listener) => listener());
  };
  const isValid = (profile: Profile): boolean => profile?.userId === userId
    && typeof profile.name === 'string' && typeof profile.bio === 'string'
    && !validateProfileFields(profile) && areProfileFieldsEqual(profile, normalizeProfileFields(profile));

  async function reload() {
    if (disposed || active || snapshot.readStatus === 'loading') return;
    const generation = ++readGeneration;
    publish({ readStatus: 'loading' });
    try {
      const profile = await source.readProfile(userId);
      if (generation !== readGeneration) return;
      if (!isValid(profile)) throw new Error('Invalid profile response');
      commit(profile);
    } catch {
      if (generation === readGeneration) publish({ readStatus: 'error' });
    }
  }

  async function run(command: Command) {
    active = command;
    let succeeded = false;
    let reason: SaveResult['reason'];
    let applied: Profile | null = null;
    try {
      if (disposed || command.scope !== readScope) throw new Error('cancelled');
      const profile = await source.saveProfile({ userId, commandId: command.id, fields: command.fields, expectedVersion: command.expectedVersion });
      if (disposed || command.scope !== readScope) throw new Error('cancelled');
      if (!isValid(profile) || !profile.replayed && !areProfileFieldsEqual(profile, command.fields)) throw new Error('Invalid saved profile');
      succeeded = true;
      applied = profile;
      commit(profile);
    } catch (error) {
      // 이전 실패는 대기 중인 최신 목표나 다른 사용자의 저장소를 되돌리지 않는다.
      if (error instanceof Error && (error.message === 'reload-required' || error.message === 'photo-not-connected')) reason = error.message;
    }
    const next = queued;
    queued = null;
    active = null;
    if (!disposed && command.scope !== readScope && command.fields.photo) {
      // 이전 세션의 표시 결과는 버리되 이미 제출한 기기 사진은 현재 원본을 재조회할 때까지 보호한다.
      releasePendingPhoto(); releasePendingPhoto = command.release;
    } else command.release();
    command.resolve({ status: next ? 'superseded' : succeeded ? 'saved' : 'failed', ...(reason ? { reason } : {}) });
    if (next) {
      // 같은 세션에서 직접 확정한 앞선 저장만 다음 제출의 버전으로 이어 준다.
      if (applied && !applied.replayed && next.expectedVersion === command.expectedVersion) next.expectedVersion = applied.version;
      if (reason === 'reload-required') { next.release(); next.resolve({ status: 'failed', reason }); }
      else { void run(next); return; }
    }
    publish({ isSaving: false, hasSaveError: !succeeded && command.scope === readScope });
    if (!disposed && (reason === 'reload-required' || command.scope !== readScope)) void reload();
  }

  function save(fields: ProfileFields, expectedVersion = snapshot.profile?.version): Promise<SaveResult> {
    if (disposed || !snapshot.profile || validateProfileFields(fields)) return Promise.resolve({ status: 'failed' });
    const normalized = normalizeProfileFields(fields);
    const latest = queued ?? active;
    if (latest && areProfileFieldsEqual(latest.fields, normalized)) return latest.promise;
    if (!active && !snapshot.hasSaveError && areProfileFieldsEqual(snapshot.profile, normalized)) {
      publish({ hasSaveError: false });
      return Promise.resolve({ status: 'saved' });
    }
    // 제출은 조회를 무효화하고 사용자별 직렬 명령의 마지막 목표만 대기시킨다.
    readGeneration += 1;
    const id = ++commandId;
    let resolveCommand: (result: SaveResult) => void = () => undefined;
    const promise = new Promise<SaveResult>((resolve) => { resolveCommand = resolve; });
    const command: Command = { id, scope: readScope, fields: normalized, expectedVersion, promise, resolve: resolveCommand, release: photos?.retain(normalized.photo) ?? (() => {}) };
    publish({ isSaving: true, hasSaveError: false, readStatus: 'ready' });
    if (active) {
      queued?.resolve({ status: 'superseded' });
      queued?.release();
      queued = command;
    } else void run(command);
    return promise;
  }

  return {
    getSnapshot: () => snapshot,
    // 관계 화면은 이미 확정한 공개 표시만 재사용하며 개인 편집의 읽기 상태와 분리한다.
    getKnownProfile: () => knownProfile,
    getReadScope: () => readScope,
    setReadScope(scope: string) {
      if (readScope === scope) return;
      readScope = scope; readGeneration += 1;
      queued?.release(); queued?.resolve({ status: 'superseded' }); queued = null;
      publish({ profile: null, readStatus: 'idle', hasSaveError: false });
    },
    subscribe: (listener: () => void) => { listeners.add(listener); return () => { listeners.delete(listener); }; },
    ensureLoaded: () => { if (snapshot.readStatus === 'idle') void reload(); },
    reload, save,
    dispose: () => {
      disposed = true;
      readGeneration += 1;
      releasePhoto();
      releasePendingPhoto();
      knownProfile = null;
      queued?.release();
      queued?.resolve({ status: 'superseded' });
      queued = null;
      listeners.clear();
    },
  };
}
export type ProfileStore = ReturnType<typeof createProfileStore>;
