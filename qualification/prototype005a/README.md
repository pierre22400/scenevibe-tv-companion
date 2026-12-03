# SceneVibe TV 005-A · Stabilisation et recette Sony

## Versions et données

| Version | Profil | Usage |
|---|---|---|
| 44 M5 | Pilote 005 | Référence déjà installée sur la Sony |
| 46 M5 | Pilote 005 avec le correctif 005-A | Candidate conditionnée à la réussite du parcours hébergé |
| 47 M5 | Profil fonctionnel v44 du pilote 005 | Repli installable par-dessus la v46 |

Paquet `com.scenevibe.tvcompanionpoc`. Les fichiers cache, les preuves d'acquisition, les préférences et la génération d'association gardent le format du pilote 005. Le repli v47 conserve l'origine de qualification 005. Le navigateur et la TV continuent d'exercer les droits publics et privés existants.

La [v44 signée de référence](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46633936811/artifacts/15480162329) a été téléchargée et vérifiée. Son SHA-256 APK est `57cf5c08870c90ad05be740ad90aa76df474950ba92c046eadaf11df06bfdc01`. Le certificat M5 requis pour la v46 et la v47 est `f908bf564ed97ba67e02b1ebc89eb0239cf980752587f55eb9ec0419791a2e9c`.

## Corrections et libellés

La veille confirmée libère le moteur de restitution et rend caduc un geste antérieur encore en traitement. La sortie de veille rend un nouveau choix possible. Une session MEDIA arrivée dans l'état terminal `MEDIA_RESELECT_REQUIRED` ou `MEDIA_STOPPED` cède au nouveau geste. Le cache vérifié et les contrôles d'admission MEDIA restent les références. Les traces Sony v44 montrent bien les transitions physiques. Le lien entre le jeton MEDIA résiduel et l'échec précis de la Sony reste à confirmer par la recette v46.

| Avant | À partir de v46 |
|---|---|
| Bibliothèque SceneVibe | Tracks issues du catalogue public SceneVibe |
| Choisis une Track pour lancer sa restitution | Choisir une Track pour qu'elle soit lue automatiquement au lancement du film |
| Arrêter la restitution SceneVibe | Désactiver temporairement la track active (nécessaire pour en télécharger une nouvelle) |
| Envois en attente | Tracks en attente de téléchargement depuis le CLOUD |
| Studio privé dans la Bibliothèque | Tracks privées |
| Préparation de la track… | Votre track sélectionnée est en cours de téléchargement… |
| Track sélectionnée · attente du média compatible | Track sélectionnée : vous pouvez maintenant démarrer le film sur la plateforme de streaming en quittant cette application. |

« Bibliothèque », « MES TRACKS », « Tracks sur cette TV » et « Actualiser » sont conservés. Une Track distante présente une consigne différente selon l'état du moteur. La confirmation « Track désactivée » reprend le titre après l'arrêt effectif. La barre suit les octets reçus. Le pourcentage repose sur la taille du manifeste lorsque les lectures sont dénombrables. La vérification a son propre état. Les acquisitions publiques et privées partagent une réservation locale et gardent leurs propres contrôles de droits et d'intégrité.

La **Bibliothèque privée historique** reste accessible. `TvShellController` rend encore la section `CloudMultimediaControls`, et `MainActivity` continue d'y brancher les sources historiques de contenus et de cache. La couverture des sources de remplacement n'établit pas l'inutilité de cet accès pour les installations existantes.

## Installation en place et repli

Depuis PowerShell, après disponibilité de l'archive M5 et de son fichier `SHA256SUMS`, connecte ADB à la Sony et relève le numéro de série exact avec `adb devices`. Ouvre le répertoire de ces scripts. L'empreinte attendue est celle du fichier APK extrait. Le script contrôle le paquet, le numéro de version, la signature et l'installation existante avant `adb install -r`.

```powershell
.\Installer-Sony.ps1 -Serial 'SERIE_ADB_SONY' -Apk '.\scenevibe-companion-v46-m5.apk' `
  -Sha256 'SHA256_V46_PUBLIE' -Version 46 -BuildTools "$env:LOCALAPPDATA\Android\Sdk\build-tools\34.0.0" -WhatIf
