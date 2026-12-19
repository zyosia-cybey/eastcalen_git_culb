import { useEffect, useState } from 'react';
import { api } from '../api.js';

const REFRESH_MS = 10 * 60 * 1000;
const DAY_LABEL = ['今日', '明日', '明後日'];

// WMO天気コード → [アイコン, 日本語]。[最小コード, 最大コード, アイコン, 表記] の順に判定する
const WEATHER_CODES = [
  [0, 0, '☀️', '快晴'],
  [1, 1, '🌤️', '晴れ'],
  [2, 2, '⛅', '晴れ時々曇り'],
  [3, 3, '☁️', '曇り'],
  [45, 48, '🌫️', '霧'],
  [51, 57, '🌦️', '霧雨'],
  [61, 67, '🌧️', '雨'],
  [71, 77, '🌨️', '雪'],
  [80, 82, '🌦️', 'にわか雨'],
  [85, 86, '🌨️', 'にわか雪'],
  [95, Infinity, '⛈️', '雷雨'],
];

function describe(code) {
  const hit = WEATHER_CODES.find(([min, max]) => code >= min && code <= max);
  return hit ? [hit[2], hit[3]] : ['❔', '不明'];
}

const round = (v) => Math.round(v);

function CityWeather({ name, data: w }) {
  const { current, daily } = w;
  const [icon, label] = describe(current.weather_code);
  return (
    <div className="city">
      <h3>{name}</h3>
      <div className="now">
        <span className="icon">{icon}</span>
        <div>
          <div className="temp">{round(current.temperature_2m)}℃</div>
          <div className="label">{label}</div>
        </div>
      </div>
      <div className="meta">
        体感 {round(current.apparent_temperature)}℃ ／ 湿度 {current.relative_humidity_2m}% ／ 風 {round(current.wind_speed_10m)}km/h
      </div>
      <ul className="days">
        {daily.time.map((t, i) => {
          const [ic, lb] = describe(daily.weather_code[i]);
          return (
            <li key={t}>
              <span>{DAY_LABEL[i]}</span>
              <span title={lb}>{ic}</span>
              <span>
                <b className="hi">{round(daily.temperature_2m_max[i])}°</b>/
                <b className="lo">{round(daily.temperature_2m_min[i])}°</b>
              </span>
              <span className="pop">☂{daily.precipitation_probability_max[i]}%</span>
            </li>
          );
        })}
      </ul>
    </div>
  );
}

export default function Weather() {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    const load = () => api.weather()
      .then((d) => { setData(d); setError(''); })
      .catch((e) => setError(e.message));
    load();
    const t = setInterval(load, REFRESH_MS);
    return () => clearInterval(t);
  }, []);

  return (
    <div className="card weather">
      <h2>現地の天気</h2>
      {error && <p className="err">天気を取得できません: {error}</p>}
      {!data && !error && <p>読み込み中…</p>}
      {data && (
        <div className="cities">
          {data.cities.map((c) => <CityWeather key={c.id} name={c.name} data={c.data} />)}
        </div>
      )}
      <p className="credit">
        出典: <a href="https://open-meteo.com/" target="_blank" rel="noreferrer">Open-Meteo</a>（現地時間・10分ごと更新）
      </p>
    </div>
  );
}
