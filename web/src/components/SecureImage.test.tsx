import { render, screen, waitFor } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { fail, mockApi, ok } from '../test/helpers';
import { setTokens } from '../lib/session';
import SecureImage from './SecureImage';

describe('SecureImage', () => {
  it('fetches the file with the bearer token and shows it from an object URL', async () => {
    setTokens('acc', 'ref');
    let auth: unknown;
    mockApi({ 'GET http://localhost:8080/api/uploads/a.jpg': ({ config }) => ((auth = config.headers.get('Authorization')), ok(new Blob(['x']))) });
    render(<SecureImage src="http://localhost:8080/api/uploads/a.jpg" alt="Private photo" />);
    expect(await screen.findByAltText('Private photo')).toHaveAttribute('src', 'blob:test');
    expect(auth).toBe('Bearer acc');
  });

  it('reports a failure (for example 404 when access is not allowed)', async () => {
    setTokens('acc', null);
    const onFail = vi.fn();
    mockApi({ 'GET http://localhost:8080/api/uploads/b.jpg': () => fail(404, 'Not found') });
    render(<SecureImage src="http://localhost:8080/api/uploads/b.jpg" alt="x" onFail={onFail} />);
    await waitFor(() => expect(onFail).toHaveBeenCalledTimes(1));
  });
});
