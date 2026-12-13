# アプリを起動する（タスクスケジューラから毎朝5:30に実行される想定）
#  1. Javaサーバーを起動
#  2. Microsoft Edge をアプリモード（一時プロファイル）で開く
#  3. 自動終了時刻(既定 05:50) になるか、終了ボタンでサーバーが止まったら Edge の画面を閉じる
param(
    [int]$Port = 8080,
    [string]$CloseTime = '05:50'
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$url = "http://127.0.0.1:$Port/"
# Edge のプロファイル（キャッシュ等で約100MBになる）は data の外の一時フォルダに作り、終了時に削除する
$profileDir = Join-Path $env:TEMP 'EastGermanyCalendar-edge'
$logDir = Join-Path $root 'data\logs'
New-Item -ItemType Directory -Force $profileDir, $logDir | Out-Null

if (-not (Test-Path (Join-Path $root 'backend\out\eastcalen\App.class'))) {
    & (Join-Path $root 'build.ps1')
}

# --- 終了時刻（今日の時刻を過ぎていれば翌日） ---
$closeAt = [datetime]::Today.Add([timespan]::Parse($CloseTime))
if ($closeAt -le (Get-Date)) { $closeAt = $closeAt.AddDays(1) }

# --- Javaサーバー起動（既に起動済みなら再利用） ---
function Invoke-Local([string]$path, [string]$method = 'GET') {
    # プロキシ設定の影響を受けないよう直接接続する
    $req = [System.Net.WebRequest]::Create("$url$path")
    $req.Method = $method
    $req.Proxy = $null
    $req.Timeout = 3000
    if ($method -eq 'POST') { $req.ContentLength = 0 }
    $res = $req.GetResponse(); $res.Close()
}
function Test-Server {
    try { Invoke-Local 'api/config'; $true } catch { $false }
}
$java = $null
if (-not (Test-Server)) {
    $java = Start-Process java -WorkingDirectory $root -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput (Join-Path $logDir 'server.log') `
        -RedirectStandardError (Join-Path $logDir 'server-error.log') `
        -ArgumentList '-Dfile.encoding=UTF-8', "-Dapp.port=$Port", "-Dapp.closeTime=$CloseTime",
                      '-cp', 'backend\out', 'eastcalen.App'
    $deadline = (Get-Date).AddSeconds(30)
    while (-not (Test-Server)) {
        if ($java.HasExited -or (Get-Date) -gt $deadline) { throw 'サーバーを起動できませんでした（data\logs を確認してください）' }
        Start-Sleep -Milliseconds 500
    }
}

# --- Edge をアプリモードで表示 ---
$edge = @(
    "${env:ProgramFiles(x86)}\Microsoft\Edge\Application\msedge.exe",
    "$env:ProgramFiles\Microsoft\Edge\Application\msedge.exe"
) | Where-Object { Test-Path $_ } | Select-Object -First 1
if ($edge) {
    Start-Process $edge -ArgumentList "--app=$url", "--user-data-dir=`"$profileDir`"",
        '--start-maximized', '--no-first-run', '--no-default-browser-check',
        '--disk-cache-size=1048576', '--disable-component-update'
} else {
    Start-Process $url   # Edge が無い場合は既定のブラウザー
}

# --- 終了待ち ---
while ((Get-Date) -lt $closeAt) {
    if ($java -and $java.HasExited) { break }      # 終了ボタンが押された
    if (-not $java -and -not (Test-Server)) { break }
    Start-Sleep -Seconds 2
}

# --- 画面とサーバーを閉じる ---
Start-Sleep -Seconds 2   # 画面側の「終了しました」表示を待つ
$escaped = [regex]::Escape($profileDir)
Get-CimInstance Win32_Process -Filter "Name = 'msedge.exe'" |
    Where-Object { $_.CommandLine -match $escaped } |
    ForEach-Object { try { Stop-Process -Id $_.ProcessId -Force -ErrorAction Stop } catch {} }
if ($java -and -not $java.HasExited) {
    try { Invoke-Local 'api/shutdown' 'POST' } catch {}
    Start-Sleep -Seconds 2
    if (-not $java.HasExited) { Stop-Process -Id $java.Id -Force }
}

# --- 一時プロファイルを削除（Edge のプロセス終了を待って再試行） ---
for ($i = 0; $i -lt 10 -and (Test-Path $profileDir); $i++) {
    Start-Sleep -Seconds 1
    Remove-Item -Recurse -Force $profileDir -ErrorAction SilentlyContinue
}
