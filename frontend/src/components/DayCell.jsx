import { useEffect, useState } from 'react';
import { api } from '../api.js';
import { charCount, truncate } from '../utils.js';

const STATUS_LABEL = { saving: '保存中…', saved: '保存しました', error: '保存失敗' };

/** カレンダーの1日分。入力欄から離れる／Enter で保存する。 */
export default function DayCell({ dateKey, day, className, holiday, initial, maxLength, onSaved }) {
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
      const res = await api.saveSchedule(dateKey, value);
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
        aria-label={`${dateKey} の予定`}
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
        <span className={`status ${status}`} title={message}>{STATUS_LABEL[status] ?? ''}</span>
        <span className={`count ${count >= maxLength ? 'max' : ''}`}>{count}/{maxLength}</span>
      </div>
    </div>
  );
}
