import type {
  Airport,
  Alert,
  AuthResponse,
  HistoryResponse,
  Meta,
  NotificationPage,
  SearchResult,
  User,
} from './types';

const BASE = (import.meta.env.VITE_API_URL ?? '').replace(/\/$/, '');
const TOKEN_KEY = 'flighttracker.token';

export class ApiError extends Error {
  status: number;
  constructor(message: string, status: number) {
    super(message);
    this.status = status;
  }
}

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token: string) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
};

let onUnauthorized: () => void = () => {};
export function setUnauthorizedHandler(handler: () => void) {
  onUnauthorized = handler;
}

export function apiUrl(path: string): string {
  return BASE + path;
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  if (init.body) headers.set('Content-Type', 'application/json');
  const token = tokenStore.get();
  if (token) headers.set('Authorization', `Bearer ${token}`);

  let response: Response;
  try {
    response = await fetch(apiUrl(path), { ...init, headers });
  } catch {
    throw new ApiError('Cannot reach the server. Check your connection and try again.', 0);
  }

  if (response.status === 401 && token && !path.startsWith('/api/auth/')) {
    onUnauthorized();
  }
  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    try {
      const body = await response.json();
      if (body?.error) message = body.error;
    } catch {
      /* body was not JSON */
    }
    throw new ApiError(message, response.status);
  }
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

const qs = (params: Record<string, string | number>) =>
  new URLSearchParams(Object.entries(params).map(([k, v]) => [k, String(v)])).toString();

export const api = {
  meta: () => request<Meta>('/api/meta'),
  airports: (q: string) => request<Airport[]>(`/api/airports?${qs({ q, limit: 8 })}`),
  search: (origin: string, destination: string, date: string) =>
    request<SearchResult>(`/api/flights/search?${qs({ origin, destination, date })}`),
  history: (origin: string, destination: string, date: string, days = 14) =>
    request<HistoryResponse>(`/api/prices/history?${qs({ origin, destination, date, days })}`),

  register: (email: string, password: string) =>
    request<AuthResponse>('/api/auth/register', { method: 'POST', body: JSON.stringify({ email, password }) }),
  login: (email: string, password: string) =>
    request<AuthResponse>('/api/auth/login', { method: 'POST', body: JSON.stringify({ email, password }) }),
  me: () => request<User>('/api/auth/me'),

  alerts: () => request<Alert[]>('/api/alerts'),
  createAlert: (origin: string, destination: string, departureDate: string, maxPrice: number) =>
    request<Alert>('/api/alerts', {
      method: 'POST',
      body: JSON.stringify({ origin, destination, departureDate, maxPrice }),
    }),
  updateAlert: (id: number, patch: { maxPrice?: number; active?: boolean }) =>
    request<Alert>(`/api/alerts/${id}`, { method: 'PATCH', body: JSON.stringify(patch) }),
  deleteAlert: (id: number) => request<void>(`/api/alerts/${id}`, { method: 'DELETE' }),

  notifications: () => request<NotificationPage>('/api/notifications?limit=30'),
  markRead: (id: number) => request<void>(`/api/notifications/${id}/read`, { method: 'POST' }),
  markAllRead: () => request<void>('/api/notifications/read-all', { method: 'POST' }),
};
