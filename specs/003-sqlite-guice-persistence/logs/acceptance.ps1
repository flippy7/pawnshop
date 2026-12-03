$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
$OutputEncoding = [Console]::OutputEncoding
$env:JAVA_TOOL_OPTIONS = '-Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8'
$runner = Join-Path $PSScriptRoot 'run.ps1'
function Invoke-Check([string]$name, [string]$command, [int]$expected = 0) {
    & $runner -Name $name -Command $command | Select-Object -Last 3
    if ($LASTEXITCODE -ne $expected) { throw "Неочікуваний код $name : $LASTEXITCODE" }
}
Invoke-Check '14-java-version' 'java -version'
Invoke-Check '15-javac-version' 'javac -version'
Invoke-Check '16-maven-version' 'mvn -version'
Invoke-Check '17-final-default' 'mvn exec:exec'
$databaseHash = (Get-FileHash target/pawnshop.db).Hash
Invoke-Check '18-final-all-repeat' "mvn exec:exec '-Dexec.args=-Dfile.encoding=UTF-8 -cp %classpath pawnshop.Main all'"
Invoke-Check '19-final-verify' "mvn exec:exec '-Dexec.args=-Dfile.encoding=UTF-8 -cp %classpath pawnshop.Main verify'"
$beforeDb = (Get-FileHash target/pawnshop.db).Hash
$beforeHtml = (Get-FileHash target/collateral-items.html).Hash
Invoke-Check '20-final-fault' "mvn exec:exec '-Dexec.args=-Dfile.encoding=UTF-8 -cp %classpath pawnshop.Main fault-check'" 1
Invoke-Check '21-final-unknown' "mvn exec:exec '-Dexec.args=-Dfile.encoding=UTF-8 -cp %classpath pawnshop.Main unknown'" 1
Invoke-Check '22-final-extra' "mvn exec:exec '-Dexec.args=-Dfile.encoding=UTF-8 -cp %classpath pawnshop.Main all extra'" 1
if ($beforeDb -ne (Get-FileHash target/pawnshop.db).Hash -or $beforeHtml -ne (Get-FileHash target/collateral-items.html).Hash) { throw 'Аварійні режими змінили файли' }
"PASS: аварійні режими зберегли SHA256 БД $beforeDb та HTML $beforeHtml" | Set-Content -Encoding utf8 (Join-Path $PSScriptRoot '23-file-hashes.log')
Invoke-Check '24-final-test' 'mvn test'
Invoke-Check '25-inspect-db' "mvn exec:exec '-Dexec.classpathScope=test' '-Dexec.args=-Dfile.encoding=UTF-8 -cp %classpath pawnshop.PersistenceVerification inspect'"
Invoke-Check '26-empty-report' "mvn exec:exec '-Dexec.classpathScope=test' '-Dexec.args=-Dfile.encoding=UTF-8 -cp %classpath pawnshop.PersistenceVerification empty-report'"
Invoke-Check '27-offline-all' "mvn -o exec:exec '-Dexec.args=-Dfile.encoding=UTF-8 -cp %classpath pawnshop.Main all'"
Get-Item -LiteralPath 'target/pawnshop.db', 'target/collateral-items.html' | Out-String | Set-Content -Encoding utf8 (Join-Path $PSScriptRoot '28-artifacts.log')
Start-Process -FilePath (Resolve-Path -LiteralPath 'target/collateral-items.html').Path
'COMMAND: Start-Process -FilePath (Resolve-Path -LiteralPath ''target/collateral-items.html'').Path; відкрито локальний HTML' | Set-Content -Encoding utf8 (Join-Path $PSScriptRoot '29-open-browser.log')
