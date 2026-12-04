#requires -Version 7.0
<#
.SYNOPSIS
    Prüft ein vorhandenes GitHub-Release eines Windows-Bereichs und legt seine Auslieferungsdatei lokal ab.
.DESCRIPTION
    Dieser Aufruf startet keinen Workflow und veröffentlicht nichts. Die Produktdaten stehen als
    MSBuild-Eigenschaften in Directory.Build.props der Produktwurzel: <Version> (Versionsstelle, X.Y),
    <Product> (Programmname der Releases-Ablage) und <ReleaseAsset> (Namen der Auslieferungsdateien,
    mehrere durch ; getrennt, etwa Setup und Prüfsummenliste; $(Version) wird ersetzt).
    Stand, Tag, Download und Ablage prüft der Baustein release-ablage.
    Ziel: <Dokumente>/Releases/Windows/<Product>/<ReleaseAsset>.
#>
[CmdletBinding(SupportsShouldProcess)]
param([Parameter(Mandatory)][string]$Area, [string]$DestinationRoot)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$repository = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../../..'))
Import-Module (Join-Path $PSScriptRoot '../release-ablage/ReleaseAblage.psm1') -Force
if ($Area -notmatch '^[a-z0-9]+(?:-[a-z0-9]+)*$') { throw 'Ungültiger Bereichsname.' }
$areaRoot = Join-Path $repository "project/$Area"
$propsPath = @((Join-Path $areaRoot 'project/Directory.Build.props'), (Join-Path $areaRoot 'Directory.Build.props')) | Where-Object { Test-Path -LiteralPath $_ } | Select-Object -First 1
if (-not $propsPath) { throw "Für $Area fehlt Directory.Build.props." }
[xml]$props = Get-Content -LiteralPath $propsPath -Raw
function Get-Property([string]$Name) {
    $nodes = @($props.SelectNodes("/Project/PropertyGroup/$Name"))
    if ($nodes.Count -ne 1 -or -not $nodes[0].InnerText.Trim()) { throw "Directory.Build.props braucht genau eine Eigenschaft <$Name>." }
    return $nodes[0].InnerText.Trim()
}
$version = Get-Property 'Version'
if ($version -notmatch '^\d+\.\d+$') { throw 'Die Produktversion muss das Format X.Y haben.' }
$product = Get-Property 'Product'
$names = @((Get-Property 'ReleaseAsset').Replace('$(Version)', $version).Split(';') | ForEach-Object { $_.Trim() })
if (@($names | Where-Object { $_ -notmatch '^[A-Za-z0-9._-]+$' }).Count -or @($names | Select-Object -Unique).Count -ne $names.Count) { throw 'Ungültiger Name der Auslieferungsdatei.' }
$targets = @($names | ForEach-Object { Join-Path $DestinationRoot $_ })
$tag = "$Area/v$version"
$DestinationRoot = Get-ReleaseDestination -Kind 'Windows' -Product $product -Override $DestinationRoot
if (-not $PSCmdlet.ShouldProcess("$tag → $DestinationRoot", 'Geprüfte GitHub-Auslieferung ablegen')) { return }
$state = Get-ReleaseTagCommit -Root $repository -Area $Area -Tag $tag
if (Test-ReleaseStored -Remote $state.Remote -Tag $tag -Names $names -Destinations $targets) { Write-Host "$tag liegt bereits geprüft in der Ablage."; return }
$stagingRoot = Join-Path $repository "build/$Area/release-download"
$staging = Join-Path $stagingRoot ([guid]::NewGuid().ToString('N'))
try {
    $assets = @(Save-ReleaseAsset -Remote $state.Remote -Tag $tag -Names $names -Directory $staging)
    Copy-VerifiedRelease -Files @(for ($i = 0; $i -lt $assets.Count; $i++) { [pscustomobject]@{ Path = $assets[$i].Path; Hash = $assets[$i].Hash; Destination = $targets[$i] } })
    Write-Host "Die Auslieferung ($($names -join ', ')) wurde anhand der GitHub-Prüfsumme geprüft und abgelegt."
} finally {
    if (Test-Path -LiteralPath $staging) { Move-WorkingItemToRecycleBin -LiteralPath $staging -Root $stagingRoot }
}
