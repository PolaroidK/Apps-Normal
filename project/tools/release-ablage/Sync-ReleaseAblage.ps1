#requires -Version 7.0
<#
.SYNOPSIS
    Legt die aktuellen GitHub-Releases aller Bereiche in der persönlichen Releaseablage ab.
.DESCRIPTION
    Holt den GitHub-Stand, legt ihn als frischen Arbeitsbaum unter build/release-ablage/ an und
    ruft dort für jeden Bereich das passende Abrufwerkzeug auf: Android-Bereiche mit
    signing/release.json über android-release/Get-SignedRelease.ps1, Windows-Bereiche mit
    Directory.Build.props über windows-release/Get-WindowsRelease.ps1. Der eigene Arbeitsstand
    bleibt unberührt und darf unsauber sein. Bereits abgelegte Releases werden übersprungen;
    ein Bereich ohne veröffentlichtes Release seiner aktuellen Version wird gemeldet, die anderen
    laufen weiter. Das Protokoll des letzten Laufs liegt in build/release-ablage/letzter-lauf.log.

    -Register trägt den Aufruf als Windows-Aufgabe „Release-Ablage <Repository>“ bei jeder
    Anmeldung ein, -Unregister entfernt sie wieder.
#>
[CmdletBinding(DefaultParameterSetName = 'Run')]
param(
    [Parameter(ParameterSetName = 'Register')][switch]$Register,
    [Parameter(ParameterSetName = 'Unregister')][switch]$Unregister
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
if (-not $IsWindows) { throw 'Die Releaseablage benötigt Windows.' }
$repository = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../../..'))
$taskName = 'Release-Ablage ' + (Split-Path -Leaf $repository)

if ($Register) {
    $pwsh = (Get-Process -Id $PID).Path
    $action = New-ScheduledTaskAction -Execute $pwsh -WorkingDirectory $repository `
        -Argument ('-NoProfile -NonInteractive -WindowStyle Hidden -File "{0}"' -f $PSCommandPath)
    $trigger = New-ScheduledTaskTrigger -AtLogOn -User ([Security.Principal.WindowsIdentity]::GetCurrent().Name)
    $trigger.Delay = 'PT2M'  # Netzwerk und Anmeldung der GitHub CLI abwarten.
    $settings = New-ScheduledTaskSettingsSet -StartWhenAvailable -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries `
        -ExecutionTimeLimit (New-TimeSpan -Hours 1) -MultipleInstances IgnoreNew
    Register-ScheduledTask -TaskName $taskName -Action $action -Trigger $trigger -Settings $settings `
        -Description 'Legt neue GitHub-Releases geprüft in Dokumente\Releases ab.' -Force | Out-Null
    Write-Host "Aufgabe „$taskName“ läuft ab jetzt bei jeder Anmeldung."
    return
}
if ($Unregister) {
    if (Get-ScheduledTask -TaskName $taskName -ErrorAction SilentlyContinue) {
        Unregister-ScheduledTask -TaskName $taskName -Confirm:$false
    }
    Write-Host "Aufgabe „$taskName“ ist nicht mehr eingetragen."
    return
}

$work = Join-Path $repository 'build/release-ablage'
$tree = Join-Path $work 'stand'
New-Item -ItemType Directory -Path $work -Force | Out-Null
$log = Join-Path $work 'letzter-lauf.log'
Start-Transcript -LiteralPath $log -Force | Out-Null

function Invoke-Git([string[]]$Arguments) {
    $output = & git -C $repository @Arguments 2>&1 | Out-String
    if ($LASTEXITCODE -ne 0) { throw "git $($Arguments -join ' '): $($output.Trim())" }
    return $output.Trim()
}
function Remove-Tree {
    if (Test-Path -LiteralPath $tree) { & git -C $repository worktree remove --force $tree 2>&1 | Out-Null }
    & git -C $repository worktree prune 2>&1 | Out-Null
    if (Test-Path -LiteralPath $tree) { throw "Der Arbeitsbaum $tree ließ sich nicht entfernen." }
}

$failed = @()
try {
    $head = Invoke-Git @('ls-remote', '--symref', 'origin', 'HEAD')
    if ($head -notmatch 'ref: refs/heads/(?<branch>\S+)\s+HEAD') { throw 'Der GitHub-Standardbranch ist nicht ermittelbar.' }
    $branch = $Matches.branch
    # Tags werden wie auf GitHub gesetzt; nur so stimmen lokaler und GitHub-Bereichstag überein.
    Invoke-Git @('fetch', '--quiet', '--prune', '--tags', '--force', 'origin', $branch) | Out-Null
    Remove-Tree
    Invoke-Git @('worktree', 'add', '--quiet', '--detach', $tree, "origin/$branch") | Out-Null

    foreach ($area in Get-ChildItem -LiteralPath (Join-Path $tree 'project') -Directory | Sort-Object Name) {
        $tool = if (Test-Path -LiteralPath (Join-Path $area.FullName 'signing/release.json')) { 'android-release/Get-SignedRelease.ps1' }
                elseif (@('Directory.Build.props', 'project/Directory.Build.props') | Where-Object { Test-Path -LiteralPath (Join-Path $area.FullName $_) }) { 'windows-release/Get-WindowsRelease.ps1' }
        if (-not $tool -or -not (Test-Path -LiteralPath (Join-Path $tree "project/tools/$tool"))) { continue }
        Write-Host "== $($area.Name)"
        & (Get-Process -Id $PID).Path -NoProfile -NonInteractive -File (Join-Path $tree "project/tools/$tool") -Area $area.Name
        if ($LASTEXITCODE -ne 0) { $failed += $area.Name }
    }
} catch {
    Write-Host "FEHLER: $($_.Exception.Message)"
    $failed += '(Lauf)'
} finally {
    try { Remove-Tree } catch { Write-Host "FEHLER: $($_.Exception.Message)"; $failed += '(Aufräumen)' }
    if ($failed) { Write-Host "Nicht abgelegt: $($failed -join ', ')" } else { Write-Host 'Releaseablage ist aktuell.' }
    Stop-Transcript | Out-Null
}
if ($failed) { exit 1 }
