#requires -Version 7.0
# Prüft Get-WindowsRelease mit dem Baustein release-ablage an einem synthetischen Repository; GitHub ist durch eine Attrappe ersetzt.
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$repository = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../../..'))
Import-Module (Join-Path $PSScriptRoot '../release-ablage/ReleaseAblage.psm1') -Force
$root = Join-Path $repository 'build/tools/windows-release-tests'
$run = Join-Path $root ([guid]::NewGuid().ToString('N'))
$repo = Join-Path $run 'repo'
$git = @('-C', $repo, '-c', 'user.name=Test', '-c', 'user.email=test@example.invalid', '-c', 'core.autocrlf=false')
function Invoke-Git([string[]]$Arguments) { $output = & git @git @Arguments; if ($LASTEXITCODE -ne 0) { throw "git $Arguments fehlgeschlagen." }; $output }
function Assert-Refused([scriptblock]$Action, [string]$Pattern) {
    try { & $Action } catch { if ($_.Exception.Message -match $Pattern) { return }; throw "Falsche Ablehnung: $($_.Exception.Message)" }
    throw "Nicht abgelehnt: $Pattern"
}
$global:ReleaseBytes = 'synthetisches Setup'
$global:ReleaseDigest = $null
$global:ReleaseCommit = $null
$global:ReleaseHead = $null
$global:ReleaseDownloads = 0
function global:gh {
    $global:LASTEXITCODE = 0
    $a = $args
    if ($a[0] -eq 'api' -and $a[1] -eq 'repos/example/test') { return '{"full_name":"example/test","default_branch":"main"}' }
    if ($a[0] -eq 'api' -and $a[1] -eq 'repos/example/test/commits/main') { return $global:ReleaseHead }
    if ($a[0] -eq 'api' -and $a[1] -like 'repos/example/test/git/ref/tags/*') { return (@{ object = @{ type = 'commit'; sha = $global:ReleaseCommit } } | ConvertTo-Json) }
    if ($a[0] -eq 'api' -and $a[1] -eq 'repos/example/test/releases/tags/probe%2Fv1.2') {
        return (@{ tag_name = 'probe/v1.2'; draft = $false; prerelease = $false; assets = @(@{ name = 'Probe-1.2-x64.msi'; digest = $global:ReleaseDigest }, @{ name = 'SHA256SUMS-1.2.txt'; digest = $global:ReleaseDigest }) } | ConvertTo-Json -Depth 4)
    }
    if ($a[0] -eq 'release' -and $a[1] -eq 'download') { $global:ReleaseDownloads++; [IO.File]::WriteAllText((Join-Path $a[[Array]::IndexOf($a, '--dir') + 1] $a[[Array]::IndexOf($a, '--pattern') + 1]), $global:ReleaseBytes); return }
    $global:LASTEXITCODE = 1
    "Unerwarteter Aufruf: $a"
}
function Set-Digest([string]$Text) { $global:ReleaseDigest = 'sha256:' + [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData([Text.Encoding]::UTF8.GetBytes($Text))).ToLowerInvariant() }
try {
    New-Item -ItemType Directory -Path (Join-Path $repo 'project/tools/release-ablage'), (Join-Path $repo 'project/tools/windows-release'), (Join-Path $repo 'project/probe/docs') -Force | Out-Null
    Copy-Item (Join-Path $PSScriptRoot 'Get-WindowsRelease.ps1') (Join-Path $repo 'project/tools/windows-release')
    Copy-Item (Join-Path $PSScriptRoot '../release-ablage/ReleaseAblage.psm1') (Join-Path $repo 'project/tools/release-ablage')
    Copy-Item (Join-Path $PSScriptRoot '../release_state.py') (Join-Path $repo 'project/tools')
    Set-Content (Join-Path $repo 'project/probe/Directory.Build.props') '<Project><PropertyGroup><Version>1.2</Version><Product>Probe</Product><ReleaseAsset>Probe-$(Version)-x64.msi;SHA256SUMS-$(Version).txt</ReleaseAsset></PropertyGroup></Project>'
    Set-Content (Join-Path $repo 'project/probe/UEBERBLICK.md') "# Probe`n`n## Beschreibung`n`nText"
    Set-Content (Join-Path $repo 'project/probe/docs/RELEASE_NOTES.md') 'Probe 1.2'
    Set-Content (Join-Path $repo '.gitignore') '__pycache__/'
    & git init -q $repo
    Invoke-Git @('add', '-A') | Out-Null
    Invoke-Git @('commit', '-qm', 'Release') | Out-Null
    Invoke-Git @('tag', 'probe/v1.2') | Out-Null
    Invoke-Git @('remote', 'add', 'origin', 'https://github.com/example/test.git') | Out-Null
    $global:ReleaseCommit = (Invoke-Git @('rev-parse', 'HEAD')).Trim()
    $global:ReleaseHead = $global:ReleaseCommit
    $tool = Join-Path $repo 'project/tools/windows-release/Get-WindowsRelease.ps1'
    $target = Join-Path $run 'Releases/Windows/Probe'
    $file = Join-Path $target 'Probe-1.2-x64.msi'

    # Ohne -DestinationRoot gilt die Standardablage; -WhatIf endet vor jedem Zugriff auf GitHub oder die Ablage.
    & $tool -Area probe -WhatIf

    Set-Digest 'anderes Setup'
    Assert-Refused { & $tool -Area probe -DestinationRoot $target } 'Downloadprüfung'
    if (Test-Path -LiteralPath $file) { throw 'Bei falscher Prüfsumme wurde abgelegt.' }

    Set-Digest $global:ReleaseBytes
    & $tool -Area probe -DestinationRoot $target
    if ([IO.File]::ReadAllText($file) -cne $global:ReleaseBytes) { throw 'Ablage ist nicht bytegleich.' }
    if (-not (Test-Path -LiteralPath (Join-Path $target 'SHA256SUMS-1.2.txt'))) { throw 'Zweite Auslieferungsdatei fehlt.' }
    $downloads = $global:ReleaseDownloads
    & $tool -Area probe -DestinationRoot $target
    if ($global:ReleaseDownloads -ne $downloads) { throw 'Ein bereits abgelegter Release wurde erneut geladen.' }

    [IO.File]::WriteAllText($file, 'vorhandene abweichende Datei')
    Assert-Refused { & $tool -Area probe -DestinationRoot $target } 'nicht überschrieben'
    if ([IO.File]::ReadAllText($file) -cne 'vorhandene abweichende Datei') { throw 'Abweichende Datei wurde überschrieben.' }

    $global:ReleaseCommit = '0' * 40
    Assert-Refused { & $tool -Area probe -DestinationRoot (Join-Path $run 'andere') } 'Bereichstag weichen ab'
    $global:ReleaseCommit = $global:ReleaseHead

    Set-Content (Join-Path $repo 'project/probe/Programm.cs') 'class Programm {}'
    Invoke-Git @('add', '-A') | Out-Null
    Invoke-Git @('commit', '-qm', 'Produkt ändern') | Out-Null
    $global:ReleaseHead = (Invoke-Git @('rev-parse', 'HEAD')).Trim()
    Assert-Refused { & $tool -Area probe -DestinationRoot (Join-Path $run 'andere') } 'seit dem Release geändert'
    Write-Host 'BESTANDEN: Prüfsumme, bytegleiche Ablage mehrerer Dateien, Wiederholung ohne Download, Überschreibschutz, GitHub-Tag und Release-Stand.'
    # Negativfälle hinterlassen einen Exit-Code ungleich 0; GitHub beendet pwsh-Schritte mit $LASTEXITCODE.
    $global:LASTEXITCODE = 0
} finally {
    Remove-Item Function:\gh -ErrorAction SilentlyContinue
    Move-WorkingItemToRecycleBin -LiteralPath $run -Root $root
}