```

Relance la même commande sans `-WhatIf` pour l'installation. En cas de repli après diagnostic, utilise l'APK M5 `scenevibe-companion-repli-v47-m5.apk`, son empreinte publiée et `-Version 47`. Vérifie ensuite les Tracks locales et l'association. Android accepte le repli fonctionnel grâce au code supérieur 47. Garde l'installation et ses données en place, avec une commande `install -r` exclusivement.

## Recette physique progressive

1. Installe la v46 M5 sur la v44 après validation de la livraison. Ouvre la Bibliothèque, contrôle les Tracks locales déjà acquises et l'association Studio. Vérifie les libellés et la navigation à la télécommande.
2. Choisis une Track locale puis ouvre Prime Video. Contrôle TXT, AUDIO, MUTE et le recalage. Désactive la Track et vérifie que la confirmation nomme le bon titre.
3. Sélectionne à nouveau cette Track. Mets la TV en veille, réveille-la, puis ouvre la Bibliothèque. Vérifie l'absence de reprise spontanée. Sélectionne cette même Track et relance Prime. Vérifie que le cache suffit et qu'un nouveau téléchargement est absent.
4. Depuis le PC habituel puis le smartphone associé, envoie une Track publique de test. Vérifie la récupération explicite si le PC porte encore une ancienne destination. Ouvre le QR dans le navigateur mobile associé. Sur la TV, utilise « Actualiser », puis choisis volontairement la Track. Vérifie la progression, la vérification et le message de lancement du film. Rejoue avec une Track privée autorisée depuis Studio.
5. Redémarre la Sony hors ligne et rejoue la Track publique depuis son cache. Mesure ensuite les réveils stériles avec le réseau rétabli. En cas de repli autorisé, vérifie la même lecture locale et l'association après installation en place de la v47.

## Mesure réseau

```powershell
.\Mesure-Sony.ps1 -Serial 'SERIE_ADB_SONY' -StandbyMinutes 3,5,5 -Output 'SceneVibe-005A-reveil.json'
```

« Actualiser » une fois en ligne sert de contrôle positif. Le script exige une lecture groupée réussie et des octets transmis et reçus par le UID dynamique du Companion. Chaque fenêtre couvre une veille normale et un réveil depuis l'accueil Android. Le résultat inclut le nombre d'octets et de paquets, les tentatives HTTPS, leurs réponses et les heures UTC pour rapprochement avec les requêtes Preview. Un changement de UID ou d'instance, des compteurs indisponibles ou une veille non constatée empêchent de conclure. Une fenêtre sans delta établit le silence du Companion sur cette fenêtre. L'usage agrégé de Neon ne permet pas à lui seul d'attribuer le trafic à un équipement.

## Chaîne de qualification et de livraison

- [Qualification Android 005-A réussie](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46856681567) · 1 498 tests JVM réussis, un test historiquement ignoré, aucun échec. La comparaison avec la v44 conserve les 1 493 cas précédemment réussis. Les deux scripts PowerShell passent l'analyse de syntaxe. [Inventaire](unit-inventory.json).
- Le même AVD conserve l'association et le reçu du cache lors des mises à jour v44 → v46 → v47. Les trois tests instrumentés passent. Le moteur v46 redémarre localement après un événement de veille injecté et un nouveau choix, avec un delta d'émission Android de zéro octet dans cette fenêtre. [Marqueurs versionnés](evidence/) · [Archive vérifiée de la qualification](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46856681567/artifacts/15592430569).
- [Capture native de la Bibliothèque et de la barre](evidence/android-tv-bibliotheque-progression-fixture.png). L'écran est celui de l'AVD pendant un transfert de test à taille indéterminée. Le test unitaire de progression vérifie aussi le pourcentage calculé et la transition vers la vérification.
- Le banc hébergé 005-A réutilise le Companion authentique sur AVD, une seule association 005 et le flux normal Studio OAuth. La clé publique éphémère et la cible Preview déclenchent ce banc sur la branche isolée quand la session Studio est prête. Une intention privée et une commande Viewer sont requises pour produire des reçus authentiques.
- Le workflow de livraison exige un dépôt dédié de `release.qualified.json`, les résultats réussis sur l'AVD et le banc hébergé, l'identité des sources Android et le commit Cloud réellement servi. Il signe avec M5 après ces contrôles, puis publie deux archives séparées. La procédure physique s'applique aux artefacts signés ainsi obtenus.
