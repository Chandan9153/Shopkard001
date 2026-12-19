// Centralized API client with credentials support (Vite dev proxy locally, VITE_API_BASE_URL on Vercel)
export const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '');

export async function apiFetchRaw(endpoint, options = {}) {
  return fetch(`${API_BASE_URL}${endpoint}`, {
    ...options,
    credentials: 'include',
  });
}

export async function apiRequest(endpoint, options = {}) {
  const defaultHeaders = {};
  if (!(options.body instanceof FormData)) {
    defaultHeaders['Content-Type'] = 'application/json';
  }

  const config = {
    ...options,
    credentials: 'include', // Sends authToken cookie with every request
    headers: {
      ...defaultHeaders,
      ...options.headers,
    },
  };

  try {
    const response = await fetch(`${API_BASE_URL}${endpoint}`, config);

    if (response.status === 401) {
      return { ok: false, status: 401, error: 'Unauthorized - Please sign in' };
    }
    if (response.status === 403) {
      return { ok: false, status: 403, error: 'Access denied - Admin privilege required' };
    }

    const data = await response.json().catch(() => null);
    if (!response.ok) {
      return { ok: false, status: response.status, error: data?.error || 'Request failed' };
    }

    return { ok: true, status: response.status, data };
  } catch (error) {
    console.error(`API Error on ${endpoint}:`, error);
    return { ok: false, status: 500, error: 'Network error or backend server unavailable' };
  }
}
