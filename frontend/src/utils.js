/** 文字数（絵文字なども1文字として数える） */
export const charCount = (s) => [...s].length;
export const truncate = (s, max) => [...s].slice(0, max).join('');

export const pad = (n) => String(n).padStart(2, '0');
export const ymKey = (y, m) => `${y}-${pad(m)}`;
export const dateKey = (y, m, d) => `${y}-${pad(m)}-${pad(d)}`;

/** 'yyyy-MM' → { y, m } */
export function parseYm(s) {
  const [y, m] = s.split('-').map(Number);
  return { y, m };
}

/** 年月を通し番号にする（前月・次月の計算と範囲判定用） */
export const monthIndex = ({ y, m }) => y * 12 + (m - 1);
export const fromMonthIndex = (i) => ({ y: Math.floor(i / 12), m: (i % 12) + 1 });

/** 'yyyy-MM' → 'yyyy年MM月' */
export const ymLabel = (s) => `${s.replace('-', '年')}月`;
