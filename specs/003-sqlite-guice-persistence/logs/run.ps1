param([Parameter(Mandatory=$true)][string]$Name, [Parameter(Mandatory=$true)][string]$Command)
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
$OutputEncoding = [Console]::OutputEncoding
$ErrorActionPreference = 'Continue'
$logPath = Join-Path $PSScriptRoot ($Name + '.log')
"COMMAND: $Command`nDIRECTORY: $(Get-Location)`nUTC: $([DateTime]::UtcNow.ToString('o'))" | Set-Content -Encoding utf8 $logPath
Invoke-Expression "$Command 2>&1" | ForEach-Object { "$_" } | Tee-Object -FilePath $logPath -Append
$commandCode = $LASTEXITCODE
"EXIT CODE: $commandCode" | Tee-Object -FilePath $logPath -Append
exit $commandCode
