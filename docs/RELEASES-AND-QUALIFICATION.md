# Versions et qualification SceneVibe OS

## Companion TV Android

| VersionCode | Rôle | Sources compilées | GitHub | SHA-256 APK |
|---:|---|---|---|---|
| 44 | Référence physique antérieure | `51bd1a7ae1b06ac05dce14310ee3b82f2729217c` | [Release](https://github.com/pierre22400/scenevibe-tv-companion/releases/tag/v44-m5) · [APK](https://github.com/pierre22400/scenevibe-tv-companion/releases/download/v44-m5/scenevibe-companion-v44-m5.apk) | `57cf5c08870c90ad05be740ad90aa76df474950ba92c046eadaf11df06bfdc01` |
| 45 | Ancien repli vers le profil v43 | `51bd1a7ae1b06ac05dce14310ee3b82f2729217c` | [Release](https://github.com/pierre22400/scenevibe-tv-companion/releases/tag/v45-m5-rollback) · [APK](https://github.com/pierre22400/scenevibe-tv-companion/releases/download/v45-m5-rollback/scenevibe-companion-repli-v45-m5.apk) | `2ddd1d1c45b3ab4734c42b2dfeb3cca61b8d2ccd65aefe1534d616a1d116f8a7` |
| 46 | Référence recommandée 005-A-R | `41d3f54a7f5a8340afe8ae6310f5d31edcab2828` | [Release](https://github.com/pierre22400/scenevibe-tv-companion/releases/tag/v46-m5) · [APK](https://github.com/pierre22400/scenevibe-tv-companion/releases/download/v46-m5/scenevibe-companion-v46-m5.apk) | `ca2ef54f1ebc0ad2758ff1153df3f32147be26c10d7718a5a5d584a5f0cd260f` |
| 47 | Repli 005-A-R vers le profil v44 | `41d3f54a7f5a8340afe8ae6310f5d31edcab2828` | [Release](https://github.com/pierre22400/scenevibe-tv-companion/releases/tag/v47-m5-rollback) · [APK](https://github.com/pierre22400/scenevibe-tv-companion/releases/download/v47-m5-rollback/scenevibe-companion-repli-v47-m5.apk) | `820cc73a6e65db02d9311d50fb56d99bbb665535de1b5cb2aebb6818b6df75b0` |

Les quatre APK d’origine sont signées M5. Les Releases contiennent aussi le ZIP d’origine, les empreintes et la provenance. Package `com.scenevibe.tvcompanionpoc`. Certificat M5 SHA-256 `f908bf564ed97ba67e02b1ebc89eb0239cf980752587f55eb9ec0419791a2e9c`.

Le [run v44/v45](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46633936811) a été déclenché par `b8900c427bc3818a286bdeed0437c3fb7ffed8c8`. Son checkout de construction et les tags pointent sur `51bd1a7ae1b06ac05dce14310ee3b82f2729217c`. La v46 et son repli v47 utilisent deux profils du même commit. Le versionCode plus élevé de la v47 permet l’installation en place de son profil v44 après la v46. La v46 constitue la nouvelle référence recommandée.

## 005-A-R

| Contrôle | Constat | Preuve |
|---|---|---|
| Android JVM et AVD | 1 498 tests JVM réussis, un cas historiquement ignoré. Trois essais AVD v44 → v46 → v47 avec caches et associations. | [Run 46856681567](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46856681567) · [Artefact natif](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46856681567/artifacts/15592430569) |
| Qualification hébergée | Six essais AVD API 31. Studio et Viewer associés sur Preview. Reçus public et privé. Restitution privée 2 TEXT et 1 AUDIO. Restitution publique 1 TEXT et 1 AUDIO après redémarrage hors ligne. | [Run 46907965366](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366) · [Artefact hébergé](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366/artifacts/15618444396) |
| Livraison M5 | Les vingt contrôles sont tracés et le workflow de signature a réussi. | [Vingt contrôles](https://github.com/pierre22400/scenevibe-tv-companion/blob/24731f9ec67354febdec03802242ad3b55ce0d66/qualification/prototype005a/evidence/hosted-005a-results.md) · [Manifeste](https://github.com/pierre22400/scenevibe-tv-companion/blob/41d3f54a7f5a8340afe8ae6310f5d31edcab2828/qualification/prototype005a/release.qualified.json) · [Run 46910046079](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46910046079) |
| Téléviseur Sony | Installation v46 en place et Bibliothèque validées par Pierre, avec les libellés attendus et la bibliothèque privée historique conservée. Recette acceptée avec les constats et dispenses détaillés ci-dessous. | [Rapport de livraison et protocole Sony](https://github.com/pierre22400/scenevibe-tv-companion/blob/e6ae7f08949e9c67aee8551ba14a9548a8d9649f/qualification/prototype005a/evidence/m5-delivery.md) |

Les artefacts Actions des APK v44 et v45 expirent le 31 décembre 2026 à 12 h 12 (Paris). Ceux des v46 et v47 expirent le 1er janvier 2027 à 16 h 10. Les APK téléchargées depuis les Releases GitHub et leurs preuves versionnées ont une référence indépendante de cette expiration.

## Recette physique Sony v46

Décision du propriétaire du 2 décembre 2026. La v46 M5 devient la référence fonctionnelle de SceneVibe TV sur ce périmètre.

| Contrôle | Constat sur Sony |
|---|---|
| Installation en place | PASS |
| Bibliothèque et nouveaux libellés | PASS |
| Prime Video TEXT et AUDIO | PASS |
| Réactivation après veille | PASS. L’anomalie observée sur v44 n’a pas été reproduite. |
| Distribution publique depuis PC | Progression validée. Restitution finale non consignée séparément. |
| Distribution publique depuis smartphone | PASS |
| Distribution privée Studio | PASS |
| QR depuis un smartphone associé | PASS |
| Envoi pendant la veille | PASS |
| Redémarrage hors ligne | Dispensé par le propriétaire |
| Métrologie réseau physique v46 | Dispensée par le propriétaire |

La barre de progression est validée fonctionnellement et ergonomiquement. Les résultats hors ligne sur émulateur API 31 restent documentés à part. La v47 M5 conserve le profil de repli v44.

## Cloud compatible

La Preview 005 utilisée par Studio, le catalogue et le Companion sert `62def256745163d4305ff0d51e715268bfaa5758`. Le scope de qualification est `PROTOTYPE_005_PREVIEW`. Vérifier le commit servi avant toute qualification liée à un changement de référence. [Point de contrôle](https://scenevibe-operator-disposable-git-work-scenevi-799196-archc-ode.vercel.app/api/qualification/autonomous/studio-build)

## Conservation des journaux de qualification

Les deux ZIP de preuves Android ont été conservés à l’identique dans l’espace propriétaire. Leurs rapports et les vingt contrôles restent versionnés sur GitHub.

| ZIP d’origine | SHA-256 | Expiration de l’artefact Actions, heure de Paris |
|---|---|---|
| `scenevibe-005a-android-proof.zip` | `8950b73d542e9db2e3b85da6802c9dad7e17a5098af372d284bc7c5d7472d9da` | 1er janvier 2027, 11 h 05 |
| `sv005a-hosted-android-proof.zip` | `7edc6a297a6085b14e6f5ebb7ab20d9811b22a290e12d13c47bbd1b36b0b8871` | 1er janvier 2027, 16 h 00 |
