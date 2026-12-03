<#
.SYNOPSIS
Mesure le trafic réseau du Companion 005-A sur une Sony sans ouvrir SceneVibe
pendant les phases stériles. Un contrôle positif qualifie d'abord les compteurs.
#>
[CmdletBinding()]
param(
  [Parameter(Mandatory = $true)][string]$Serial,
  [string]$Adb = 'adb',
  [ValidateNotNullOrEmpty()][int[]]$StandbyMinutes = @(3, 5, 5),
  [string]$Output = 'SceneVibe-005A-reveil.json'
)

$ErrorActionPreference = 'Stop'
$packageName = 'com.scenevibe.tvcompanionpoc'

function Invoke-SceneVibeAdb {
  <# Exécute une lecture ADB sur le seul numéro de série désigné. #>
  param([string[]]$Arguments)
  $result = & $Adb '-s' $Serial @Arguments 2>&1
  if ($LASTEXITCODE -ne 0) { throw "Lecture ADB impossible : $($result -join ' ')" }
  return ($result -join "`n")
}

function Get-SceneVibeSample {
  <# Résout l'UID en direct et valide les quatre compteurs bruts du processus. #>
  param([string]$Phase)
  $androidUser = (Invoke-SceneVibeAdb @('shell','am','get-current-user')).Trim()
  if ($androidUser -notmatch '^\d+$') { throw 'Utilisateur Android non identifiable.' }
  $packages = Invoke-SceneVibeAdb @('shell','cmd','package','list','packages','--user',$androidUser,'-U',$packageName)
  $uidMatch = [regex]::Match($packages, '(?m)^package:' + [regex]::Escape($packageName) + '\s+uid:(\d+)\s*$')
  if (!$uidMatch.Success) { throw 'UID Android du Companion non identifiable.' }
  $component = "$packageName/$packageName.PublicCompanionService"
  $dump = Invoke-SceneVibeAdb @('shell','dumpsys','activity','service',$component,'scenevibe-network-005a')
  $line = [regex]::Match($dump, '(?m)^\s*SV005A_NETWORK (?<fields>[^\r\n]+)')
  if (!$line.Success) { throw 'Mesure non évaluable : service 005-A absent ou compteur indisponible.' }
  $facts = [ordered]@{ phase = $Phase; utc = (Get-Date).ToUniversalTime().ToString('o') }
  foreach ($entry in [regex]::Matches($line.Groups['fields'].Value, '([a-zA-Z]+)=(-?\d+)')) {
    $facts[$entry.Groups[1].Value] = [long]$entry.Groups[2].Value
  }
  foreach ($key in @('uid','pid','instanceMs','epochMs','tx','rx','rxPackets','txPackets','https','replies','inbox','inboxOk')) {
    if (!$facts.Contains($key) -or $facts[$key] -lt 0) { throw "Mesure non évaluable : compteur $key absent." }
  }
  if ($facts.uid -ne [long]$uidMatch.Groups[1].Value) { throw 'Mesure non évaluable : UID différent.' }
  return $facts
}

function Compare-SceneVibeSample {
  <# Calcule des deltas uniquement sur la même durée de vie du service. #>
  param($Before, $After)
  foreach ($key in @('uid','pid','instanceMs')) {
    if ($Before[$key] -ne $After[$key]) { throw "Mesure non évaluable : $key a changé." }
  }
  if ($After.epochMs -le $Before.epochMs) { throw 'Horodatage Android non monotone sur la fenêtre.' }
  $delta = [ordered]@{}
  foreach ($key in @('tx','rx','txPackets','rxPackets','https','replies','inbox','inboxOk')) {
    $delta[$key] = $After[$key] - $Before[$key]
    if ($delta[$key] -lt 0) { throw "Mesure non évaluable : compteur $key réinitialisé." }
  }
  return $delta
}

