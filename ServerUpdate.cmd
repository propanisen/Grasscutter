<# : This file is a batch file and a PowerShell script at once. cmd runs the lines up to
@echo off
rem "exit /b"; PowerShell then runs the whole file, where this part is a comment.
rem Update this server folder to the newest release. Usage: ServerUpdate.cmd [-Check] [-Yes]
set "GC_UPDATE_SELF=%~f0"
powershell -NoProfile -ExecutionPolicy Bypass -Command "& ([ScriptBlock]::Create([IO.File]::ReadAllText($env:GC_UPDATE_SELF))) %*" & pause & exit /b
#>
# Update this server folder to the newest release of propanisen/Grasscutter.
# PowerShell part of ServerUpdate.cmd. Same behaviour as ServerUpdate.sh:
#   - downloads the newest release zip and checks it against SHA256SUMS
#   - backs up the old jar, start scripts and data/ to backups\<date>\
#   - replaces the jar, start scripts, update scripts and README
#   - updates data\: files you have not changed are replaced; files you changed are kept
#     and the release version is saved next to them as <name>.new
#   - updates the resource pack with "git pull" if resources\ is a git clone
# It never touches config.json, the MongoDB database, plugins\ or keys.
#
# Usage: ServerUpdate.cmd [-Check] [-Yes]

param([switch]$Check, [switch]$Yes)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$Repo = 'propanisen/Grasscutter'
$Api = "https://api.github.com/repos/$Repo/releases/latest"
Set-Location -LiteralPath (Split-Path -Parent $env:GC_UPDATE_SELF)

function Get-Sha256([string]$Path) { (Get-FileHash -Algorithm SHA256 -LiteralPath $Path).Hash.ToLowerInvariant() }

function Confirm-Step([string]$Question) {
    if ($Yes) { return }
    $answer = Read-Host "$Question [y/N]"
    if ($answer -notmatch '^[yYjJ]$') { Write-Host 'Cancelled.'; exit 1 }
}

function Update-Resources {
    if (-not (Test-Path -LiteralPath 'resources')) {
        Write-Host 'No resources\ folder. Get the resource pack with:'
        Write-Host '  git clone --depth 1 https://github.com/propanisen/Grasscutter-Resource.git resources'
        return
    }
    if (-not (Test-Path -LiteralPath 'resources\.git')) {
        Write-Host 'resources\ is not a git clone: update the resource pack by hand.'
        return
    }
    if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
        Write-Host 'git is not installed: run "git -C resources pull" after installing git.'
        return
    }
    Write-Host 'Updating the resource pack...'
    & git -C resources pull --ff-only
    if ($LASTEXITCODE -eq 0) {
        Write-Host 'Resource pack is up to date.'
    } else {
        Write-Host 'WARNING: the resource pack could not be updated automatically'
        Write-Host '(local changes in resources\?). Run "git -C resources status" to see them.'
    }
}

