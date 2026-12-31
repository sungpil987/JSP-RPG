$ErrorActionPreference = 'Stop'
$fixture = Join-Path ([System.IO.Path]::GetTempPath()) ("jsp install " + [guid]::NewGuid())
New-Item -ItemType Directory -Force $fixture | Out-Null
try {
    Copy-Item (Join-Path $PSScriptRoot '../start.ps1') $fixture
    $script = Join-Path $fixture 'start.ps1'
    New-Item -ItemType Directory (Join-Path $fixture 'plugins') | Out-Null
    'packaged plugin' | Set-Content (Join-Path $fixture 'plugins/JSP-RPG.jar')
    & $script -PrepareOnly
    if ((Get-Content 'server/eula.txt' -Raw).Trim() -ne 'eula=false') { throw 'Fresh install EULA' }
    if ((Test-Path 'server/paper.jar') -or (Test-Path 'server/plugins/JSP-RPG.jar')) { throw 'EULA gate' }
    if (!(Select-String -Path 'server/server.properties' -Pattern 'server-ip=127.0.0.1' -SimpleMatch -Quiet)) { throw 'Fresh install local binding' }

    'eula=true' | Set-Content -Encoding ASCII 'server/eula.txt'
    'server-port=25577' | Set-Content -Encoding ASCII 'server/server.properties'
    New-Item -ItemType Directory -Force 'server/world/playerdata','server/plugins/JSP-RPG/maps','community-maps' | Out-Null
    'existing player' | Set-Content 'server/world/playerdata/example.dat'
    'custom map' | Set-Content 'server/plugins/JSP-RPG/maps/haven-compat.schem'
    'bundled map' | Set-Content 'community-maps/haven.schem'
    & $script -PrepareOnly
    if ((Get-Content 'server/server.properties' -Raw).Trim() -ne 'server-port=25577') { throw 'Server properties changed' }
    if ((Get-Content 'server/world/playerdata/example.dat' -Raw).Trim() -ne 'existing player') { throw 'Player data changed' }
    if ((Get-Content 'server/plugins/JSP-RPG/maps/haven-compat.schem' -Raw).Trim() -ne 'custom map') { throw 'Custom map changed' }
    if ((Get-Content 'server/plugins/JSP-RPG.jar' -Raw).Trim() -ne 'packaged plugin') { throw 'Plugin update missing' }

    $held = [System.IO.File]::Open((Join-Path $fixture 'server/.jsp-launch.lock'), 'Open', 'ReadWrite', 'None')
    try {
        $refused = $false
        try { & $script -PrepareOnly }
        catch { $refused = $_.Exception.Message -like '*Could not lock this server folder*' }
        if (!$refused) { throw 'A second launch should fail without touching server files' }
    } finally { $held.Dispose() }
    Write-Host 'Windows launcher verified EULA, local binding, update preservation and duplicate launch guard.'
} finally {
    Set-Location $PSScriptRoot
    Remove-Item $fixture -Recurse -Force
}
