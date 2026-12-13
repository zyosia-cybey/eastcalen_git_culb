async function getJson(url) {
  const res = await fetch(url);
  const body = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(body.error || `HTTP ${res.status}`);
  return body;
}

export const api = {
  config: () => getJson('/api/config'),
  holidays: (year) => getJson(`/api/holidays?year=${year}`),
  schedules: (month) => getJson(`/api/schedules?month=${month}`),
  landmarks: () => getJson('/api/landmarks'),
  weather: () => getJson('/api/weather'),
  async saveSchedule(date, text) {
    const res = await fetch(`/api/schedules/${date}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'text/plain; charset=UTF-8' },
      body: text,
    });
    const body = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(body.error || `HTTP ${res.status}`);
    return body;
  },
  shutdown: () => fetch('/api/shutdown', { method: 'POST' }),
};

/** 文字数（絵文字なども1文字として数える） */
export const charCount = (s) => [...s].length;
export const truncate = (s, max) => [...s].slice(0, max).join('');

export const pad = (n) => String(n).padStart(2, '0');
export const ymKey = (y, m) => `${y}-${pad(m)}`;
export const dateKey = (y, m, d) => `${y}-${pad(m)}-${pad(d)}`;
