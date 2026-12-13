import { useEffect, useRef, useState } from 'react';
import { pad } from '../api.js';

const fmt = (date, timeZone) => ({
  date: new Intl.DateTimeFormat('ja-JP', {
    timeZone, year: 'numeric', month: '2-digit', day: '2-digit', weekday: 'short',
  }).format(date),
  time: new Intl.DateTimeFormat('ja-JP', {
    timeZone, hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false,
  }).format(date),
});

function remaining(ms) {
  const s = Math.max(0, Math.floor(ms / 1000));
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  return h > 0 ? `${h}時間${pad(m)}分` : `${pad(m)}:${pad(s % 60)}`;
}

/** 日本時間・ドイツ時間の時計と自動終了カウントダウン */
export default function Clocks({ closeAt, onAutoClose }) {
  const [now, setNow] = useState(() => new Date());
  const fired = useRef(false);

  useEffect(() => {
    const t = setInterval(() => setNow(new Date()), 1000);
    return () => clearInterval(t);
  }, []);

  useEffect(() => {
    if (!fired.current && now.getTime() >= closeAt) {
      fired.current = true;
      onAutoClose();
    }
  }, [now, closeAt, onAutoClose]);

  const jp = fmt(now, 'Asia/Tokyo');
  const de = fmt(now, 'Europe/Berlin');
  const left = closeAt - now.getTime();
  const close = new Date(closeAt);

  return (
    <div className="clocks">
      <div className="clock">
        <span className="label">🇯🇵 日本時間</span>
        <span className="time">{jp.time}</span>
        <span className="date">{jp.date}</span>
      </div>
      <div className="clock">
        <span className="label">🇩🇪 ドイツ時間</span>
        <span className="time">{de.time}</span>
        <span className="date">{de.date}</span>
      </div>
      <div className={`clock countdown ${left < 5 * 60 * 1000 ? 'soon' : ''}`}>
        <span className="label">自動終了 {pad(close.getHours())}:{pad(close.getMinutes())}</span>
        <span className="time small">残り {remaining(left)}</span>
      </div>
    </div>
  );
}