if (($StandbyMinutes | Where-Object { $_ -lt 1 }).Count -gt 0) { throw 'Chaque durée doit être positive.' }
$deviceVersion = Invoke-SceneVibeAdb @('shell','dumpsys','package',$packageName)
if ($deviceVersion -notmatch '(?m)^\s*versionCode=46(?:\s|$)') { throw 'Cette procédure exige la v46 sur la Sony.' }
$results = [ordered]@{ schema = 'scenevibe.005a.sony-network.v1'; state = 'INCOMPLETE'; cycles = @() }
try {
  [void](Read-Host 'Ouvre Bibliothèque sur la Sony associée, attends la fin de toute opération, puis valide ici')
  $before = Get-SceneVibeSample 'positif-avant'
  [void](Read-Host 'Appuie une fois sur Actualiser, attends la réponse affichée, puis valide ici')
  $after = Get-SceneVibeSample 'positif-apres'
  $delta = Compare-SceneVibeSample $before $after
  $results.positive = [ordered]@{ before = $before; after = $after; delta = $delta }
  if ($delta.inbox -ne 1 -or $delta.inboxOk -ne 1 -or $delta.tx -le 0 -or $delta.rx -le 0) {
    throw 'Contrôle positif non concluant : le groupement et ses octets doivent apparaître dans les relevés.'
  }
  [void](Read-Host "Quitte SceneVibe pour l'accueil Android. Ne lance aucune lecture et valide ici")
  foreach ($minutes in $StandbyMinutes) {
    $before = Get-SceneVibeSample 'sterile-avant'
    [void](Read-Host "Mets la Sony en veille normale maintenant et valide ici")
    Start-Sleep -Seconds ($minutes * 60)
    [void](Read-Host "Rallume la Sony. Reste sur l'accueil Android sans ouvrir SceneVibe, attends 30 secondes et valide ici")
    $after = Get-SceneVibeSample 'sterile-apres'
    $delta = Compare-SceneVibeSample $before $after
    $events = Invoke-SceneVibeAdb @('logcat','-d','-v','epoch','-s','SceneVibeCloudPower:I','SceneVibeHttp:I','*:S')
    $observed = @($events -split '\r?\n' | ForEach-Object {
      if ($_ -match '^\s*(\d+\.\d+)\s+.*(SceneVibeCloudPower|SceneVibeHttp)') {
        $timeMs = [double]::Parse($Matches[1], [Globalization.CultureInfo]::InvariantCulture) * 1000
        if ($timeMs -ge $before.epochMs -and $timeMs -le $after.epochMs) { $_ }
      }
    })
    $standbySeconds = 0
    $powerPattern = '(?m)^\s*(\d+\.\d+)[^\r\n]+standby=true[^\r\n]*[\s\S]*?^\s*(\d+\.\d+)[^\r\n]+standby=false'
    if (($observed -join "`n") -match $powerPattern) {
      $culture = [Globalization.CultureInfo]::InvariantCulture
      $standbySeconds = [double]::Parse($Matches[2], $culture) - [double]::Parse($Matches[1], $culture)
    }
    $edges = $standbySeconds -ge ($minutes * 60 - 5)
    $quiet = @($delta.Values | Where-Object { $_ -ne 0 }).Count -eq 0
    $results.cycles += [ordered]@{ minutes = $minutes; standbySeconds = $standbySeconds; before = $before; after = $after; delta = $delta
      standbyAndWakeObserved = $edges; noDelta = $quiet; events = $observed }
  }
  if (@($results.cycles | Where-Object { !$_.standbyAndWakeObserved }).Count -gt 0) {
    $results.state = 'NON_EVALUABLE'
  } elseif (@($results.cycles | Where-Object { !$_.noDelta }).Count -gt 0) { $results.state = 'TRAFIC_OBSERVE'
  } else { $results.state = 'SILENCE_OBSERVE_UID_ET_HTTPS' }
} catch {
  $results.state = 'NON_EVALUABLE'
  $results.error = $_.Exception.Message
  throw
} finally {
  $results | ConvertTo-Json -Depth 9 | Set-Content -Encoding utf8 -LiteralPath $Output
}
Write-Host "Résultat local : $($results.state). Comparer les fenêtres UTC avec les requêtes Preview."
