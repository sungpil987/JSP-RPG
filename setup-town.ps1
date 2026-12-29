$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$headers = @{'User-Agent'='JSP-RPG/0.6 (https://github.com/sungpil987/JSP-RPG)'}
$plugins = Join-Path $PSScriptRoot 'server/plugins'
$maps = Join-Path $plugins 'JSP-RPG/maps'
New-Item -ItemType Directory -Force $plugins,$maps | Out-Null
$map = Join-Path $maps 'haven.schem'
if ((Read-Host 'Stop the server first. Type YES if stopped') -cne 'YES') { exit 1 }
if (!(Test-Path $map)) {
    $bundled = Join-Path $PSScriptRoot 'community-maps/haven.schem'
    if (Test-Path $bundled) { Copy-Item -LiteralPath $bundled -Destination $map }
    else {
        $page = 'https://www.schemcraft.com/schematics/mossheart-village-survival-hub'
        $temp = Join-Path $PSScriptRoot 'haven-download.zip'
        try {
            Invoke-WebRequest -UseBasicParsing -Headers $headers -Uri "$page/download" -OutFile $temp
            Add-Type -AssemblyName System.IO.Compression.FileSystem
            $archive = [IO.Compression.ZipFile]::OpenRead($temp)
            try {
                $entries = @($archive.Entries | Where-Object { $_.Name -match '\.schem$' -and $_.Length -gt 0 -and $_.Length -lt 16000000 })
                if ($entries.Count -ne 1) { throw 'Expected exactly one schematic file.' }
                [IO.Compression.ZipFileExtensions]::ExtractToFile($entries[0], "$map.part", $true)
                Move-Item "$map.part" $map
            } finally { $archive.Dispose() }
        } catch {
            Remove-Item "$map.part" -ErrorAction SilentlyContinue
            Write-Host 'Automatic map download unavailable. Opening official free download page.'
            Start-Process $page
            $local = (Read-Host 'Download ZIP or .schem, then enter full file path').Trim().Trim('"')
            if (!(Test-Path -LiteralPath $local -PathType Leaf)) { throw 'Map file not found. Try setup-town.bat again.' }
            if ($local -match '\.schem$') { Copy-Item -LiteralPath $local -Destination $map }
            elseif ($local -match '\.zip$') {
                Add-Type -AssemblyName System.IO.Compression.FileSystem
                $archive = [IO.Compression.ZipFile]::OpenRead($local)
                try {
                    $entries = @($archive.Entries | Where-Object { $_.Name -match '\.schem$' -and $_.Length -gt 0 -and $_.Length -lt 16000000 })
                    if ($entries.Count -ne 1) { throw 'Expected exactly one schematic file.' }
                    [IO.Compression.ZipFileExtensions]::ExtractToFile($entries[0], $map, $false)
                } finally { $archive.Dispose() }
            } else { throw 'Expected .zip or .schem' }
        } finally { Remove-Item $temp -ErrorAction SilentlyContinue }
    }
}
$existing = @(Get-ChildItem $plugins -Filter '*worldedit*.jar' -File)
if ($existing.Count -gt 1) { throw 'Multiple WorldEdit jars detected. Keep only a compatible Bukkit version.' }
if ($existing.Count -eq 0) {
    $target = Join-Path $plugins 'worldedit-bukkit-7.2.15.jar'
    $bundled = Join-Path $PSScriptRoot 'community-maps/worldedit-bukkit-7.2.15.jar'
    if (Test-Path $bundled) { Copy-Item -LiteralPath $bundled -Destination $target }
    else {
        $v = Invoke-RestMethod -Headers $headers -Uri 'https://api.modrinth.com/v2/version/XL2dgNKo'
        if ($v.game_versions -notcontains '1.20.1') { throw 'Wrong WorldEdit version.' }
        $f = $v.files | Where-Object { $_.filename -match 'bukkit' -and $_.hashes.sha512 } | Select-Object -First 1
        if (!$f) { throw 'WorldEdit Bukkit file missing. Download from https://modrinth.com/plugin/worldedit/version/XL2dgNKo' }
        try {
            Invoke-WebRequest -UseBasicParsing -Headers $headers -Uri $f.url -OutFile "$target.part"
            if ((Get-FileHash "$target.part" -Algorithm SHA512).Hash.ToLower() -ne $f.hashes.sha512.ToLower()) { throw 'SHA512 mismatch' }
            Move-Item "$target.part" $target
        } finally { Remove-Item "$target.part" -ErrorAction SilentlyContinue }
    }
}
Write-Host 'Town files ready. Start server normally. First import is into a separate world only.'
Write-Host 'Map: Mossheart Village Survival Hub by BuildSchem, CC BY-NC 4.0'
