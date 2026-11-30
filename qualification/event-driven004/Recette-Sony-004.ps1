param(
    [Parameter(Mandatory = $true)]
    [ValidatePattern('^([0-9]{1,3}\.){3}[0-9]{1,3}:[0-9]{1,5}$')]
    [string] $TvAddress,
    [string] $PlatformTools = 'C:\Users\DENIS\Documents\Kiro\platform-tools',
    [string] $CandidateApk,
    [string] $ExpectedSha256,
    [string] $BuildTools
)

<#
Observe l'installation SceneVibe et, si demandé, vérifie hors TV un candidat.
Le script ne modifie ni l'application, ni les associations, ni ses fichiers.
#>
$ErrorActionPreference = 'Stop'
$adb = Join-Path $PlatformTools 'adb.exe'
$application = 'com.scenevibe.tvcompanionpoc'
$expectedCertificate = 'f908bf564ed97ba67e02b1ebc89eb0239cf980752587f55eb9ec0419791a2e9c'

if (-not (Test-Path -LiteralPath $adb -PathType Leaf)) {
    throw 'adb.exe introuvable dans le dossier indiqué.'
}
if ($CandidateApk) {
    if ($ExpectedSha256 -notmatch '^[a-fA-F0-9]{64}$' -or -not $BuildTools) {
        throw 'Utilise l’empreinte et les outils Android référencés par le manifeste de livraison approuvé.'
    }
    $candidate = (Resolve-Path -LiteralPath $CandidateApk).Path
    if ((Get-FileHash -LiteralPath $candidate -Algorithm SHA256).Hash -ne $ExpectedSha256) {
        throw 'Empreinte de l’APK différente du manifeste.'
    }
    $apksigner = Join-Path $BuildTools 'apksigner.bat'
    $badging = Join-Path $BuildTools 'aapt.exe'
    $apkSignature = & $apksigner verify --verbose --print-certs $candidate
    if ($LASTEXITCODE -ne 0 -or -not ($apkSignature | Select-String -SimpleMatch $expectedCertificate)) {
        throw 'Certificat historique M5 absent ou signature APK invalide.'
    }
    $apkMetadata = & $badging dump badging $candidate
    $expectedMetadata = "package: name='$application' versionCode='44' versionName='0.8.2-event-driven-local-track-v44-qualification'"
    if ($LASTEXITCODE -ne 0 -or -not ($apkMetadata | Select-String -SimpleMatch $expectedMetadata) -or
        ($apkMetadata | Select-String -SimpleMatch 'application-debuggable')) {
        throw 'Package, version ou variante inattendus.'
    }
    Write-Output 'Contrôles locaux du candidat réussis.'
}

& $adb connect $TvAddress
if ($LASTEXITCODE -ne 0) { throw 'ADB ne peut pas se connecter à la Sony.' }
$status = & $adb -s $TvAddress shell dumpsys package $application
if ($LASTEXITCODE -ne 0 -or -not ($status | Select-String -SimpleMatch "Package [$application]")) {
    throw 'Package SceneVibe introuvable sur cette adresse.'
}
$status | Select-String -Pattern '^\s+version(Code|Name)=' | ForEach-Object { $_.Line.Trim() }
