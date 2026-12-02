import type { ApiErrorResponse, AuthResponse, FieldErrorDetail } from '@/types/api';

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL?.replace(/\/+$/, '') || 'http://localhost:8080/api/v1';

export class ApiClientError extends Error {
  readonly status: number;
  readonly errorCode: string;
  readonly fieldErrors: FieldErrorDetail[];

  constructor(status: number, errorCode: string, message: string, fieldErrors: FieldErrorDetail[] = []) {
    super(message);
    this.name = 'ApiClientError';
    this.status = status;
    this.errorCode = errorCode;
    this.fieldErrors = fieldErrors;
  }
}

let inMemoryAccessToken: string | null = null;
let refreshPromise: Promise<string | null> | null = null;
let onSessionExpiredCallback: (() => void) | null = null;

export function setAccessToken(token: string | null) {
  inMemoryAccessToken = token;
}

export function getAccessToken(): string | null {
  return inMemoryAccessToken;
}

export function setOnSessionExpired(callback: (() => void) | null) {
  onSessionExpiredCallback = callback;
}

async function performSingleFlightRefresh(): Promise<string | null> {
  if (!refreshPromise) {
    refreshPromise = (async () => {
      try {
        const res = await fetch(`${API_BASE_URL}/auth/refresh`, {
          method: 'POST',
          credentials: 'include',
          headers: { Accept: 'application/json' },
        });
        if (!res.ok) {
          setAccessToken(null);
          onSessionExpiredCallback?.();
          return null;
        }
        const data = (await res.json()) as AuthResponse;
        setAccessToken(data.accessToken);
        return data.accessToken;
      } catch {
        setAccessToken(null);
        return null;
      } finally {
        refreshPromise = null;
      }
    })();
  }
  return refreshPromise;
}

export async function refreshAccessToken(): Promise<AuthResponse | null> {
  try {
    const res = await fetch(`${API_BASE_URL}/auth/refresh`, {
      method: 'POST',
      credentials: 'include',
      headers: { Accept: 'application/json' },
    });
    if (!res.ok) {
      setAccessToken(null);
      return null;
    }
    const data = (await res.json()) as AuthResponse;
    setAccessToken(data.accessToken);
    return data;
  } catch {
    setAccessToken(null);
    return null;
  }
}

interface RequestOptions extends Omit<RequestInit, 'body'> {
  body?: unknown;
  skipAuthRefresh?: boolean;
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { body, skipAuthRefresh = false, headers: customHeaders, ...rest } = options;

  const execute = async (token: string | null): Promise<Response> => {
    const headers = new Headers(customHeaders);
    headers.set('Accept', 'application/json');
    if (body !== undefined && !(body instanceof FormData)) {
      headers.set('Content-Type', 'application/json');
    }
    if (token) {
      headers.set('Authorization', `Bearer ${token}`);
    }

    return fetch(`${API_BASE_URL}${path}`, {
      ...rest,
      credentials: 'include',
      headers,
      body: body === undefined ? undefined : body instanceof FormData ? body : JSON.stringify(body),
    });
  };

  let response = await execute(inMemoryAccessToken);

  if (response.status === 401 && !skipAuthRefresh) {
    const newToken = await performSingleFlightRefresh();
    if (newToken) {
      response = await execute(newToken);
    }
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const contentType = response.headers.get('content-type') || '';
  const isJson = contentType.includes('application/json');

  if (!response.ok) {
    if (isJson) {
      const errBody = (await response.json()) as Partial<ApiErrorResponse>;
      throw new ApiClientError(
        response.status,
        errBody.error || 'REQUEST_FAILED',
        errBody.message || 'Request failed',
        errBody.fieldErrors || []
      );
    }
    throw new ApiClientError(response.status, 'REQUEST_FAILED', `Request failed with status ${response.status}`);
  }

  if (!isJson) {
    return undefined as T;
  }
  return (await response.json()) as T;
}
