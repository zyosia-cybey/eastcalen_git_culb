import { useCallback, useEffect, useState } from 'react';
import { api, ymKey } from './api.js';
import Clocks from './components/Clocks.jsx';
import Calendar from './components/Calendar.jsx';
import Landmarks from './components/Landmarks.jsx';
import Weather from './components/Weather.jsx';

function parseYm(s) {
  const [y, m] = s.split('-').map(Number);
  return { y, m };
}
const toIndex = ({ y, m }) => y * 12 + (m - 1);
const fromIndex = (i) => ({ y: Math.floor(i / 12), m: (i % 12) + 1 });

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
        const first = parseYm(c.firstMonth);
        const last = parseYm(c.lastMonth);
        const now = new Date();
        const today = { y: now.getFullYear(), m: now.getMonth() + 1 };
        // 今月が表示期間内なら今月、そうでなければ期間の最初の月を表示
        const inRange = toIndex(today) >= toIndex(first) && toIndex(today) <= toIndex(last);
        setCurrent(inRange ? today : first);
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

  const onExit = () => {
    if (window.confirm('アプリを終了しますか？')) finish(true);
  };

  if (closed) {
    return (
      <div className="closed">
        <h1>終了しました</h1>
        <p>このウィンドウは閉じてかまいません。</p>
      </div>
    );
  }
  if (error) return <div className="closed"><p className="err">{error}</p></div>;
  if (!config || !current) return <div className="loading">読み込み中…</div>;

  const firstIdx = toIndex(parseYm(config.firstMonth));
  const lastIdx = toIndex(parseYm(config.lastMonth));
  const curIdx = toIndex(current);
  const monthKey = ymKey(current.y, current.m);
  const landmark = landmarks.find((l) => l.month === current.m);

  return (
    <div className="app">
      <header className="topbar">
        <div className="brand">
          <span className="flag" aria-hidden="true"><i /><i /><i /></span>
          <div>
            <h1>旧東ドイツ 観光名所カレンダー</h1>
            <p className="sub">Sehenswürdigkeiten der ehemaligen DDR</p>
          </div>
        </div>
        <Clocks closeAt={config.closeAt} onAutoClose={() => finish(false)} />
        <div className="actions">
          <a className="btn" href={`/api/schedules.csv?month=${monthKey}`} download>
            CSV出力（{current.m}月）
          </a>
          <a className="btn" href="/api/schedules.csv" download>CSV出力（全件）</a>
          <button className="btn danger" onClick={onExit}>終了</button>
        </div>
      </header>

      <main className="layout">
        <section className="left">
          <Calendar
            year={current.y}
            month={current.m}
            maxLength={config.maxLength}
            canPrev={curIdx > firstIdx}
            canNext={curIdx < lastIdx}
            onPrev={() => setCurrent(fromIndex(curIdx - 1))}
            onNext={() => setCurrent(fromIndex(curIdx + 1))}
            periodLabel={`表示期間：${config.firstMonth.replace('-', '年')}月〜${config.lastMonth.replace('-', '年')}月`}
          />
        </section>
        <aside className="right">
          <Landmarks landmarks={landmarks} featured={landmark} month={current.m} />
          <Weather />
        </aside>
      </main>
    </div>
  );
}
