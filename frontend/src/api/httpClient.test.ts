import { describe, expect, it, vi } from 'vitest';
import { ApiError, HttpClient } from './httpClient';

describe('HttpClient', () => {
  it('attaches Bearer token, includes credentials, and parses JSON response', async () => {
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
        credentials: 'include',
        headers: { Authorization: 'Bearer tok-123' },
      }),
    );
  });

  it('refreshes once on 401 and retries parallel requests cleanly', async () => {
    let token = 'expired';
    const onUnauthorized = vi.fn();
    const refreshAccessToken = vi.fn().mockImplementation(async () => {
      token = 'fresh';
      return 'fresh';
    });
    const fetchMock = vi.fn().mockImplementation(async (_url, init) => {
      const auth = (init?.headers as Record<string, string>)?.Authorization;
      if (auth === 'Bearer fresh') {
        return new Response(JSON.stringify({ ok: true }), { status: 200 });
      }
      return new Response(JSON.stringify({ message: 'Expired' }), { status: 401 });
    });

    const client = new HttpClient({
      baseUrl: 'http://example.test/api',
      getToken: () => token,
      refreshAccessToken,
      onUnauthorized,
      fetchImpl: fetchMock,
    });

    const [a, b] = await Promise.all([
      client.request<{ ok: boolean }>('/tasks'),
      client.request<{ ok: boolean }>('/goals'),
    ]);
    expect(a).toEqual({ ok: true });
    expect(b).toEqual({ ok: true });
    expect(refreshAccessToken).toHaveBeenCalledTimes(1);
    expect(onUnauthorized).not.toHaveBeenCalled();
  });

  it('invokes onUnauthorized on 401 when refresh returns null', async () => {
    const onUnauthorized = vi.fn();
    const refreshAccessToken = vi.fn().mockResolvedValue(null);
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ message: 'Authentication required.' }), { status: 401 }),
    );
    const client = new HttpClient({
      baseUrl: 'http://example.test/api',
      getToken: () => 'expired',
      refreshAccessToken,
      onUnauthorized,
      fetchImpl: fetchMock,
    });

    await expect(client.request('/tasks')).rejects.toEqual(
      new ApiError(401, 'Authentication required.'),
    );
    expect(refreshAccessToken).toHaveBeenCalledTimes(1);
    expect(onUnauthorized).toHaveBeenCalledTimes(1);
  });
});
