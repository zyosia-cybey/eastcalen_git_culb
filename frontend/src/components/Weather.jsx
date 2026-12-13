import { useEffect, useState } from 'react';
import { api } from '../api.js';

// WMO天気コード → 日本語
function describe(code) {
  if (code === 0) return ['☀️', '快晴'];
  if (code === 1) return ['🌤️', '晴れ'];
  if (code === 2) return ['⛅', '晴れ時々曇り'];
  if (code === 3) return ['☁️', '曇り'];
  if (code === 45 || code === 48) return ['🌫️', '霧'];
  if (code >= 51 && code <= 57) return ['🌦️', '霧雨'];
  if (code >= 61 && code <= 67) return ['🌧️', '雨'];
  if (code >= 71 && code <= 77) return ['🌨️', '雪'];
  if (code >= 80 && code <= 82) return ['🌦️', 'にわか雨'];
  if (code === 85 || code === 86) return ['🌨️', 'にわか雪'];
  if (code >= 95) return ['⛈️', '雷雨'];
  return ['❔', '不明'];
}

const DAY_LABEL = ['今日', '明日', '明後日'];
const round = (v) => Math.round(v);

export default function Weather() {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    const load = () => api.weather()
      .then((d) => { setData(d); setError(''); })
      .catch((e) => setError(e.message));
    load();
    const t = setInterval(load, 10 * 60 * 1000);
    return () => clearInterval(t);
  }, []);

  return (
    <div className="card weather">
      <h2>現地の天気</h2>
      {error && <p className="err">天気を取得できません: {error}</p>}
      {!data && !error && <p>読み込み中…</p>}
      {data && (
        <div className="cities">
          {data.cities.map(({ id, name, data: w }) => {
            const [icon, label] = describe(w.current.weather_code);
            return (
              <div key={id} className="city">
                <h3>{name}</h3>
                <div className="now">
                  <span className="icon">{icon}</span>
                  <div>
                    <div className="temp">{round(w.current.temperature_2m)}℃</div>
                    <div className="label">{label}</div>
                  </div>
                </div>
                <div className="meta">
                  体感 {round(w.current.apparent_temperature)}℃ ／ 湿度 {w.current.relative_humidity_2m}% ／ 風 {round(w.current.wind_speed_10m)}km/h
                </div>
                <ul className="days">
                  {w.daily.time.map((t, i) => {
                    const [ic, lb] = describe(w.daily.weather_code[i]);
                    return (
                      <li key={t}>
                        <span>{DAY_LABEL[i]}</span>
                        <span title={lb}>{ic}</span>
                        <span>
                          <b className="hi">{round(w.daily.temperature_2m_max[i])}°</b>/
                          <b className="lo">{round(w.daily.temperature_2m_min[i])}°</b>
                        </span>
                        <span className="pop">☂{w.daily.precipitation_probability_max[i]}%</span>
                      </li>
                    );
                  })}
                </ul>
              </div>
            );
          })}
        </div>
      )}
      <p className="credit">
        出典: <a href="https://open-meteo.com/" target="_blank" rel="noreferrer">Open-Meteo</a>（現地時間・10分ごと更新）
      </p>
    </div>
  );
}
