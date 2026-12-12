/* StockFlow API client — JWT auth + fetch wrapper */
const SF_API = 'http://localhost:8080/api';

const SF = {
  token() { return localStorage.getItem('sf_token'); },
  user() {
    try { return JSON.parse(localStorage.getItem('sf_user') || 'null'); }
    catch { return null; }
  },
  saveSession(token, user) {
    localStorage.setItem('sf_token', token);
    localStorage.setItem('sf_user', JSON.stringify(user));
  },
  clearSession() {
    localStorage.removeItem('sf_token');
    localStorage.removeItem('sf_user');
  },

  async api(method, path, body) {
    const opts = { method, headers: { 'Content-Type': 'application/json' } };
    const t = this.token();
    if (t) opts.headers['Authorization'] = 'Bearer ' + t;
    if (body !== undefined) opts.body = JSON.stringify(body);
    const res = await fetch(SF_API + path, opts);
    if (res.status === 401) {
      this.clearSession();
      location.href = 'login.html';
      throw new Error('Session expired');
    }
    if (res.status === 204) return null;
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
      const msg = data.error || data.message || ('Request failed (' + res.status + ')');
      const err = new Error(msg);
      err.status = res.status;
      err.fields = data.fields;
      throw err;
    }
    return data;
  },
  get: (p) => SF.api('GET', p),
  post: (p, b) => SF.api('POST', p, b),
  put: (p, b) => SF.api('PUT', p, b),
  del: (p) => SF.api('DELETE', p),
};
