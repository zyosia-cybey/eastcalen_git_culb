# register-task.ps1 で登録した自動起動タスクを削除する
param([string]$TaskName = 'EastGermanyCalendar')
Unregister-ScheduledTask -TaskName $TaskName -Confirm:$false
Write-Host "タスク '$TaskName' を削除しました。"
