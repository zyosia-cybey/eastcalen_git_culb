import { useEffect, useState } from 'react';

/** 写真はサーバーのキャッシュから表示し、取得できない場合は Wikimedia を直接参照する */
function Photo({ landmark, className }) {
  const [src, setSrc] = useState(landmark.photo);
  useEffect(() => setSrc(landmark.photo), [landmark.photo]);
  return (
    <img
      className={className}
      src={src}
      alt={landmark.nameJa}
      loading="lazy"
      onError={() => { if (src !== landmark.remoteUrl) setSrc(landmark.remoteUrl); }}
    />
  );
}

export default function Landmarks({ landmarks, featured, month }) {
  const [selected, setSelected] = useState(null);
  useEffect(() => setSelected(null), [month]);

  const shown = selected || featured;
  if (!shown) return <div className="card landmark">名所を読み込み中…</div>;

  return (
    <div className="card landmark">
      <div className="landmark-title">
        <span className="badge">{selected ? '名所ギャラリー' : `${month}月の名所`}</span>
        <h2>{shown.nameJa}</h2>
        <span className="de">{shown.nameDe}・{shown.place}</span>
      </div>
      <Photo landmark={shown} className="hero" />
      <p className="desc">{shown.description}</p>
      <p className="credit">
        写真: <a href={shown.credit} target="_blank" rel="noreferrer">Wikimedia Commons</a>
      </p>

      <div className="thumbs">
        {landmarks.map((l) => (
          <button
            key={l.id}
            className={`thumb ${l.id === shown.id ? 'active' : ''}`}
            onClick={() => setSelected(l.id === featured?.id ? null : l)}
            title={`${l.month}月：${l.nameJa}`}
          >
            <Photo landmark={l} />
            <span>{l.month}月</span>
          </button>
        ))}
      </div>
    </div>
  );
}
