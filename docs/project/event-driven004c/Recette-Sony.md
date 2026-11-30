# Recette Sony du pilote 004-C

Statut actuel · attendre l’APK M5 issue de l’E2E hébergé et le GO de Pierre. La procédure s’effectue sur le PC de Pierre et la Sony reste en v43 jusque-là.

## Mise à niveau en place après GO

Depuis le dépôt Android, utilise les valeurs du manifeste de livraison ($apk, $sha256, $buildTools, $tvAddress). Le script vérifie le package, le numéro 44, le nom de version, le certificat M5 historique et le SHA-256 avant de relever le numéro installé. L’empreinte du certificat est f908bf564ed97ba67e02b1ebc89eb0239cf980752587f55eb9ec0419791a2e9c.

~~~powershell
$platformTools = 'C:\Users\DENIS\Documents\Kiro\platform-tools'
.\qualification\event-driven004\Recette-Sony-004.ps1 -TvAddress $tvAddress -PlatformTools $platformTools -CandidateApk $apk -ExpectedSha256 $sha256 -BuildTools $buildTools
~~~

Si le script rapporte la v43 sur la Sony prévue, la commande explicite de mise à niveau est la suivante.

~~~powershell
$adb = Join-Path $platformTools 'adb.exe'
& $adb -s $tvAddress install -r $apk
if ($LASTEXITCODE -ne 0) { throw 'La mise à niveau en place a échoué.' }
.\qualification\event-driven004\Recette-Sony-004.ps1 -TvAddress $tvAddress -PlatformTools $platformTools
~~~

## Essais à observer

1. **Associations.** Depuis les navigateurs PC et smartphone déjà associés, vérifie que la même TV est proposée. Reprends le QR existant sur le smartphone associé. Vérifie aussi l’autorité historique et le Studio privé. Une invitation à refaire l’association constitue un échec de la migration.
2. **Veille et réveil silencieux.** Laisse une fois SceneVibe TV au premier plan avant de mettre la Sony en veille, puis une fois en dehors de SceneVibe. Au réveil et sans action dans l’app, vérifie l’absence d’invocation de découverte Vercel, Neon et Cloudflare dans les journaux du pilote. Répète après un redémarrage.
3. **Envoi pendant veille.** Envoie une Track publique depuis le smartphone associé pendant que la Sony dort. Au réveil, la Track reste en attente. Ouvre SceneVibe TV, vérifie la nouvelle carte et l’absence de restitution. Presse « Actualiser », puis sélectionne la Track. Vérifie l’acquisition et son reçu sur la commande exacte.
4. **Coupure réseau.** Coupe le réseau au cours d’un transfert, puis rétablis-le. « Actualiser » suivi du choix de la même Track doit reprendre l’envoi encore visible sans nouvel appairage. Contrôle le reçu de cache vérifié.
5. **Restitution.** Après acquisition, démarre la Track volontairement, quitte son écran et vérifie TXT et AUDIO au-dessus du lecteur. Teste MUTE et le recalage. Rejoue avec Prime Video et Netflix sur des médias compatibles. Redémarre hors ligne, retrouve la Track en cache, confirme qu’elle n’a pas démarré et joue-la volontairement. Contrôle que la lecture publique ne génère aucun appel de validation Cloud.
6. **Studio.** Une carte privée doit suivre les contrôles d’autorité et la confirmation existants. Vérifie le Studio avec le compte en place, le reçu réel et la restitution après choix. Le délai public de 24 heures ne modifie pas les droits privés.

## Repli sans effacer les données

En cas d’écart, arrête la recette et conserve l’installation et les observations. Le repli binaire est une mise à niveau en place au numéro supérieur à celui qui se trouve sur la Sony. Elle doit utiliser le même certificat M5 et relire les mêmes espaces de préférences, caches et associations avant livraison. La v43 actuelle reste la référence du comportement à rétablir. Une désinstallation, un effacement des données ou un retour forcé vers un numéro inférieur ferait perdre la garantie de conservation.
