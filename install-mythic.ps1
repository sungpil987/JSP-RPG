$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$headers = @{'User-Agent'='JSP-RPG/0.2 (https://github.com/sungpil987/JSP-RPG)'}
$versions = Invoke-RestMethod -Headers $headers -Uri 'https://api.modrinth.com/v2/project/mythicmobs/version'
$v = $versions | Where-Object { $_.version_number -eq '5.7.2' -and $_.game_versions -contains '1.20.1' -and $_.loaders -contains 'paper' } | Select-Object -First 1
if (!$v) { throw 'Compatible MythicMobs 5.7.2 not found; see https://modrinth.com/plugin/mythicmobs/version/5.7.2' }
$file = $v.files | Where-Object { $_.primary } | Select-Object -First 1
if (!$file) { $file = $v.files | Select-Object -First 1 }
if (!$file.hashes.sha512) { throw 'Missing checksum' }
New-Item -ItemType Directory -Force 'server/plugins','server/plugins/MythicMobs/Mobs','server/plugins/MythicMobs/Skills' | Out-Null
$existing = @(Get-ChildItem 'server/plugins' -Filter '*MythicMobs*.jar')
if ($existing.Count -gt 0) { throw 'MythicMobs is already installed. Avoid duplicate plugin jars.' }
Invoke-WebRequest -UseBasicParsing -Headers $headers -Uri $file.url -OutFile 'server/plugins/MythicMobs.jar.part'
if ((Get-FileHash 'server/plugins/MythicMobs.jar.part' -Algorithm SHA512).Hash.ToLower() -ne $file.hashes.sha512.ToLower()) { Remove-Item 'server/plugins/MythicMobs.jar.part'; throw 'Checksum mismatch' }
Move-Item 'server/plugins/MythicMobs.jar.part' 'server/plugins/MythicMobs.jar'
Copy-Item 'optional-mythic/Mobs/JSPMobs.yml' 'server/plugins/MythicMobs/Mobs/JSPMobs.yml'
Copy-Item 'optional-mythic/Skills/JSPSkills.yml' 'server/plugins/MythicMobs/Skills/JSPSkills.yml'
Write-Host 'Installed optional MythicMobs. Start the server, then test /mm mobs spawn JSPGuardian 1.'
