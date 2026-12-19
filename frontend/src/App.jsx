import { useCallback, useEffect, useState } from 'react';
import { api } from './api.js';
import { fromMonthIndex, monthIndex, parseYm, ymLabel } from './utils.js';
import TopBar from './components/TopBar.jsx';
import Calendar from './components/Calendar.jsx';
import Landmarks from './components/Landmarks.jsx';
import Weather from './components/Weather.jsx';

/** 今月が表示期間内なら今月、そうでなければ期間の最初の月 */
function initialMonth(config) {
  const first = parseYm(config.firstMonth);
  const last = parseYm(config.lastMonth);
  const now = new Date();
  const today = { y: now.getFullYear(), m: now.getMonth() + 1 };
  const t = monthIndex(today);
  return t >= monthIndex(first) && t <= monthIndex(last) ? today : first;
}

function Message({ children }) {
  return <div className="closed">{children}</div>;
}

export default function App() {
  const [config, setConfig] = useState(null);
  const [current, setCurrent] = useState(null);
  const [landmarks, setLandmarks] = useState([]);
  const [closed, setClosed] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    api.config()
      .then((c) => {
        setConfig(c);
        setCurrent(initialMonth(c));
      })
      .catch((e) => setError(`サーバーに接続できません: ${e.message}`));
    api.landmarks().then(setLandmarks).catch(() => {});
  }, []);

  const finish = useCallback(async (manual) => {
    setClosed(true);
    if (manual) {
      try {
        await api.shutdown();
      } catch {
        // サーバーが既に停止していても画面は閉じる
      }
    }
    setTimeout(() => window.close(), 1000);
  }, []);

  const onAutoClose = useCallback(() => finish(false), [finish]);
  const onExit = () => {
    if (window.confirm('アプリを終了しますか？')) finish(true);
  };

  if (closed) {
    return (
      <Message>
        <h1>終了しました</h1>
        <p>このウィンドウは閉じてかまいません。</p>
      </Message>
    );
  }
  if (error) return <Message><p className="err">{error}</p></Message>;
  if (!config || !current) return <div className="loading">読み込み中…</div>;

  const curIdx = monthIndex(current);
  const firstIdx = monthIndex(parseYm(config.firstMonth));
  const lastIdx = monthIndex(parseYm(config.lastMonth));

  return (
    <div className="app">
      <TopBar closeAt={config.closeAt} current={current} onAutoClose={onAutoClose} onExit={onExit} />

      <main className="layout">
        <section className="left">
          <Calendar
            year={current.y}
            month={current.m}
            maxLength={config.maxLength}
            canPrev={curIdx > firstIdx}
            canNext={curIdx < lastIdx}
            onPrev={() => setCurrent(fromMonthIndex(curIdx - 1))}
            onNext={() => setCurrent(fromMonthIndex(curIdx + 1))}
            periodLabel={`表示期間：${ymLabel(config.firstMonth)}〜${ymLabel(config.lastMonth)}`}
          />
        </section>
        <aside className="right">
          <Landmarks
            landmarks={landmarks}
            featured={landmarks.find((l) => l.month === current.m)}
            month={current.m}
          />
          <Weather />
        </aside>
      </main>
    </div>
  );
}
