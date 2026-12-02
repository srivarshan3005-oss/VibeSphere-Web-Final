/**
 * Compare two version snapshots from the history. Snapshots are JSON written by the server, for example
 * {"event":"updated","title":"..."}. Returns the changed keys with before/after values. Pure and testable.
 */
export type FieldChange = { field: string; before: unknown; after: unknown };

export function parseSnapshot(raw: string): Record<string, unknown> | null {
  try {
    const v = JSON.parse(raw) as unknown;
    return v && typeof v === 'object' && !Array.isArray(v) ? (v as Record<string, unknown>) : null;
  } catch {
    return null;
  }
}

export function diffSnapshots(beforeRaw: string, afterRaw: string): FieldChange[] {
  const before = parseSnapshot(beforeRaw) ?? {};
  const after = parseSnapshot(afterRaw) ?? {};
  const keys = [...new Set([...Object.keys(before), ...Object.keys(after)])].sort();
  return keys
    .filter(k => JSON.stringify(before[k]) !== JSON.stringify(after[k]))
    .map(k => ({ field: k, before: before[k], after: after[k] }));
}
