/** fetch して JSON を返す。エラー時はサーバーの error メッセージで例外にする。 */
async function request(url, options) {
  const res = await fetch(url, options);
  const body = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(body.error || `HTTP ${res.status}`);
  return body;
}

export const api = {
  config: () => request('/api/config'),
  holidays: (year) => request(`/api/holidays?year=${year}`),
  schedules: (month) => request(`/api/schedules?month=${month}`),
  landmarks: () => request('/api/landmarks'),
  weather: () => request('/api/weather'),
  saveSchedule: (date, text) => request(`/api/schedules/${date}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'text/plain; charset=UTF-8' },
    body: text,
  }),
  shutdown: () => fetch('/api/shutdown', { method: 'POST' }),
};

export const csvUrl = (month) => (month ? `/api/schedules.csv?month=${month}` : '/api/schedules.csv');
