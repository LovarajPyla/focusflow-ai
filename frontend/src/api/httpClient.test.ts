import { describe, expect, it, vi } from 'vitest';
import { ApiError, HttpClient } from './httpClient';

describe('HttpClient', () => {
  it('attaches Bearer token and parses JSON response', async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify([{ id: '1' }]), { status: 200 }),
    );
    const client = new HttpClient({
      baseUrl: 'http://example.test/api/',
      getToken: () => 'tok-123',
      fetchImpl: fetchMock,
    });

    const data = await client.request<{ id: string }[]>('/tasks');
    expect(data).toEqual([{ id: '1' }]);
    expect(fetchMock).toHaveBeenCalledWith(
      'http://example.test/api/tasks',
      expect.objectContaining({
        headers: { Authorization: 'Bearer tok-123' },
      }),
    );
  });

  it('invokes onUnauthorized on 401 and throws structured ApiError', async () => {
    const onUnauthorized = vi.fn();
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ message: 'Authentication required.' }), { status: 401 }),
    );
    const client = new HttpClient({
      baseUrl: 'http://example.test/api',
      getToken: () => 'expired',
      onUnauthorized,
      fetchImpl: fetchMock,
    });

    await expect(client.request('/tasks')).rejects.toEqual(
      new ApiError(401, 'Authentication required.'),
    );
    expect(onUnauthorized).toHaveBeenCalledTimes(1);
  });
});
