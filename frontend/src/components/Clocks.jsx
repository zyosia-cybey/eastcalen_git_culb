import { useEffect, useMemo, useRef, useState } from 'react';
import { pad } from '../utils.js';

const formatters = (timeZone) => ({
  date: new Intl.DateTimeFormat('ja-JP', {
    timeZone, year: 'numeric', month: '2-digit', day: '2-digit', weekday: 'short',
  }),
  time: new Intl.DateTimeFormat('ja-JP', {
    timeZone, hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false,
  }),
});

/** 残り時間：1時間以上は「h時間mm分」、未満は「mm:ss」 */
function remaining(ms) {
  const s = Math.max(0, Math.floor(ms / 1000));
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  return h > 0 ? `${h}時間${pad(m)}分` : `${pad(m)}:${pad(s % 60)}`;
}

const SOON_MS = 5 * 60 * 1000; // 残り5分を切ったら強調表示

function Clock({ label, timeZone, now }) {
  // 毎秒再描画されるので、フォーマッターはタイムゾーンごとに一度だけ作る
  const f = useMemo(() => formatters(timeZone), [timeZone]);
  return (
    <div className="clock">
      <span className="label">{label}</span>
      <span className="time">{f.time.format(now)}</span>
      <span className="date">{f.date.format(now)}</span>
    </div>
  );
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

  const left = closeAt - now.getTime();
  const close = new Date(closeAt);

  return (
    <div className="clocks">
      <Clock label="🇯🇵 日本時間" timeZone="Asia/Tokyo" now={now} />
      <Clock label="🇩🇪 ドイツ時間" timeZone="Europe/Berlin" now={now} />
      <div className={`clock countdown ${left < SOON_MS ? 'soon' : ''}`}>
        <span className="label">自動終了 {pad(close.getHours())}:{pad(close.getMinutes())}</span>
        <span className="time small">残り {remaining(left)}</span>
      </div>
    </div>
  );
}
