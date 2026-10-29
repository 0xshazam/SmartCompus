export const API_BASE_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8081';

export function clearSession() {
  for (const key of ['user', 'token', 'email']) {
    localStorage.removeItem(key);
  }
}

export async function apiRequest(path, options = {}) {
  const headers = new Headers(options.headers || {});
  const token = localStorage.getItem('token');
  if (token) headers.set('Authorization', `Bearer ${token}`);
  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const response = await fetch(`${API_BASE_URL}${path}`, { ...options, headers });
  const text = await response.text();
  let data = null;
  if (text) {
    try { data = JSON.parse(text); }
    catch { data = text; }
  }

  if (!response.ok) {
    if (response.status === 401) {
      clearSession();
      if (window.location.pathname !== '/login') {
        window.location.replace('/login');
      }
    }
    const fallback = response.status === 401 ? 'Session expirée' : 'La requête a échoué';
    throw new Error(data?.message || fallback);
  }
  return data;
}
