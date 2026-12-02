import { describe, expect, it } from 'vitest';
import { diffSnapshots, parseSnapshot } from './versionDiff';

describe('diffSnapshots', () => {
  it('reports only the fields that changed', () => {
    const d = diffSnapshots('{"event":"updated","title":"A"}', '{"event":"updated","title":"B"}');
    expect(d).toEqual([{ field: 'title', before: 'A', after: 'B' }]);
  });

  it('reports fields that appear or disappear', () => {
    const d = diffSnapshots('{"event":"created"}', '{"event":"created","title":"New"}');
    expect(d).toEqual([{ field: 'title', before: undefined, after: 'New' }]);
  });

  it('returns no changes for identical snapshots', () => {
    expect(diffSnapshots('{"a":1}', '{"a":1}')).toEqual([]);
  });

  it('tolerates a snapshot that is not valid JSON instead of throwing', () => {
    expect(() => diffSnapshots('not json', '{"a":1}')).not.toThrow();
    expect(diffSnapshots('not json', '{"a":1}')).toEqual([{ field: 'a', before: undefined, after: 1 }]);
  });

  it('rejects non-object JSON when parsing', () => {
    expect(parseSnapshot('[1,2]')).toBeNull();
    expect(parseSnapshot('"text"')).toBeNull();
  });
});
