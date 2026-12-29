$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$expected = 'e29aa3457ee06d5c03ce86c35f1996f8'
$page = 'https://www.curseforge.com/minecraft/bukkit-plugins/mythicmobs/files/5271321'
$plugins = Join-Path $PSScriptRoot 'server/plugins'
$jar = Join-Path $plugins 'MythicMobs-5.6.2.jar'
New-Item -ItemType Directory -Force $plugins | Out-Null
$existing = @(Get-ChildItem $plugins -Filter '*MythicMobs*.jar' -File)
if ($existing.Count -gt 1 -or ($existing.Count -eq 1 -and (Get-FileHash $existing[0].FullName -Algorithm MD5).Hash.ToLower() -ne $expected)) {
    throw 'Move existing incompatible or duplicate MythicMobs jars outside server/plugins. Keep the configuration directory.'
}
if ($existing.Count -eq 0) {
    $candidate = Join-Path $env:USERPROFILE 'Downloads/MythicMobs-5.6.2.jar'
    if (!(Test-Path -LiteralPath $candidate) -or (Get-FileHash -LiteralPath $candidate -Algorithm MD5).Hash.ToLower() -ne $expected) {
        Write-Host 'CurseForge requires a browser download. Opening official free 5.6.2 page.'
        Start-Process $page
        Write-Host 'Click Download in the browser, then return here.'
        $candidate = (Read-Host 'Enter full path to downloaded jar, or press Enter to check Downloads').Trim().Trim('"')
        if (!$candidate) { $candidate = Join-Path $env:USERPROFILE 'Downloads/MythicMobs-5.6.2.jar' }
    }
    if (!(Test-Path -LiteralPath $candidate -PathType Leaf)) { throw 'Jar not found. Download the file and rerun installer.' }
    if ((Get-FileHash -LiteralPath $candidate -Algorithm MD5).Hash.ToLower() -ne $expected) { throw 'Checksum mismatch. Download official 5.6.2 from the linked page.' }
    Copy-Item -LiteralPath $candidate -Destination $jar
} else { $jar = $existing[0].FullName }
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
