import { csvUrl } from '../api.js';
import { ymKey } from '../utils.js';
import Clocks from './Clocks.jsx';

/** 上部バー：タイトル・時計・CSV出力・終了ボタン */
export default function TopBar({ closeAt, current, onAutoClose, onExit }) {
  return (
    <header className="topbar">
      <div className="brand">
        <span className="flag" aria-hidden="true"><i /><i /><i /></span>
        <div>
          <h1>旧東ドイツ 観光名所カレンダー</h1>
          <p className="sub">Sehenswürdigkeiten der ehemaligen DDR</p>
        </div>
      </div>
      <Clocks closeAt={closeAt} onAutoClose={onAutoClose} />
      <div className="actions">
        <a className="btn" href={csvUrl(ymKey(current.y, current.m))} download>
          CSV出力（{current.m}月）
        </a>
        <a className="btn" href={csvUrl()} download>CSV出力（全件）</a>
        <button className="btn danger" onClick={onExit}>終了</button>
      </div>
    </header>
  );
}
