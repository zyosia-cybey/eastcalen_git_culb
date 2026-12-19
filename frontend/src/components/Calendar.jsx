import { useEffect, useState } from 'react';
import { api } from '../api.js';
import { dateKey, ymKey } from '../utils.js';
import DayCell from './DayCell.jsx';

const WEEK = ['日', '月', '火', '水', '木', '金', '土'];

/** 日曜始まりの月表示用に、日付（空きマスは null）を7の倍数個並べる */
function monthCells(year, month) {
  const firstDow = new Date(year, month - 1, 1).getDay();
  const days = new Date(year, month, 0).getDate();
  const cells = Array(firstDow).fill(null);
  for (let d = 1; d <= days; d++) cells.push(d);
  while (cells.length % 7 !== 0) cells.push(null);
  return cells;
}

function todayKey() {
  const now = new Date();
  return dateKey(now.getFullYear(), now.getMonth() + 1, now.getDate());
}

const classNames = (...names) => names.filter(Boolean).join(' ');

export default function Calendar({
  year, month, maxLength, canPrev, canNext, onPrev, onNext, periodLabel,
}) {
  const [holidays, setHolidays] = useState({});
  const [schedules, setSchedules] = useState({});
  const [loadError, setLoadError] = useState('');

  useEffect(() => {
    api.holidays(year).then(setHolidays).catch(() => setHolidays({}));
  }, [year]);

  useEffect(() => {
    setSchedules({});
    setLoadError('');
    api.schedules(ymKey(year, month))
      .then(setSchedules)
      .catch((e) => setLoadError(`予定を読み込めませんでした: ${e.message}`));
  }, [year, month]);

  const today = todayKey();
  const monthPrefix = ymKey(year, month);
  const monthHolidays = Object.entries(holidays).filter(([k]) => k.startsWith(monthPrefix));

  return (
    <div className="calendar card">
      <div className="cal-head">
        <button className="nav" onClick={onPrev} disabled={!canPrev} aria-label="前の月">‹ 前月</button>
        <h2>{year}年 {month}月</h2>
        <button className="nav" onClick={onNext} disabled={!canNext} aria-label="次の月">次月 ›</button>
      </div>
      <p className="period">
        {periodLabel}　／　祝日は日本（東京）の国民の祝日　／　予定は各日{maxLength}文字まで
      </p>
      {loadError && <p className="err">{loadError}</p>}

      <div className="grid">
        {WEEK.map((w, i) => (
          <div key={w} className={classNames('dow', i === 0 && 'sun', i === 6 && 'sat')}>{w}</div>
        ))}
        {monthCells(year, month).map((d, i) => {
          if (d === null) return <div key={`e${i}`} className="cell empty" />;
          const key = dateKey(year, month, d);
          const dow = i % 7;
          const holiday = holidays[key];
          return (
            <DayCell
              key={key}
              dateKey={key}
              day={d}
              className={classNames(
                'cell',
                (holiday || dow === 0) && 'sun',
                !holiday && dow === 6 && 'sat',
                key === today && 'today',
              )}
              holiday={holiday}
              initial={schedules[key] || ''}
              maxLength={maxLength}
              onSaved={(text) => setSchedules((s) => ({ ...s, [key]: text }))}
            />
          );
        })}
      </div>

      {monthHolidays.length > 0 && (
        <ul className="holiday-list">
          {monthHolidays.map(([k, name]) => (
            <li key={k}>{Number(k.slice(8))}日：{name}</li>
          ))}
        </ul>
      )}
    </div>
  );
}
