export type AuthSessionVault = { read: () => Promise<string | null>; write: (value: string | null) => Promise<void> };
export type SecretStorage = {
  get: (key: string) => Promise<string | null>; set: (key: string, value: string) => Promise<void>; remove: (key: string) => Promise<void>;
};

// 작은 보안 저장 항목을 먼저 기록하고 마지막 포인터 교체로 부분 저장을 활성 세션에서 분리한다.
export function createAuthSessionVault(storage: SecretStorage, namespace: string, newId: () => string): AuthSessionVault {
  const pointerKey = `${namespace}.current`;
  const journalKey = `${namespace}.pending`;
  let queue = Promise.resolve();
  function pointer(raw: string | null): { id: string; count: number } | null {
    if (raw === null) return null;
    const value: unknown = JSON.parse(raw);
    if (!value || typeof value !== 'object' || !('id' in value) || !('count' in value)
      || typeof value.id !== 'string' || !/^[a-zA-Z0-9-]{1,80}$/u.test(value.id)
      || typeof value.count !== 'number' || !Number.isInteger(value.count) || value.count < 1 || value.count > 64) throw new Error('SESSION_STORAGE_INVALID');
    return { id: value.id, count: value.count };
  }
  async function removeParts(value: { id: string; count: number }) {
    for (let i = 0; i < value.count; i++) await storage.remove(`${namespace}.${value.id}.${i}`);
  }
  // 중단 전의 정리 대상을 남겨 다음 실행에서 현재 포인터가 아닌 조각만 제거한다.
  async function recover() {
    const raw = await storage.get(journalKey);
    if (raw === null) return;
    const journal: unknown = JSON.parse(raw);
    if (!journal || typeof journal !== 'object' || !('previous' in journal) || !('next' in journal)) throw new Error('SESSION_STORAGE_INVALID');
    const previous = pointer(journal.previous === null ? null : JSON.stringify(journal.previous));
    const next = pointer(journal.next === null ? null : JSON.stringify(journal.next));
    const current = pointer(await storage.get(pointerKey));
    for (const value of [previous, next]) if (value && value.id !== current?.id) await removeParts(value);
    await storage.remove(journalKey);
  }
  return {
    read() {
      const task = queue.then(async () => {
        await recover().catch(() => undefined);
        const current = pointer(await storage.get(pointerKey));
        if (!current) return null;
        let text = '';
        for (let i = 0; i < current.count; i++) {
          const part = await storage.get(`${namespace}.${current.id}.${i}`);
          if (part === null) throw new Error('SESSION_STORAGE_INVALID');
          text += part;
        }
        return text;
      });
      queue = task.then(() => undefined, () => undefined);
      return task;
    },
    write(value) {
      const task = queue.then(async () => {
        await recover();
        const previous = pointer(await storage.get(pointerKey));
        if (value === null) {
          await storage.set(journalKey, JSON.stringify({ previous, next: null }));
          await storage.remove(pointerKey);
          await recover().catch(() => undefined);
          return;
        }
        if (value.length > 65536) throw new Error('SESSION_STORAGE_INVALID');
        // 보조평면 문자도 분리하지 않고 각 조각을 최대 2,000 UTF-8 바이트로 제한한다.
        const points = Array.from(value);
        const next = { id: newId(), count: Math.max(1, Math.ceil(points.length / 500)) };
        if (next.count > 64) throw new Error('SESSION_STORAGE_INVALID');
        try {
          await storage.set(journalKey, JSON.stringify({ previous, next }));
          for (let i = 0; i < next.count; i++) await storage.set(`${namespace}.${next.id}.${i}`, points.slice(i * 500, (i + 1) * 500).join(''));
          await storage.set(pointerKey, JSON.stringify(next));
        } catch {
          await recover().catch(() => undefined);
          throw new Error('SESSION_STORAGE_UNAVAILABLE');
        }
        await recover().catch(() => undefined);
      });
      queue = task.catch(() => undefined);
      return task;
    },
  };
}