function Update-Data([string]$NewData, [string]$Backup) {
    $manifestPath = '.update\data.sha256'
    $shipped = @{}
    if (Test-Path -LiteralPath $manifestPath) {
        foreach ($line in Get-Content -LiteralPath $manifestPath) {
            if ($line.Length -gt 66) { $shipped[$line.Substring(66)] = $line.Substring(0, 64) }
        }
    }
    $manifest = New-Object System.Collections.Generic.List[string]
    $root = (Resolve-Path -LiteralPath $NewData).Path
    foreach ($file in Get-ChildItem -LiteralPath $root -Recurse -File) {
        $rel = $file.FullName.Substring($root.Length + 1).Replace('\', '/')
        $local = Join-Path 'data' $rel
        $newHash = Get-Sha256 $file.FullName
        $manifest.Add("$newHash  $rel")
        if (-not (Test-Path -LiteralPath $local)) {
            New-Item -ItemType Directory -Force -Path (Split-Path -Parent $local) | Out-Null
            Copy-Item -LiteralPath $file.FullName -Destination $local
            Write-Host "  data/${rel}: added"
            continue
        }
        $oldHash = Get-Sha256 $local
        if ($oldHash -eq $newHash) { continue }
        if ($shipped.ContainsKey($rel) -and $shipped[$rel] -ne $oldHash) {
            # Changed by the server owner since the last update: keep it.
            Copy-Item -LiteralPath $file.FullName -Destination "$local.new" -Force
            Write-Host "  data/${rel}: KEPT (changed by you); release version saved as data/$rel.new"
        } else {
            $saved = Join-Path (Join-Path $Backup 'data') $rel
            New-Item -ItemType Directory -Force -Path (Split-Path -Parent $saved) | Out-Null
            Copy-Item -LiteralPath $local -Destination $saved
            Copy-Item -LiteralPath $file.FullName -Destination $local -Force
            Write-Host "  data/${rel}: updated (old file in $Backup\data\)"
        }
    }
    Set-Content -LiteralPath $manifestPath -Value $manifest -Encoding ASCII
}

$release = Invoke-RestMethod -Uri $Api -Headers @{ 'User-Agent' = 'grasscutter-update' }
$tag = $release.tag_name
if (-not $tag) { throw 'No release found.' }
$current = ''
if (Test-Path -LiteralPath '.update\release-tag') { $current = (Get-Content -LiteralPath '.update\release-tag' -TotalCount 1).Trim() }
Write-Host "Installed release: $(if ($current) { $current } else { 'unknown' })"
Write-Host "Newest release:    $tag"

if ($current -eq $tag) {
    Write-Host 'The server is up to date.'
    if (-not $Check) { Update-Resources }
    exit 0
}
if ($Check) { Write-Host 'An update is available. Run ServerUpdate.cmd to install it.'; exit 0 }

$running = Get-CimInstance Win32_Process -Filter "Name like 'java%'" -ErrorAction SilentlyContinue |
    Where-Object { $_.CommandLine -match '-jar.*grasscutter-[^ ]*\.jar' }
if ($running) {
    Write-Host 'WARNING: a Grasscutter server seems to be running. Stop it before updating.'
    Confirm-Step 'Continue anyway?'
}

$zip = $release.assets | Where-Object { $_.name -like '*.zip' } | Select-Object -First 1
$sums = $release.assets | Where-Object { $_.name -eq 'SHA256SUMS' } | Select-Object -First 1
if (-not $zip) { throw 'The release has no zip.' }

$tmp = Join-Path ([IO.Path]::GetTempPath()) ("gc-update-" + [Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $tmp | Out-Null
try {
    $zipPath = Join-Path $tmp $zip.name
    Write-Host "Downloading $($zip.name)..."
    Invoke-WebRequest -Uri $zip.browser_download_url -OutFile $zipPath -UseBasicParsing
    if ($sums) {
        $sumsPath = Join-Path $tmp 'SHA256SUMS'
        Invoke-WebRequest -Uri $sums.browser_download_url -OutFile $sumsPath -UseBasicParsing
        $expected = (Get-Content -LiteralPath $sumsPath | Where-Object { $_ -match (' ' + [regex]::Escape($zip.name) + '$') } |
            Select-Object -First 1) -replace '\s.*$', ''
        if ($expected -ne (Get-Sha256 $zipPath)) { throw "Checksum of $($zip.name) does not match: download again later." }
        Write-Host 'Checksum OK.'
    }
    $unpacked = Join-Path $tmp 'x'
    Expand-Archive -LiteralPath $zipPath -DestinationPath $unpacked
    $new = Get-ChildItem -LiteralPath $unpacked -Directory | Select-Object -First 1
    if (-not $new -or -not (Get-ChildItem -LiteralPath $new.FullName -Filter 'grasscutter-*.jar')) {
        throw 'The release zip has no server jar.'
    }

    # Release notes callouts (resource pack, database changes and the like).
    $notes = Join-Path $new.FullName 'RELEASE-NOTES.md'
    if (Test-Path -LiteralPath $notes) {
        $show = $false
        foreach ($line in Get-Content -LiteralPath $notes) {
            if ($line -match '^> \[!(IMPORTANT|WARNING|CAUTION)\]') { $show = $true }
            elseif ($line -notmatch '^>') { $show = $false }
            if ($show) { Write-Host ($line -replace '^> ?', '') }
        }
    }
    Confirm-Step "Update to ${tag}? config.json and the database stay as they are."

    $backup = "backups\$(Get-Date -Format 'yyyy-MM-dd_HHmmss')-before-$tag"
    New-Item -ItemType Directory -Force -Path $backup, '.update' | Out-Null
    Write-Host "Backup: $backup\"
    foreach ($name in @('start.sh', 'ServerStart.sh', 'ServerStart.cmd', 'ServerUpdate.sh', 'ServerUpdate.cmd', 'README.md')) {
        if (Test-Path -LiteralPath $name) { Copy-Item -LiteralPath $name -Destination $backup }
    }
    foreach ($jar in Get-ChildItem -Filter 'grasscutter-*.jar' -File) {
        Copy-Item -LiteralPath $jar.FullName -Destination $backup
        # A jar that is not in the new release (other version name) moves to the backup only.
        if (-not (Test-Path -LiteralPath (Join-Path $new.FullName $jar.Name))) { Remove-Item -LiteralPath $jar.FullName }
    }
    foreach ($file in Get-ChildItem -LiteralPath $new.FullName -File) {
        Copy-Item -LiteralPath $file.FullName -Destination . -Force
    }
    Write-Host 'Jar and scripts updated.'

    $newData = Join-Path $new.FullName 'data'
    if (Test-Path -LiteralPath $newData) {
        Write-Host 'Updating data\...'
        Update-Data $newData $backup
    }

    Set-Content -LiteralPath '.update\release-tag' -Value $tag -Encoding ASCII
    Update-Resources
    Write-Host "Done: $tag is installed. Start the server again with ServerStart.cmd."
    Write-Host "To go back, copy the files from $backup\ back into this folder."
} finally {
    Remove-Item -LiteralPath $tmp -Recurse -Force -ErrorAction SilentlyContinue
}
