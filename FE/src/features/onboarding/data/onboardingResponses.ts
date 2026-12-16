import { record } from '../../auth/data/accountResponse';
import { AuthConnectionError } from '../../auth/data/authConnection';
import type { Relationship } from '../../community/types';

export function invalid(): never { throw new AuthConnectionError('INVALID_RESPONSE'); }
export function uuid(value: unknown): string {
  // 서버가 반환한 ID도 이후 query/path/body가 요구하는 UUID v4 계약과 대조한다.
  if (typeof value !== 'string' || !/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/iu.test(value)) invalid();
  return value;
}
export function version(value: unknown): number {
  if (typeof value !== 'number' || !Number.isSafeInteger(value) || value < 0) invalid();
  return value;
}
export function text(value: unknown, maximum: number): string {
  if (typeof value !== 'string' || !value.trim() || [...value].length > maximum) invalid();
  return value;
}
export function relationship(value: unknown): Relationship & { version: number } {
  const row = record(value); const target = record(row.target);
  if (!['writer', 'publication', 'topic'].includes(String(target.kind))
    || typeof row.active !== 'boolean' || typeof row.emailEnabled !== 'boolean'
    || row.emailEnabled && (!row.active || target.kind !== 'writer')) invalid();
  return { target: { kind: target.kind as Relationship['target']['kind'], id: uuid(target.id) },
    following: row.active, email: row.emailEnabled, version: version(row.version) };
}
export function mutation(value: unknown, operationId: string) {
  const row = record(value);
  if (row.operationId !== operationId || typeof row.replayed !== 'boolean' || version(row.appliedVersion) < 1) invalid();
  return { current: row.current, replayed: row.replayed, appliedVersion: row.appliedVersion as number };
}
// 모든 페이지가 같은 스냅샷임을 확인한 뒤에만 화면에 전체 목록을 전달한다.
export async function pages(request: (path: string) => Promise<unknown>, path: string): Promise<unknown[]> {
  const items: unknown[] = []; const cursors = new Set<string>();
  let cursor: string | null = null; let snapshot: unknown; let total: unknown;
  do {
    const page = record(await request(`${path}${path.includes('?') ? '&' : '?'}limit=100${cursor ? `&cursor=${encodeURIComponent(cursor)}` : ''}`));
    if (!Array.isArray(page.items) || page.items.length > 100 || typeof page.snapshot !== 'string'
      || !/^[a-f0-9]{64}$/u.test(page.snapshot) || typeof page.showTotal !== 'boolean'
      || !(page.total === null || Number.isSafeInteger(page.total) && Number(page.total) >= 0)
      || !(page.nextCursor === null || typeof page.nextCursor === 'string' && /^[\x21-\x7e]{1,2048}$/u.test(page.nextCursor))) invalid();
    if (snapshot !== undefined && (snapshot !== page.snapshot || total !== page.total)) throw new AuthConnectionError('COLLECTION_CHANGED', 409);
    snapshot = page.snapshot; total = page.total;
    items.push(...page.items); cursor = page.nextCursor as string | null;
    if (cursor && (cursors.has(cursor) || !page.items.length || cursors.size >= 1000)) invalid();
    if (cursor) cursors.add(cursor);
  } while (cursor);
  if (typeof total === 'number' && total !== items.length) invalid();
  return items;
}
