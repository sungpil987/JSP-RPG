$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$root = Join-Path $PSScriptRoot 'server/plugins/MythicMobs'
$log = Join-Path $PSScriptRoot 'server/logs/latest.log'
if (!(Test-Path $log) -or !(Test-Path $root)) { throw 'Start server with MythicMobs first.' }
if (Select-String -Path $log -Pattern 'Error occurred while enabling MythicMobs|Disabling MythicMobs.*' -Quiet) {
    # A normal shutdown also logs Disabling; only reject actual startup failure.
    if (Select-String -Path $log -Pattern 'Error occurred while enabling MythicMobs' -Quiet) { throw 'MythicMobs failed to enable. Fix initialization first.' }
}
if (!(Select-String -Path $log -Pattern 'Enabling MythicMobs' -Quiet)) { throw 'No MythicMobs startup found in latest.log.' }
foreach ($folder in @('Mobs','Skills')) {
    $source = Join-Path $PSScriptRoot "optional-mythic/$folder"
    $dest = Join-Path $root $folder
    if (!(Test-Path $dest -PathType Container)) { throw "Missing generated directory: $dest. Start server first." }
    Get-ChildItem $source -Filter '*.yml' -File | ForEach-Object {
        $out = Join-Path $dest $_.Name
        if (!(Test-Path $out)) { Copy-Item $_.FullName $out }
        else { Write-Host "Preserving existing $out" }
    }
}
Write-Host 'JSP Mythic content copied. Restart server and test mm mobs list.'
