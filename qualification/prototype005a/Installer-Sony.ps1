<#
.SYNOPSIS
Vérifie le fichier M5 puis installe en place la candidate 46 ou le repli 47.
#>
[CmdletBinding(SupportsShouldProcess = $true)]
param(
  [Parameter(Mandatory = $true)][string]$Serial,
  [Parameter(Mandatory = $true)][string]$Apk,
  [Parameter(Mandatory = $true)][string]$Sha256,
  [Parameter(Mandatory = $true)][ValidateSet(46,47)][int]$Version,
  [Parameter(Mandatory = $true)][string]$BuildTools,
  [string]$Adb = 'adb'
)

$ErrorActionPreference = 'Stop'
$packageName = 'com.scenevibe.tvcompanionpoc'
$certificate = 'f908bf564ed97ba67e02b1ebc89eb0239cf980752587f55eb9ec0419791a2e9c'
$path = (Resolve-Path -LiteralPath $Apk).Path
if ($Sha256 -notmatch '^[a-fA-F0-9]{64}$' -or (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash -ine $Sha256) {
  throw 'Empreinte SHA-256 incorrecte.'
}
$signature = & (Join-Path $BuildTools 'apksigner.bat') verify --verbose --print-certs $path
if ($LASTEXITCODE -ne 0 -or
    $signature -notcontains "Signer #1 certificate SHA-256 digest: $certificate" -or
    $signature -notcontains 'Number of signers: 1') { throw 'Signature M5 non vérifiée.' }
$badging = & (Join-Path $BuildTools 'aapt.exe') dump badging $path
if ($LASTEXITCODE -ne 0 -or !($badging -match "^package: name='$packageName' versionCode='$Version' ")) {
  throw 'Paquet ou version inattendus.'
}
$state = & $Adb '-s' $Serial 'get-state'
if ($LASTEXITCODE -ne 0 -or ($state -join '').Trim() -ne 'device') { throw 'Sony ADB indisponible.' }
$previous = & $Adb '-s' $Serial 'shell' 'dumpsys' 'package' $packageName
if ($LASTEXITCODE -ne 0 -or (($previous -join "`n") -notmatch '(?m)^\s*versionCode=(\d+)\b')) {
  throw 'Mise à jour refusée : Companion existant introuvable.'
}
if ([int]$Matches[1] -gt $Version) { throw 'Le fichier a un code inférieur à la version installée.' }
if ($PSCmdlet.ShouldProcess($Serial, "Mise à jour SceneVibe en place vers la v$Version")) {
  $result = & $Adb '-s' $Serial 'install' '-r' $path
  if ($LASTEXITCODE -ne 0 -or $result -notcontains 'Success') { throw "Mise à jour refusée : $result" }
  $installed = & $Adb '-s' $Serial 'shell' 'dumpsys' 'package' $packageName
  if ($LASTEXITCODE -ne 0 -or (($installed -join "`n") -notmatch "(?m)^\s*versionCode=$Version\b")) {
    throw "La version installée n'a pas pu être confirmée."
  }
  Write-Host "SceneVibe v$Version installée en place. Vérifie la Bibliothèque avant de lancer la recette."
}
