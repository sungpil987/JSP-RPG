$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$version = '5.6.2'
$expected = 'e29aa3457ee06d5c03ce86c35f1996f8'
$download = 'https://dev.curseforge.com/projects/mythicmobs/files/5271321/download'
$plugins = Join-Path $PSScriptRoot 'server/plugins'
$jar = Join-Path $plugins 'MythicMobs-5.6.2.jar'
New-Item -ItemType Directory -Force $plugins | Out-Null
$existing = @(Get-ChildItem $plugins -Filter '*MythicMobs*.jar' -File)
if ($existing.Count -gt 1 -or ($existing.Count -eq 1 -and (Get-FileHash $existing[0].FullName -Algorithm MD5).Hash.ToLower() -ne $expected)) {
    Write-Host 'Existing MythicMobs jar detected. Stop the server, move the old MythicMobs jar outside server/plugins, then retry.'
    $existing | Select-Object Name,Length | Format-Table
    throw 'Avoid duplicate or incompatible plugin jars. Existing configuration is preserved.'
}
if ($existing.Count -eq 0) {
    Write-Host 'Downloading official MythicMobs 5.6.2 (free)...'
    try {
        Invoke-WebRequest -UseBasicParsing -Uri $download -OutFile "$jar.part"
        if ((Get-FileHash "$jar.part" -Algorithm MD5).Hash.ToLower() -ne $expected) { throw 'File checksum mismatch' }
        Move-Item "$jar.part" $jar
    } catch {
        Remove-Item "$jar.part" -ErrorAction SilentlyContinue
        Write-Host 'Automatic download failed. Download the official jar from https://dev.curseforge.com/projects/mythicmobs/files/5271321'
        Write-Host "Place it in: $plugins"
        Write-Host 'Then run install-mythic.bat again.'
        throw
    }
} else { $jar = $existing[0].FullName; Write-Host 'Correct MythicMobs jar already installed.' }
foreach ($folder in @('Mobs','Skills')) {
    $source = Join-Path $PSScriptRoot "optional-mythic/$folder"
    $dest = Join-Path $plugins "MythicMobs/$folder"
    New-Item -ItemType Directory -Force $dest | Out-Null
    if (!(Test-Path $source)) { throw "Missing content folder: $source. Extract the complete server package." }
    Get-ChildItem $source -Filter '*.yml' -File | ForEach-Object {
        $out = Join-Path $dest $_.Name
        if (!(Test-Path $out)) { Copy-Item $_.FullName $out }
        else { Write-Host "Preserving existing $out" }
    }
}
Write-Host "Installed: $jar"
Write-Host 'Restart with start.bat. In console type: plugins, then mm version, then mm mobs list.'
Write-Host 'In game as OP: /mm mobs spawn JSPGuardian 1'
