import { useEffect, useState } from 'react';
import { api, charCount, dateKey, truncate, ymKey } from '../api.js';

const WEEK = ['日', '月', '火', '水', '木', '金', '土'];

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

  const firstDow = new Date(year, month - 1, 1).getDay();
  const days = new Date(year, month, 0).getDate();
  const cells = [];
  for (let i = 0; i < firstDow; i++) cells.push(null);
  for (let d = 1; d <= days; d++) cells.push(d);
  while (cells.length % 7 !== 0) cells.push(null);

  const now = new Date();
  const todayKey = dateKey(now.getFullYear(), now.getMonth() + 1, now.getDate());
  const monthHolidays = Object.entries(holidays).filter(([k]) => k.startsWith(ymKey(year, month)));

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
          <div key={w} className={`dow ${i === 0 ? 'sun' : ''} ${i === 6 ? 'sat' : ''}`}>{w}</div>
        ))}
        {cells.map((d, i) => {
          if (d === null) return <div key={`e${i}`} className="cell empty" />;
          const key = dateKey(year, month, d);
          const dow = i % 7;
          const holiday = holidays[key];
          const cls = [
            'cell',
            holiday || dow === 0 ? 'sun' : '',
            !holiday && dow === 6 ? 'sat' : '',
            key === todayKey ? 'today' : '',
          ].join(' ');
          return (
            <DayCell
              key={key}
              dateKey={key}
              day={d}
              className={cls}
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

function DayCell({ dateKey: key, day, className, holiday, initial, maxLength, onSaved }) {
  const [text, setText] = useState(initial);
  const [status, setStatus] = useState(''); // '' | saving | saved | error
  const [message, setMessage] = useState('');
  const [composing, setComposing] = useState(false);

  useEffect(() => setText(initial), [initial]);

  const change = (value) => {
    // IME変換中は切り詰めない（確定時にチェック）
    setText(composing ? value : truncate(value, maxLength));
    setStatus('');
  };

  const save = async () => {
    const value = truncate(text.trim(), maxLength);
    if (value === initial) return;
    setStatus('saving');
    try {
      const res = await api.saveSchedule(key, value);
      setText(res.text);
      onSaved(res.text);
      setStatus('saved');
      setTimeout(() => setStatus((s) => (s === 'saved' ? '' : s)), 1500);
    } catch (e) {
      setStatus('error');
      setMessage(e.message);
    }
  };

  const count = charCount(text);

  return (
    <div className={className}>
      <div className="cell-top">
        <span className="day">{day}</span>
        {holiday && <span className="holiday">{holiday}</span>}
      </div>
      <textarea
        value={text}
        placeholder="予定を入力"
        rows={2}
        aria-label={`${key} の予定`}
        onChange={(e) => change(e.target.value.replace(/[\r\n]/g, ''))}
        onCompositionStart={() => setComposing(true)}
        onCompositionEnd={(e) => {
          setComposing(false);
          setText(truncate(e.currentTarget.value, maxLength));
        }}
        onKeyDown={(e) => {
          if (e.key === 'Enter' && !e.nativeEvent.isComposing) {
            e.preventDefault();
            e.currentTarget.blur();
          }
        }}
        onBlur={save}
      />
      <div className="cell-foot">
        <span className={`status ${status}`} title={message}>
          {status === 'saving' && '保存中…'}
          {status === 'saved' && '保存しました'}
          {status === 'error' && '保存失敗'}
        </span>
        <span className={`count ${count >= maxLength ? 'max' : ''}`}>{count}/{maxLength}</span>
      </div>
    </div>
  );
}
