#requires -Version 7.0
<#
.SYNOPSIS
    Prüft ein vorhandenes GitHub-Release eines Android-Bereichs und legt seine APKs lokal ab.
.DESCRIPTION
    Dieser Aufruf startet keinen Workflow und veröffentlicht nichts. Alle APKs aus
    project/<Bereich>/signing/release.json müssen im Release vorhanden und vor dem
    Kopieren vollständig geprüft sein. Stand, Tag, Download und Ablage prüft der
    Baustein release-ablage; hier kommen Signatur und Paketdaten hinzu.
#>
[CmdletBinding(SupportsShouldProcess)]
param([Parameter(Mandatory)][string]$Area, [Alias('OutputDir')][string]$DestinationRoot)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$repository = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../../..'))
Import-Module (Join-Path $PSScriptRoot '../release-ablage/ReleaseAblage.psm1') -Force
if ($Area -notmatch '^[a-z0-9-]+$') { throw 'Ungültiger Bereichsname.' }
$project = Join-Path $repository "project/$Area"
$configPath = Join-Path $project 'signing/release.json'
if (-not (Test-Path -LiteralPath $configPath)) { throw "Für $Area fehlt signing/release.json." }
$config = Get-Content -LiteralPath $configPath -Raw | ConvertFrom-Json
$DestinationRoot = Get-ReleaseDestination -Kind 'Android' -Product $config.produkt -Override $DestinationRoot
$properties = Get-Content -LiteralPath (Join-Path $project 'gradle.properties')
$version = (($properties | Where-Object { $_ -match '^release\.versionName=' }) -replace '^release\.versionName=', '').Trim()
$code = (($properties | Where-Object { $_ -match '^release\.versionCode=' }) -replace '^release\.versionCode=', '').Trim()
if ($version -notmatch '^\d+\.\d$' -or $code -notmatch '^\d+$') { throw 'Versionsangaben sind ungültig.' }
$tag = "$Area/v$version"
if (-not $PSCmdlet.ShouldProcess("$tag → $DestinationRoot", 'Geprüfte GitHub-APKs ablegen')) { return }
if (-not $IsWindows) { throw 'Der lokale Export benötigt Windows und den Papierkorb.' }
$state = Get-ReleaseTagCommit -Root $repository -Area $Area -Tag $tag
$apks = @($config.apks)
$names = @($apks | ForEach-Object { $_.datei.Replace('{version}', $version) })
# GitHub speichert Leerzeichen in Asset-Namen als Punkt; so heißen die Dateien auch in der Ablage.
$targets = @(for ($i = 0; $i -lt $apks.Count; $i++) { Join-Path (Join-Path $DestinationRoot $apks[$i].art) $names[$i].Replace(' ', '.') })
if (Test-ReleaseStored -Remote $state.Remote -Tag $tag -Names $names -Destinations $targets) { Write-Host "$tag liegt bereits geprüft in der Ablage."; return }
# Ohne Umgebungsvariable gilt der Standardort von Android Studio.
$sdk = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, (Join-Path ([Environment]::GetFolderPath('LocalApplicationData')) 'Android/Sdk')) | Where-Object { $_ -and (Test-Path -LiteralPath $_) } | Select-Object -First 1
if (-not $sdk) { throw 'Android-SDK fehlt: ANDROID_HOME setzen oder am Standardort installieren.' }
$tools = Get-ChildItem -LiteralPath (Join-Path $sdk 'build-tools') -Directory | Where-Object { Test-Path -LiteralPath (Join-Path $_.FullName 'apksigner.bat') } | Sort-Object { [version]($_.Name -replace '-.*$','') } -Descending | Select-Object -First 1
if (-not $tools) { throw 'Android Build Tools fehlen.' }
$fingerprint = (Get-Content -LiteralPath (Join-Path $PSScriptRoot 'certificate.sha256') -Raw).Trim()
$stagingRoot = Join-Path $repository "build/$Area/release-download"
$staging = Join-Path $stagingRoot ([guid]::NewGuid().ToString('N'))
try {
    $assets = @(Save-ReleaseAsset -Remote $state.Remote -Tag $tag -Names $names -Directory $staging)
    $files = for ($i = 0; $i -lt $apks.Count; $i++) {
        $asset = $assets[$i]
        $cert = & (Join-Path $tools.FullName 'apksigner.bat') verify --print-certs $asset.Path
        if ($LASTEXITCODE -ne 0) { throw "Signaturprüfung für $($asset.Name) fehlgeschlagen." }
        $certificates = @([regex]::Matches(($cert -join "`n"), '(?i)certificate SHA-256 digest:\s*([a-f0-9]+)') | ForEach-Object { $_.Groups[1].Value })
        if (-not $certificates.Count -or @($certificates | Where-Object { $_ -ine $fingerprint }).Count) { throw "Unerwartete Signieridentität in $($asset.Name)." }
        $badging = & (Join-Path $tools.FullName 'aapt2.exe') dump badging $asset.Path
        if ($LASTEXITCODE -ne 0 -or ($badging -join "`n") -notmatch ("package: name='" + [regex]::Escape($config.paket) + "'.*versionCode='" + [regex]::Escape($code) + "'.*versionName='" + [regex]::Escape($version) + "'") -or ($badging -join "`n") -match 'application-debuggable') { throw "Paketdaten in $($asset.Name) weichen ab." }
        [pscustomobject]@{ Path = $asset.Path; Hash = $asset.Hash; Destination = $targets[$i] }
    }
    Copy-VerifiedRelease -Files @($files)
    Write-Host 'Die APKs wurden anhand von GitHub-Prüfsumme, Solvex-Signatur und Paketdaten geprüft und abgelegt.'
} finally {
    if (Test-Path -LiteralPath $staging) { Move-WorkingItemToRecycleBin -LiteralPath $staging -Root $stagingRoot }
}
