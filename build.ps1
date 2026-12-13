# フロントエンド(React)とバックエンド(Java)をビルドする
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path

Push-Location (Join-Path $root 'frontend')
try {
    if (-not (Test-Path 'node_modules')) { npm install --no-fund --no-audit }
    npm run build
    if ($LASTEXITCODE -ne 0) { throw 'フロントエンドのビルドに失敗しました' }
} finally { Pop-Location }

$out = Join-Path $root 'backend\out'
New-Item -ItemType Directory -Force $out | Out-Null
$sources = Get-ChildItem (Join-Path $root 'backend\src') -Recurse -Filter *.java | ForEach-Object FullName
javac -encoding UTF-8 -d $out $sources
if ($LASTEXITCODE -ne 0) { throw 'Javaのコンパイルに失敗しました' }

Write-Host 'ビルド完了。start.ps1 で起動できます。'
