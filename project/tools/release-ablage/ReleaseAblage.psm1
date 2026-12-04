#requires -Version 7.0
<#
    Gemeinsame Release-Ablage (Baustein release-ablage) für alle Auslieferungsarten mit Datei-Assets.

    Ein Aufruf je Auslieferungsart (etwa android-release/Get-SignedRelease.ps1 oder
    windows-release/Get-WindowsRelease.ps1) liest nur seine Produktdaten und prüft seine eigenen
    Paketmerkmale. Gemeinsam sind: sauberer Stand gleich GitHub-Standardbranch, Bereichstag über
    release_state.py (Baustein release-stand) und auf GitHub derselbe Commit, veröffentlichter Release
    mit genau den erwarteten Assets samt SHA-256-Digest, geprüfter Download und bytegleiche Ablage
    unter <Dokumente>/Releases/<Auslieferungsart>/<Produkt> ohne Überschreiben abweichender Dateien.
    Arbeitsdateien gehen lokal in den Papierkorb, auf GitHub-Runnern werden sie gelöscht.
#>
Set-StrictMode -Version Latest

function Move-WorkingItemToRecycleBin {
    param([Parameter(Mandatory)][string]$LiteralPath, [Parameter(Mandatory)][string]$Root)
    $absolute = [IO.Path]::GetFullPath($LiteralPath)
    $boundary = [IO.Path]::GetFullPath($Root)
    if ((Test-Path -LiteralPath $boundary) -and (Get-Item -LiteralPath $boundary -Force).LinkType) { throw 'Ein verknüpfter Arbeitsbereich wird nicht bereinigt.' }
    if (-not $absolute.StartsWith([IO.Path]::TrimEndingDirectorySeparator($boundary) + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) { throw 'Arbeitsdatei liegt außerhalb des freigegebenen Bereichs.' }
    $current = $absolute
    while ($current -and -not $current.Equals($boundary, [StringComparison]::OrdinalIgnoreCase)) {
        if ((Test-Path -LiteralPath $current) -and (Get-Item -LiteralPath $current -Force).LinkType) { throw 'Verknüpfte Arbeitsdatei wird nicht verändert.' }
        $current = Split-Path -Parent $current
    }
    if (-not (Test-Path -LiteralPath $absolute)) { return }
    if ($env:GITHUB_ACTIONS -eq 'true' -and $env:RUNNER_ENVIRONMENT -eq 'github-hosted') {
        Remove-Item -LiteralPath $absolute -Recurse -Force
        return
    }
    if (-not $IsWindows) { throw 'Für lokale Arbeitsdateien ist der Windows-Papierkorb erforderlich.' }
    Add-Type -AssemblyName Microsoft.VisualBasic
    if ((Get-Item -LiteralPath $absolute -Force).PSIsContainer) { [Microsoft.VisualBasic.FileIO.FileSystem]::DeleteDirectory($absolute, 'OnlyErrorDialogs', 'SendToRecycleBin') }
    else { [Microsoft.VisualBasic.FileIO.FileSystem]::DeleteFile($absolute, 'OnlyErrorDialogs', 'SendToRecycleBin') }
    if (Test-Path -LiteralPath $absolute) { throw 'Die Arbeitsdatei wurde nicht in den Papierkorb verschoben.' }
}

function Invoke-GhText([string[]]$Arguments) {
    $response = & gh @Arguments 2>&1 | Out-String
    if ($LASTEXITCODE -ne 0) { throw "GitHub CLI ist fehlgeschlagen: $response" }
    return $response.Trim()
}

function Get-ReleaseDestination {
    <# <Dokumente>/Releases/<Auslieferungsart>/<Produkt> oder das ausdrücklich angegebene Ziel. #>
    param([Parameter(Mandatory)][string]$Kind, [Parameter(Mandatory)][string]$Product, [string]$Override)
    $destination = if ($Override) { $Override } else { Join-Path ([Environment]::GetFolderPath('MyDocuments')) "Releases/$Kind/$Product" }
    $destination = [IO.Path]::GetFullPath($destination)
    if ($destination -eq [IO.Path]::GetPathRoot($destination)) { throw 'Das Auslieferungsziel darf kein Laufwerksstamm sein.' }
    return $destination
}

function Get-ReleaseTagCommit {
    <# Prüft Arbeitsstand, Bereichstag und GitHub-Stand; gibt GitHub-Repository und Tag-Commit zurück. #>
    param([Parameter(Mandatory)][string]$Root, [Parameter(Mandatory)][string]$Area, [Parameter(Mandatory)][string]$Tag)
    if (-not (Get-Command gh -ErrorAction SilentlyContinue)) { throw 'GitHub CLI fehlt.' }
    $origin = (& git -C $Root remote get-url origin | Out-String).Trim()
    if ($LASTEXITCODE -ne 0 -or $origin -notmatch 'github\.com[:/](?<owner>[^/]+)/(?<repo>[^/]+?)(?:\.git)?$') { throw 'Origin ist kein eindeutiges GitHub-Repository.' }
    $metadata = Invoke-GhText @('api', "repos/$($Matches.owner)/$($Matches.repo)") | ConvertFrom-Json
    $remote = $metadata.full_name
    $dirty = & git -C $Root status --porcelain
    if ($LASTEXITCODE -ne 0 -or $dirty) { throw 'Ein sauberer lokaler Arbeitsstand ist erforderlich.' }
    $head = (& git -C $Root rev-parse HEAD | Out-String).Trim()
    if ($LASTEXITCODE -ne 0) { throw 'Lokaler Commit fehlt.' }
    $remoteHead = Invoke-GhText @('api', "repos/$remote/commits/$($metadata.default_branch)", '--jq', '.sha')
    if ($head -ne $remoteHead) { throw 'Lokaler Stand und GitHub-Standardbranch weichen ab.' }
    # Tag als Vorfahre, Produkt seit dem Tag unverändert: Baustein release-stand.
    $encoding = [Console]::OutputEncoding
    $env:PYTHONIOENCODING = 'utf-8'
    try {
        [Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)
        $state = & python -B (Join-Path $PSScriptRoot '../release_state.py') --root $Root --area $Area --tag $Tag 2>&1 | Out-String
    } finally { [Console]::OutputEncoding = $encoding; Remove-Item Env:\PYTHONIOENCODING -ErrorAction SilentlyContinue }
    if ($LASTEXITCODE -ne 0) { throw "Release-Stand: $($state.Trim())" }
    $commit = $state.Trim()
    $object = (Invoke-GhText @('api', "repos/$remote/git/ref/tags/$Tag") | ConvertFrom-Json).object
    $depth = 0
    while ($object.type -eq 'tag') {
        if (++$depth -gt 16) { throw 'Der Bereichstag ist nicht eindeutig.' }
        $object = (Invoke-GhText @('api', "repos/$remote/git/tags/$($object.sha)") | ConvertFrom-Json).object
    }
    if ($object.type -ne 'commit' -or $object.sha -ne $commit) { throw 'GitHub- und lokaler Bereichstag weichen ab.' }
    return [pscustomobject]@{ Remote = $remote; Commit = $commit }
}

function Get-ReleaseAssetHash {
    <# Erwartete Assets eines vollständigen veröffentlichten Releases mit ihrem GitHub-Digest, ohne Download. #>
    param([Parameter(Mandatory)][string]$Remote, [Parameter(Mandatory)][string]$Tag, [Parameter(Mandatory)][string[]]$Names)
    $release = Invoke-GhText @('api', "repos/$Remote/releases/tags/$([uri]::EscapeDataString($Tag))") | ConvertFrom-Json
    if ($release.draft -or $release.prerelease -or $release.tag_name -cne $Tag -or @($release.assets).Count -ne $Names.Count) {
        throw "Ein vollständiger veröffentlichter Release mit genau $($Names.Count) Datei(en) ist erforderlich."
    }
    foreach ($configured in $Names) {
        # GitHub speichert Leerzeichen in Asset-Namen als Punkt; abgelegt wird unter dem Namen des Releases.
        $name = $configured.Replace(' ', '.')
        $assets = @($release.assets | Where-Object { $_.name -ceq $name })
        if ($assets.Count -ne 1) { throw "Das Asset $name fehlt oder ist mehrdeutig." }
        $digest = [regex]::Match([string]$assets[0].digest, '^sha256:([a-fA-F0-9]{64})$')
        if (-not $digest.Success) { throw "Die GitHub-Prüfsumme für $name fehlt." }
        [pscustomobject]@{ Name = $name; Hash = $digest.Groups[1].Value.ToUpperInvariant() }
    }
}

function Test-ReleaseStored {
    <# Wahr, wenn alle Ziele schon bytegleich zum GitHub-Digest abgelegt sind; eine abweichende Zieldatei bricht ab. #>
    param([Parameter(Mandatory)][string]$Remote, [Parameter(Mandatory)][string]$Tag,
          [Parameter(Mandatory)][string[]]$Names, [Parameter(Mandatory)][string[]]$Destinations)
    $expected = @(Get-ReleaseAssetHash -Remote $Remote -Tag $Tag -Names $Names)
    $stored = $true
    for ($i = 0; $i -lt $expected.Count; $i++) {
        if (-not (Test-Path -LiteralPath $Destinations[$i])) { $stored = $false; continue }
        if ((Get-FileHash -LiteralPath $Destinations[$i] -Algorithm SHA256).Hash -ne $expected[$i].Hash) { throw 'Eine abweichende Zieldatei wird nicht überschrieben.' }
    }
    return $stored
}

function Save-ReleaseAsset {
    <# Lädt genau die erwarteten Assets eines veröffentlichten Releases und prüft sie gegen ihren GitHub-Digest. #>
    param([Parameter(Mandatory)][string]$Remote, [Parameter(Mandatory)][string]$Tag,
          [Parameter(Mandatory)][string[]]$Names, [Parameter(Mandatory)][string]$Directory)
    $expected = @(Get-ReleaseAssetHash -Remote $Remote -Tag $Tag -Names $Names)
    New-Item -ItemType Directory -Path $Directory -Force | Out-Null
    foreach ($asset in $expected) {
        $name = $asset.Name
        $hash = $asset.Hash
        Invoke-GhText @('release', 'download', $Tag, '--repo', $Remote, '--pattern', $name, '--dir', $Directory) | Write-Verbose
        $path = Join-Path $Directory $name
        if ((Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash -ne $hash) { throw "Downloadprüfung für $name fehlgeschlagen." }
        [pscustomobject]@{ Name = $name; Path = $path; Hash = $hash }
    }
}

function Copy-VerifiedFile {
    <# Legt eine geprüfte Datei bytegleich ab; eine vorhandene abweichende Datei wird nie überschrieben. #>
    param([Parameter(Mandatory)][string]$Source, [Parameter(Mandatory)][string]$Destination, [Parameter(Mandatory)][string]$ExpectedHash)
    if ((Get-FileHash -LiteralPath $Source -Algorithm SHA256).Hash -ne $ExpectedHash) { throw 'Quelldatei hat eine falsche Prüfsumme.' }
    $directory = Split-Path -Parent $Destination
    $item = $directory
    while ($item) {
        if ((Test-Path -LiteralPath $item) -and (Get-Item -LiteralPath $item -Force).LinkType) { throw 'Verknüpfte Auslieferungsordner sind nicht erlaubt.' }
        $parent = Split-Path -Parent $item
        if ($parent -eq $item) { break }
        $item = $parent
    }
    if (Test-Path -LiteralPath $Destination) {
        if ((Get-FileHash -LiteralPath $Destination -Algorithm SHA256).Hash -ne $ExpectedHash) { throw 'Eine abweichende Datei am Ziel wird nicht überschrieben.' }
        return
    }
    New-Item -ItemType Directory -Path $directory -Force | Out-Null
    $pending = Join-Path $directory ('.release-' + [guid]::NewGuid().ToString('N') + '.tmp')
    try {
        Copy-Item -LiteralPath $Source -Destination $pending
        if ((Get-FileHash -LiteralPath $pending -Algorithm SHA256).Hash -ne $ExpectedHash) { throw 'Kopie weicht vom geprüften Release ab.' }
        [IO.File]::Move($pending, $Destination)
    } finally {
        if (Test-Path -LiteralPath $pending) { Move-WorkingItemToRecycleBin -LiteralPath $pending -Root $directory }
    }
}

function Copy-VerifiedRelease {
    <# Prüft zuerst alle Ziele, dann legt es ab: entweder alles oder nichts Abweichendes. #>
    param([Parameter(Mandatory)][object[]]$Files)
    foreach ($file in $Files) {
        if ((Test-Path -LiteralPath $file.Destination) -and (Get-FileHash -LiteralPath $file.Destination -Algorithm SHA256).Hash -ne $file.Hash) {
            throw 'Eine abweichende Zieldatei wird nicht überschrieben.'
        }
    }
    foreach ($file in $Files) { Copy-VerifiedFile $file.Path $file.Destination $file.Hash }
}

Export-ModuleMember -Function Move-WorkingItemToRecycleBin, Get-ReleaseDestination, Get-ReleaseTagCommit, Get-ReleaseAssetHash, Test-ReleaseStored, Save-ReleaseAsset, Copy-VerifiedFile, Copy-VerifiedRelease
