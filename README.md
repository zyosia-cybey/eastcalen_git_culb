# 旧東ドイツ 観光名所カレンダー

旧東ドイツ地域の観光名所の写真を眺めながら、日ごとの予定を入力できるカレンダーです。

- **バックエンド**: Java 21（JDK標準の HTTP サーバーのみ。Maven 等は不要）
- **フロントエンド**: React 19 + Vite

## 機能

| 指示 | 実装 |
|---|---|
| カレンダー形式・東京の祝日 | 日本の国民の祝日（振替休日・国民の休日を含む）を Java で計算し赤字表示 |
| 日ごとの予定をテキスト入力 | 各日の入力欄。入力欄から離れる／Enter で自動保存（`data/schedules.tsv`） |
| 入力は30文字まで | 画面とサーバーの両方で30文字に制限（残り文字数を表示） |
| 表示期間 2026年12月 | 2026年12月から開始（〜2027年11月の12か月）。今月が期間内なら今月を表示 |
| 月次でページ切り替え | 「‹ 前月」「次月 ›」ボタン |
| ドイツ時間と日本時間 | 画面上部に秒単位で表示 |
| 観光名所の実写真12枚 | Wikimedia Commons の写真。月ごとに1か所を大きく表示し、12枚をギャラリー表示 |
| ベルリン・ドレスデンの天気 | Open-Meteo（APIキー不要）から現在の天気と3日間予報。10分ごと更新 |
| 5:30自動起動・5:50自動終了 | タスクスケジューラで 5:30 に `start.ps1` を実行、5:50 にサーバーと画面を自動終了 |
| 予定のCSV出力 | 「CSV出力（○月）」「CSV出力（全件）」ボタン（Excel で開けるBOM付きUTF-8） |

## 使い方

```powershell
.\build.ps1          # 初回・ソース変更時にビルド
.\start.ps1          # 起動（Edge のアプリ画面で開きます）
.\register-task.ps1  # 毎朝 5:30 の自動起動を登録
.\unregister-task.ps1 # 自動起動の登録を削除
```

- 画面右上の「終了」ボタンで、いつでも手動終了できます。
- 自動終了時刻は「次に来る 5:50」です。5:50 以降に手動で起動した場合は、翌朝 5:50 まで（または終了ボタンまで）起動したままになります。
- 自動起動には PC が起動してログオンしている必要があります。

## 設定変更

| 項目 | 方法 |
|---|---|
| 起動時刻 | `.\register-task.ps1 -StartTime 06:00` |
| 終了時刻・ポート | `.\start.ps1 -CloseTime 06:20 -Port 8080`（タスクの引数も合わせて変更） |
| 表示期間 | `java -Dapp.firstMonth=2026-01 -Dapp.lastMonth=2026-12 ...`（`start.ps1` 内の起動引数に追加） |
| 名所・写真 | `backend/src/eastcalen/Landmarks.java` |

## フォルダ構成

```
backend/src/eastcalen/  Java ソース（App, JapaneseHolidays, ScheduleStore, Landmarks, WeatherService）
backend/web/            React のビルド結果（Java サーバーが配信）
frontend/               React ソース
data/                   予定データ・写真キャッシュ（再圧縮済み）・ログ（Edge のプロファイルは一時フォルダに作り終了時に削除）
```

開発時は `java -cp backend/out eastcalen.App` でサーバーを起動したうえで、`frontend` で `npm run dev` を実行すると、ホットリロードで画面を確認できます。

## 写真・データの出典

- 写真: Wikimedia Commons（各写真の「Wikimedia Commons」リンクから撮影者・ライセンスを確認できます）。初回表示時に `data/photos` にキャッシュします。
- 天気: [Open-Meteo](https://open-meteo.com/)
