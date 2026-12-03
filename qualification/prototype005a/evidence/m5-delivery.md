# SceneVibe 005-A-R · Livraison M5

**2 décembre 2026 · Candidate v46 et repli v47 disponibles**

Le workflow M5 a réussi à la deuxième tentative sur le même commit. Le premier essai s’était arrêté pendant la résolution des dépendances après des réponses HTTP 429 de Maven Central. Les deux archives de la tentative réussie ont été téléchargées et vérifiées. [Run de livraison 46910046079](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46910046079) · [Tentative réussie](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46910046079/attempts/2)

| Rôle | Artefact GitHub Actions | Version Android | Expiration, heure de Paris |
|---|---|---|---|
| Candidate | [scenevibe-companion-v46-m5.apk](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46910046079/artifacts/15620063401) | `46` · `0.8.2-scenevibe-v46-stabilisation-005a` | 1er janvier 2027 à 16 h 10 min 36 s |
| Repli au profil v44 | [scenevibe-companion-repli-v47-m5.apk](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46910046079/artifacts/15619313951) | `47` · `0.8.2-scenevibe-v47-repli-v44` | 1er janvier 2027 à 16 h 10 min 37 s |

Les deux APK portent le paquet `com.scenevibe.tvcompanionpoc`, un seul signataire, les signatures APK v2 et v3 valides et les sept permissions de la v44 de référence. L’empreinte SHA-256 du certificat M5 est `f908bf564ed97ba67e02b1ebc89eb0239cf980752587f55eb9ec0419791a2e9c`.

| APK | SHA-256 vérifié |
|---|---|
| v46 | `ca2ef54f1ebc0ad2758ff1153df3f32147be26c10d7718a5a5d584a5f0cd260f` |
| v47 | `820cc73a6e65db02d9311d50fb56d99bbb665535de1b5cb2aebb6818b6df75b0` |

Chaque archive contient l’APK, son `SHA256SUMS`, la provenance, le manifeste de qualification et les contrôles de package, de signature et de permissions. La vérification a rapproché les empreintes des archives et des APK, le manifeste et les champs de provenance du run effectif.

## Références de qualification

| Élément | Preuve |
|---|---|
| Commit Android signé | [`41d3f54a7f5a8340afe8ae6310f5d31edcab2828`](https://github.com/pierre22400/scenevibe-tv-companion/commit/41d3f54a7f5a8340afe8ae6310f5d31edcab2828) |
| Cloud réellement servi | [`62def256745163d4305ff0d51e715268bfaa5758`](https://github.com/pierre22400/interface-scenevibe/commit/62def256745163d4305ff0d51e715268bfaa5758) · [Preview 005](https://scenevibe-operator-disposable-git-work-scenevi-799196-archc-ode.vercel.app/api/qualification/autonomous/studio-build) |
| Déploiement Preview | [`dpl_CB3ExF2uFbMzXkELm5mdRHVuTkqr`](https://vercel.com/archc-ode/scenevibe-operator-disposable/dpl_CB3ExF2uFbMzXkELm5mdRHVuTkqr) |
| Qualification native | [Run 46856681567](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46856681567) · 1 498 tests JVM et trois essais instrumentés réussis |
| Qualification hébergée | [Run 46907965366](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366) · six essais instrumentés réussis |
| Contrôles de livraison | [Manifeste des 20 contrôles](https://github.com/pierre22400/scenevibe-tv-companion/blob/41d3f54a7f5a8340afe8ae6310f5d31edcab2828/qualification/prototype005a/release.qualified.json) · [Détail et portée des preuves](https://github.com/pierre22400/scenevibe-tv-companion/blob/24731f9ec67354febdec03802242ad3b55ce0d66/qualification/prototype005a/evidence/hosted-005a-results.md) |

La révision privée a restitué deux TEXT et un AUDIO sur l’émulateur. La Track publique a restitué un TEXT et un AUDIO après redémarrage hors ligne. Le réveil du banc et la lecture hors ligne ont chacun donné zéro octet émis par l’UID SceneVibe dans la fenêtre mesurée. La vérification mobile reprend le parcours navigateur 005-A déjà validé sur le même Cloud. Le reçu hébergé public provient du Viewer PC et le lien QR a retrouvé cette commande dans le navigateur associé. La restitution physique Prime Video et la mesure réseau avec contrôle positif sur Sony sont des étapes de la recette d’installation.

## Installation sur Sony

Extraire l’archive v46 dans le même dossier que [Installer-Sony.ps1](https://github.com/pierre22400/scenevibe-tv-companion/blob/b96acbd55bc82372518bd2e459b14f444ee9b99f/qualification/prototype005a/Installer-Sony.ps1). Relever le numéro de série exact avec `adb devices` et ajuster le dossier du SDK Android selon l’installation.

```powershell
$serial = 'SERIE_ADB_SONY'
$sha256 = ((Get-Content -LiteralPath '.\SHA256SUMS' -TotalCount 1) -split '\s+')[0]
$buildTools = Join-Path $env:LOCALAPPDATA 'Android\Sdk\build-tools\34.0.0'
.\Installer-Sony.ps1 -Serial $serial -Apk '.\scenevibe-companion-v46-m5.apk' `
  -Sha256 $sha256 -Version 46 -BuildTools $buildTools -WhatIf
```

Après vérification, relancer sans `-WhatIf`. Le script installe la candidate en place avec `adb install -r` et relit le versionCode installé.

1. Vérifier la Bibliothèque, les Tracks locales et l’association Studio après la mise à jour.
2. Choisir une Track connue et lancer Prime Video. Contrôler TEXT, AUDIO, MUTE et le recalage. Désactiver la Track et vérifier le titre dans la confirmation.
3. Mettre la Sony en veille, la réveiller, puis sélectionner la même Track locale. Observer la réactivation et mesurer le réveil avec le contrôle positif « Actualiser ». [Protocole Sony](https://github.com/pierre22400/scenevibe-tv-companion/blob/b96acbd55bc82372518bd2e459b14f444ee9b99f/qualification/prototype005a/Mesure-Sony.ps1)
4. Rejouer l’envoi PC, smartphone et QR, puis l’envoi privé. Vérifier la progression et le rendu public hors ligne après redémarrage. [Recette complète](https://github.com/pierre22400/scenevibe-tv-companion/blob/b96acbd55bc82372518bd2e459b14f444ee9b99f/qualification/prototype005a/README.md)

Le repli v47 reprend le profil fonctionnel v44. Si le diagnostic justifie son installation et après accord, répéter le contrôle avec son archive, son `SHA256SUMS` et `-Version 47`.
