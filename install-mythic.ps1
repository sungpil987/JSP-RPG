$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$headers = @{'User-Agent'='JSP-RPG/0.2 (https://github.com/sungpil987/JSP-RPG)'}
$plugins = Join-Path $PSScriptRoot 'server/plugins'
New-Item -ItemType Directory -Force $plugins | Out-Null
$v = Invoke-RestMethod -Headers $headers -Uri 'https://api.modrinth.com/v2/version/FTWvGuE5'
if ($v.project_id -ne 'NLuc7Jjh' -or $v.game_versions -notcontains '1.20.1') { throw 'Unexpected MythicMobs release metadata.' }
$f = $v.files | Where-Object { $_.primary } | Select-Object -First 1
if (!$f -or !$f.hashes.sha512) { throw 'Missing official file metadata.' }
$jar = Join-Path $plugins 'MythicMobs-5.7.2.jar'
$existing = @(Get-ChildItem $plugins -Filter '*MythicMobs*.jar' -File)
if ($existing.Count -eq 1 -and (Get-FileHash $existing[0].FullName -Algorithm SHA512).Hash.ToLower() -eq $f.hashes.sha512.ToLower()) {
    Write-Host 'Correct MythicMobs 5.7.2 jar installed. Start server to check initialization.'
    exit 0
}
Write-Host 'Stop server before continuing. Existing MythicMobs files will be backed up.'
if ((Read-Host 'Type YES if server is stopped') -cne 'YES') { exit 1 }
$temp = Join-Path $PSScriptRoot 'mythic-download.jar.part'
try {
    Invoke-WebRequest -UseBasicParsing -Headers $headers -Uri $f.url -OutFile $temp
    if ((Get-FileHash $temp -Algorithm SHA512).Hash.ToLower() -ne $f.hashes.sha512.ToLower()) { throw 'SHA512 mismatch' }
    $backup = Join-Path $PSScriptRoot ('mythic-backup-' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff'))
    New-Item -ItemType Directory -Path $backup | Out-Null
    foreach ($old in $existing) { Move-Item -LiteralPath $old.FullName -Destination $backup }
    $config = Join-Path $plugins 'MythicMobs'
    if (Test-Path $config) { Move-Item -LiteralPath $config -Destination $backup }
    Move-Item -LiteralPath $temp -Destination $jar
    Write-Host "Installed $jar. Backup: $backup"
} finally { if (Test-Path $temp) { Remove-Item $temp } }
Write-Host 'Start server, check plugins and mm version. Stop before running apply-mythic-content.bat.'
