# 毎朝 5:30 に start.ps1 を実行するタスクを Windows タスクスケジューラに登録する
# （ログオン中のユーザーで実行。PCが起動・ログオンしている必要があります）
param(
    [string]$StartTime = '05:30',
    [string]$TaskName = 'EastGermanyCalendar'
)
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$script = Join-Path $root 'start.ps1'

$action = New-ScheduledTaskAction -Execute 'powershell.exe' `
    -Argument "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File `"$script`"" `
    -WorkingDirectory $root
$trigger = New-ScheduledTaskTrigger -Daily -At $StartTime
$settings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries `
    -ExecutionTimeLimit (New-TimeSpan -Hours 1) -MultipleInstances IgnoreNew

Register-ScheduledTask -TaskName $TaskName -Action $action -Trigger $trigger -Settings $settings `
    -Description '旧東ドイツ観光名所カレンダーを5:30に起動（5:50に自動終了）' -Force | Out-Null
Write-Host "タスク '$TaskName' を登録しました（毎日 $StartTime 起動）。"
