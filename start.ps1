$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (!(Get-Command java -ErrorAction SilentlyContinue)) { throw 'Install Java 17: https://adoptium.net/temurin/releases/?version=17' }
New-Item -ItemType Directory -Force server,server/plugins | Out-Null
if (!(Test-Path 'plugins/JSP-RPG.jar')) { throw 'Download and extract the Actions server artifact first.' }
Copy-Item 'plugins/JSP-RPG.jar' 'server/plugins/JSP-RPG.jar' -Force
if (Test-Path 'community-maps/haven.schem') {
    New-Item -ItemType Directory -Force 'server/plugins/JSP-RPG/maps' | Out-Null
    Copy-Item 'community-maps/haven.schem' 'server/plugins/JSP-RPG/maps/haven-compat.schem' -Force
}
$we = @(Get-ChildItem 'server/plugins' -Filter '*worldedit*.jar' -File)
if ($we.Count -eq 0 -and (Test-Path 'community-maps/worldedit-bukkit-7.2.15.jar')) {
    Copy-Item 'community-maps/worldedit-bukkit-7.2.15.jar' 'server/plugins/worldedit-bukkit-7.2.15.jar'
}
if ($we.Count -gt 1) { Write-Warning 'Multiple WorldEdit jars: town import may fail.' }
if (!(Test-Path 'server/paper.jar')) {
    $headers = @{'User-Agent'='JSP-RPG/0.1 (https://github.com/sungpil987/JSP-RPG)'}
    $builds = Invoke-RestMethod -Headers $headers -Uri 'https://fill.papermc.io/v3/projects/paper/versions/1.20.1/builds'
    $build = $builds | Where-Object { $_.channel -eq 'STABLE' } | Sort-Object id -Descending | Select-Object -First 1
    if (!$build) { $build = $builds | Sort-Object id -Descending | Select-Object -First 1 }
    $download = $build.downloads.'server:default'
    if (!$download.url) { throw 'Paper 1.20.1 not found. Download from https://papermc.io/downloads/paper and save as server/paper.jar.' }
    Invoke-WebRequest -UseBasicParsing -Headers $headers -Uri $download.url -OutFile 'server/paper.jar.part'
    if ($download.checksums.sha256 -and ((Get-FileHash 'server/paper.jar.part' -Algorithm SHA256).Hash.ToLower() -ne $download.checksums.sha256.ToLower())) { Remove-Item 'server/paper.jar.part'; throw 'Paper checksum mismatch' }
    Move-Item 'server/paper.jar.part' 'server/paper.jar'
}
Set-Location server
if (!(Test-Path 'server.properties')) { @('server-ip=127.0.0.1','online-mode=true','motd=JSP-RPG Development','difficulty=normal','view-distance=8','simulation-distance=6') | Set-Content -Encoding ASCII 'server.properties' }
if (!(Test-Path 'eula.txt')) { 'eula=false' | Set-Content -Encoding ASCII 'eula.txt' }
if (!(Select-String -Path eula.txt -Pattern '^eula=true\s*$' -Quiet)) { Write-Host 'Read https://aka.ms/MinecraftEULA and set server/eula.txt to eula=true only if you agree.'; exit 0 }
java -Xms1G -Xmx4G -jar paper.jar --nogui
