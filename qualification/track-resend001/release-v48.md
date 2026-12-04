## SceneVibe Companion v48 M5

Le Companion peut réutiliser les fichiers privés vérifiés lors d’un renvoi volontaire de la même publication. L’affectation est contrôlée par le Cloud avant réutilisation et le reçu est émis après vérification. La qualification AVD mesure séparément les transferts média et les contrôles d’autorisation.

Mise à jour de la v46 M5 ou de la v47 M5 via la connexion ADB déjà utilisée pour la Sony. Après téléchargement de l’APK, vérifie son SHA-256 avec le fichier joint `SHA256SUMS`. Remplace l’exemple de numéro de série par celui que donne `adb devices -l`.

```powershell
$apk = Join-Path $env:USERPROFILE 'Downloads\scenevibe-companion-v48-m5.apk'
adb devices -l
Get-FileHash -Algorithm SHA256 $apk
adb -s 'IP_DE_LA_SONY:5555' install -r $apk
```

1. Vérifie que l’association et les Tracks locales sont conservées.
2. Envoie puis renvoie une Track privée depuis le Studio. Dans la Bibliothèque, actualise puis choisis explicitement la Track. Vérifie la restitution et la réutilisation apparente du cache.
3. Vérifie une restitution publique et l’absence d’activation spontanée à réception et au réveil.
