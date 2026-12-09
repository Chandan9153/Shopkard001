// Centralized API client with credentials support
const BASE_URL = ''; // Uses Vite proxy to http://localhost:8080 or same-origin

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
    const response = await fetch(`${BASE_URL}${endpoint}`, config);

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
