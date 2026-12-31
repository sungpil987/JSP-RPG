param(
    [ValidateRange(1, 128)][int]$MaxHeapGb = 4,
    [switch]$PrepareOnly
)

$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

$javaPath = $null
if ($env:JAVA_HOME) {
    $configuredJava = Join-Path $env:JAVA_HOME 'bin/java.exe'
    if (Test-Path $configuredJava -PathType Leaf) { $javaPath = $configuredJava }
}
if (!$javaPath) {
    $javaCommand = Get-Command java -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if (!$javaCommand) { throw 'Install 64-bit Java 17: https://adoptium.net/temurin/releases/?version=17' }
    $javaPath = $javaCommand.Source
}
$javaOutput = & $javaPath --version
$javaExit = $LASTEXITCODE
$javaVersion = [regex]::Match(($javaOutput -join "`n"), '(?m)^\s*(?:openjdk|java)\s+(\d+)\b')
if ($javaExit -ne 0 -or !$javaVersion.Success -or [int]$javaVersion.Groups[1].Value -lt 17) {
    throw "JSP-RPG needs Java 17 or newer. Found: $javaPath"
}
if (!(Test-Path 'plugins/JSP-RPG.jar' -PathType Leaf)) {
    throw 'Extract the entire jsp-rpg-server Actions artifact into one folder before running start.bat.'
}

New-Item -ItemType Directory -Force server,server/plugins | Out-Null
$lockPath = Join-Path $PSScriptRoot 'server/.jsp-launch.lock'
try {
    $serverLock = [System.IO.File]::Open($lockPath, 'OpenOrCreate', 'ReadWrite', 'None')
} catch [System.IO.IOException] {
    throw 'Could not lock this server folder. Stop the other start.bat session and try again.'
}

try {
    if (!(Test-Path 'server/server.properties')) {
        @('server-ip=127.0.0.1','server-port=25565','online-mode=true','motd=JSP-RPG','difficulty=normal','view-distance=8','simulation-distance=6') |
            Set-Content -Encoding ASCII 'server/server.properties'
    }
    if (!(Test-Path 'server/eula.txt')) { 'eula=false' | Set-Content -Encoding ASCII 'server/eula.txt' }
    if (!(Select-String -Path 'server/eula.txt' -Pattern '^eula=true\s*$' -Quiet)) {
        Write-Host 'Read https://aka.ms/MinecraftEULA. If you agree, set eula=true in server/eula.txt and start again.'
        return
    }

    Copy-Item 'plugins/JSP-RPG.jar' 'server/plugins/JSP-RPG.jar' -Force
    $mapTarget = 'server/plugins/JSP-RPG/maps/haven-compat.schem'
    if ((Test-Path 'community-maps/haven.schem') -and !(Test-Path $mapTarget)) {
        New-Item -ItemType Directory -Force 'server/plugins/JSP-RPG/maps' | Out-Null
        Copy-Item 'community-maps/haven.schem' $mapTarget
    }
    $worldEdit = @(Get-ChildItem 'server/plugins' -Filter '*worldedit*.jar' -File)
    if ($worldEdit.Count -eq 0 -and (Test-Path 'community-maps/worldedit-bukkit-7.2.15.jar')) {
        Copy-Item 'community-maps/worldedit-bukkit-7.2.15.jar' 'server/plugins/worldedit-bukkit-7.2.15.jar'
    }
    if ($worldEdit.Count -gt 1) { Write-Warning 'Multiple WorldEdit jars: town import may fail.' }
    if ($PrepareOnly) { return }

    if (!(Test-Path 'server/paper.jar' -PathType Leaf)) {
        $headers = @{'User-Agent'='JSP-RPG (https://github.com/sungpil987/JSP-RPG)'}
        $builds = Invoke-RestMethod -Headers $headers -Uri 'https://fill.papermc.io/v3/projects/paper/versions/1.20.1/builds' -TimeoutSec 45
        $build = $builds | Where-Object { $_.channel -eq 'STABLE' } | Sort-Object id -Descending | Select-Object -First 1
        if (!$build) { $build = $builds | Sort-Object id -Descending | Select-Object -First 1 }
        $download = $build.downloads.'server:default'
        if (!$download.url -or !$download.checksums.sha256) { throw 'Paper 1.20.1 download or checksum missing.' }
        $partial = 'server/paper.jar.part'
        try {
            Invoke-WebRequest -UseBasicParsing -Headers $headers -Uri $download.url -OutFile $partial -TimeoutSec 120
            if ((Get-FileHash $partial -Algorithm SHA256).Hash.ToLowerInvariant() -ne $download.checksums.sha256.ToLowerInvariant()) {
                throw 'Paper checksum mismatch'
            }
            Move-Item $partial 'server/paper.jar'
        } finally {
            if (Test-Path $partial) { Remove-Item $partial }
        }
    }
    Set-Location server
    Write-Host 'When the console says Done, connect with Minecraft Java 1.20.1. Fresh installs use localhost:25565.'
    & $javaPath '-Xms512M' "-Xmx${MaxHeapGb}G" -jar paper.jar --nogui
    if ($LASTEXITCODE -ne 0) { throw "Paper exited with code $LASTEXITCODE. See server/logs/latest.log if available." }
} finally {
    $serverLock.Dispose()
}
