import { parseApiErrorMessage } from '../utils/validation';

export class ApiError extends Error {
  constructor(
    public readonly status: number,
    message: string,
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

export interface HttpClientOptions {
  baseUrl: string;
  getToken: () => string;
  refreshAccessToken?: () => Promise<string | null>;
  onUnauthorized?: () => void;
  fetchImpl?: typeof fetch;
}

export class HttpClient {
  private readonly baseUrl: string;
  private readonly getToken: () => string;
  private readonly refreshAccessToken?: () => Promise<string | null>;
  private readonly onUnauthorized?: () => void;
  private readonly fetchImpl: typeof fetch;
  private inflightRefresh: Promise<string | null> | null = null;

  constructor(options: HttpClientOptions) {
    this.baseUrl = options.baseUrl.replace(/\/$/, '');
    this.getToken = options.getToken;
    this.refreshAccessToken = options.refreshAccessToken;
    this.onUnauthorized = options.onUnauthorized;
    this.fetchImpl = options.fetchImpl ?? ((input, init) => fetch(input, init));
  }

  async request<T>(path: string, init: RequestInit = {}, authRequired = true): Promise<T> {
    return this.execute<T>(path, init, authRequired, false);
  }

  private async execute<T>(
    path: string,
    init: RequestInit,
    authRequired: boolean,
    isRetry: boolean,
  ): Promise<T> {
    const headers: Record<string, string> = {
      ...(init.body ? { 'Content-Type': 'application/json' } : {}),
      ...(init.headers as Record<string, string> | undefined),
    };

    const token = this.getToken();
    if (authRequired && token) {
      headers.Authorization = `Bearer ${token}`;
    }

    const response = await this.fetchImpl(`${this.baseUrl}${path}`, {
      ...init,
      headers,
      credentials: 'include',
    });

    if (response.status === 401 && authRequired) {
      if (!isRetry && this.refreshAccessToken) {
        const refreshed = await this.runSingleFlightRefresh();
        if (refreshed) {
          return this.execute<T>(path, init, true, true);
        }
      }
      this.onUnauthorized?.();
    }

    const text = await response.text();
    if (!response.ok) {
      throw new ApiError(response.status, parseApiErrorMessage(text, response.status));
    }

    if (response.status === 204 || !text) {
      return undefined as T;
    }

    try {
      return JSON.parse(text) as T;
    } catch {
      return text as T;
    }
  }

  private runSingleFlightRefresh(): Promise<string | null> {
    if (!this.inflightRefresh && this.refreshAccessToken) {
      this.inflightRefresh = this.refreshAccessToken().finally(() => {
        this.inflightRefresh = null;
      });
    }
    return this.inflightRefresh ?? Promise.resolve(null);
  }
}
