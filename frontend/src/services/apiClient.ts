export type ApiErrorCode =
  | 'NETWORK_ERROR'
  | 'ENDPOINT_UNAVAILABLE'
  | 'UNAUTHORIZED'
  | 'FORBIDDEN'
  | 'VALIDATION'
  | 'SERVER_ERROR';

export class ApiError extends Error {
  public readonly status: number;
  public readonly code: ApiErrorCode;
  public readonly endpoint: string;

  constructor(message: string, status: number, code: ApiErrorCode, endpoint: string) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.endpoint = endpoint;
  }
}

function resolveApiBaseUrl(): string {
  const configured =
    (import.meta.env.VITE_API_BASE_URL as string | undefined)?.trim() ||
    (import.meta.env.VITE_JAVA_API_BASE_URL as string | undefined)?.trim();

  if (!configured) {
    return import.meta.env.DEV ? '/api' : 'http://localhost:8080/api';
  }

  const trimmed = configured.replace(/\/+$/, '');
  if (trimmed === '/api' || trimmed.endsWith('/api')) {
    return trimmed;
  }
  return `${trimmed}/api`;
}

const API_BASE_URL = resolveApiBaseUrl();
const TOKEN_STORAGE_KEY = 'trusttrace_session_token';

let unauthorizedHandler: (() => void) | null = null;

export function setUnauthorizedHandler(handler: (() => void) | null) {
  unauthorizedHandler = handler;
}

export function getStoredToken(): string | null {
  try {
    return window.localStorage.getItem(TOKEN_STORAGE_KEY);
  } catch {
    return null;
  }
}

export function setStoredToken(token: string | null) {
  try {
    if (token) {
      window.localStorage.setItem(TOKEN_STORAGE_KEY, token);
    } else {
      window.localStorage.removeItem(TOKEN_STORAGE_KEY);
    }
  } catch {
    // Ignore storage errors in restricted contexts
  }
}

export function getApiBaseUrl(): string {
  return API_BASE_URL;
}

interface RequestOptions extends Omit<RequestInit, 'body'> {
  body?: unknown;
  skipAuthRedirect?: boolean;
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const normalizedPath = path.startsWith('/') ? path : `/${path}`;
  const url = `${API_BASE_URL}${normalizedPath}`;
  const token = getStoredToken();

  const headers = new Headers(options.headers);
  if (options.body !== undefined && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (token && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  let response: Response;
  try {
    response = await fetch(url, {
      ...options,
      headers,
      credentials: 'include',
      body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
    });
  } catch {
    throw new ApiError(
      'Unable to connect to the Java Spring Boot REST API. Verify the backend server is running and reachable.',
      0,
      'NETWORK_ERROR',
      url
    );
  }

  const contentType = response.headers.get('content-type') || '';
  const isJson = contentType.includes('application/json');
  let payload: unknown = null;

  if (isJson) {
    try {
      payload = await response.json();
    } catch {
      payload = null;
    }
  }

  if (!response.ok) {
    const serverMessage =
      payload && typeof payload === 'object' && 'message' in payload && typeof payload.message === 'string'
        ? payload.message
        : payload && typeof payload === 'object' && 'detail' in payload && typeof payload.detail === 'string'
        ? payload.detail
        : null;

    if (response.status === 401) {
      if (!options.skipAuthRedirect && unauthorizedHandler) {
        unauthorizedHandler();
      }
      throw new ApiError(
        serverMessage || 'Your session has expired or is invalid. Please sign in again.',
        401,
        'UNAUTHORIZED',
        url
      );
    }

    if (response.status === 403) {
      throw new ApiError(
        serverMessage || 'You do not have permission to perform this action.',
        403,
        'FORBIDDEN',
        url
      );
    }

    if (response.status === 404 || response.status === 502 || response.status === 503 || response.status === 504) {
      throw new ApiError(
        serverMessage || `Required Java REST endpoint (${normalizedPath}) is not available (${response.status}).`,
        response.status,
        'ENDPOINT_UNAVAILABLE',
        url
      );
    }

    if (response.status === 400 || response.status === 422) {
      throw new ApiError(
        serverMessage || 'The submitted request did not pass validation.',
        response.status,
        'VALIDATION',
        url
      );
    }

    throw new ApiError(
      serverMessage || `Java backend returned an unexpected error (${response.status}).`,
      response.status,
      'SERVER_ERROR',
      url
    );
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return payload as T;
}
