# HYGIENE 002 · Clôture finale Android

**3 décembre 2026 · Intégration et nettoyage terminés.**

La [PR 56](https://github.com/pierre22400/scenevibe-tv-companion/pull/56) a intégré le socle qualifié dans [`main`](https://github.com/pierre22400/scenevibe-tv-companion/commit/4121259eee7fcb1f78f4164801c960ee306858db). Les deux parents sont `c8778c8789523920358397c980a2b5b0eab995de` et `470535b29ad498bcbe40b9cd46be9ef3b9a8c74d`. L’arbre fusionné `33efaa230c5a6f9c64f0b8b4efc3db75cc1b7dd8` est identique à la tête validée. La [protection de `main`](https://github.com/pierre22400/scenevibe-tv-companion/settings/rules/28605348) est active et impose une PR, interdit la suppression et les force-push, et demande zéro revue obligatoire.

## Retrait de TV-FIRST 008

Les [deux archives Git et les preuves Android](https://github.com/pierre22400/scenevibe-tv-companion/blob/f9d4e9d062c2c7ae97594cd34ed47f4b2a396e2e/docs/github-hygiene-002/tv-first-008/README.md) conservent le jalon historique et le dernier état avant retrait avec leur code, manifests, tests et procédés de qualification. Seuls la variante autonome `tvfirst008` et les contrôles de son banc cessent de tourner. Le code Java, les ressources et le manifeste réutilisé sont conservés. Les contrôles d’identité, de cache, d’origine HTTPS et de fermeture du profil debug restent actifs. Les autres profils réutilisés et les chantiers d’expérimentation identifiés demeurent disponibles.

| Contrôle | Constat | Preuve |
|---|---|---|
| Android TV API 31 sur `d0348325b49fe73da4bfd3d39823c7a10bc71ab1` | v44 → v46 → v47 en place. Cache, association, reçu et contenu hors ligne conservés. Trois tests instrumentés réussis. Rechoix local en v46 à zéro octet sortant dans la fenêtre instrumentée. 1 524 tests JVM réussis et 1 ignoré. | [47049291882](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47049291882) |
| JVM et lint sur `470535b29ad498bcbe40b9cd46be9ef3b9a8c74d` | 1 488 tests JVM réussis et 1 ignoré. L’assertion sauvegardée du transport HTTPS a été exécutée et réussie. Mêmes tâches, miroir Maven Central sur le runner après plusieurs HTTP 429. SHA-256 de l’archive XML `e2118931bc25a193886c8ede34a2da351ca78449d6e2126ad59be33fa5584247`. | [47050658591](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47050658591) · [HTTP 429 sur le runner standard](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47050089504) |
| Persistance Android API 31 et 35 | Deux jobs réussis. | [47050089621](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47050089621) |
| Différentiel du moteur média | API 31 et API 35 réussies. | [47050089632](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47050089632) |
| Smoke Android 15 | Réussi sur l’image Android standard API 35. | [47050089496](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47050089496) |
| Build et lint historiques Companion Cloud Android TV 002 | Réussis. | [47050089716](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47050089716) |
| Contrôles JVM et lint après fusion dans main | Réussis sur le runner standard. | [47051375275](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47051375275) |
| Build et lint intégrés après fusion dans main | Réussis. | [47051375214](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47051375214) |

Le seul changement après le run Android TV porte sur une assertion JVM. La qualification hébergée `46907965366`, la preuve native initiale et le [manifeste des 20 contrôles M5](https://github.com/pierre22400/scenevibe-tv-companion/blob/41d3f54a7f5a8340afe8ae6310f5d31edcab2828/qualification/prototype005a/release.qualified.json) restent les références de livraison.

## Releases M5

Les Releases [v44](https://github.com/pierre22400/scenevibe-tv-companion/releases/tag/v44-m5), [v45](https://github.com/pierre22400/scenevibe-tv-companion/releases/tag/v45-m5-rollback), [v46](https://github.com/pierre22400/scenevibe-tv-companion/releases/tag/v46-m5) et [v47](https://github.com/pierre22400/scenevibe-tv-companion/releases/tag/v47-m5-rollback) sont préservées. La v46 reste la référence recommandée et la v47 garde le profil fonctionnel v44. Les deux tags de construction pointent sur `41d3f54a7f5a8340afe8ae6310f5d31edcab2828`. Les identifiants des assets et leurs digests GitHub sont identiques avant et après intégration.

| APK pérenne | SHA-256 |
|---|---|
| [v46 M5](https://github.com/pierre22400/scenevibe-tv-companion/releases/download/v46-m5/scenevibe-companion-v46-m5.apk) | `ca2ef54f1ebc0ad2758ff1153df3f32147be26c10d7718a5a5d584a5f0cd260f` |
| [v47 M5](https://github.com/pierre22400/scenevibe-tv-companion/releases/download/v47-m5-rollback/scenevibe-companion-repli-v47-m5.apk) | `820cc73a6e65db02d9311d50fb56d99bbb665535de1b5cb2aebb6818b6df75b0` |

Paquet `com.scenevibe.tvcompanionpoc`, versions Android 46 et 47. Le [dossier M5](https://github.com/pierre22400/scenevibe-tv-companion/blob/e6ae7f08949e9c67aee8551ba14a9548a8d9649f/qualification/prototype005a/evidence/m5-delivery.md) consigne les sept permissions et le certificat historique M5 `f908bf564ed97ba67e02b1ebc89eb0239cf980752587f55eb9ec0419791a2e9c`. La procédure d’installation en place utilise `Installer-Sony.ps1` avec `-WhatIf`, puis `adb install -r` via le script après contrôle du numéro de série, de l’APK et du certificat. Le repli par v47 suit la même procédure avec son empreinte.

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

## Clôture des PR et nettoyage

La [PR 46](https://github.com/pierre22400/scenevibe-tv-companion/pull/46) est fermée après vérification de son [tag d’archive](https://github.com/pierre22400/scenevibe-tv-companion/tree/archive/hygiene002/closure/android-pr46) au SHA `35ec1482f897bd85ba193fc55ebf012752b07df5`. Sa branche reste disponible pour la qualification autonome. Les 14 autres PR Android ouvertes ont été conservées individuellement pour leurs travaux et preuves propres.

| Branche supprimée | Dernier SHA et restauration |
|---|---|
| `docs/adb-local-002-audio-physical-qualification` | `df9a56a78ab57dd536ebe4eb6186a60ed668b435` · [Tag d’archive](https://github.com/pierre22400/scenevibe-tv-companion/tree/archive/hygiene002/docs/adb-local-002-audio-physical-qualification) |
| `docs/scenevibe-v19-sony-qualified-20261105` | `49b0183b3c14d46fae2fdcb880a23f0435f12f46` · [Tag d’archive](https://github.com/pierre22400/scenevibe-tv-companion/tree/archive/hygiene002/docs/scenevibe-v19-sony-qualified-20261105) |

La recherche dans les workflows et dossiers de qualification des 63 têtes Android a relevé uniquement des références d’inventaire et d’archivage pour ces deux branches. Le nettoyage a revérifié leur SHA, leur tag exact, les PR et les jobs actifs. Le hook a validé les SHA annoncés par Git juste avant le lot atomique. GitHub a ensuite confirmé les deux absences distantes et l’intégrité des références conservées. [47051495242](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47051495242) · [Journal machine](github-hygiene-002/closure-prune-evidence.json).

| Indicateur | Valeur finale |
|---|---:|
| Branches Android | 61 |
| Branches Cloud | 65 |
| PR Android ouvertes | 14 |
| PR Cloud ouvertes | 2 |
| Suppressions Android cumulées | 23 |
| Suppressions Cloud cumulées | 38 |
| Suppressions cumulées des deux dépôts | 61 |

Les inventaires consignent le relevé de GitHub avant le commit de publication du rapport. [Branches](github-hygiene-002/final-branches.csv) · [PR](github-hygiene-002/final-pull-requests.csv) · [Tags](github-hygiene-002/final-tags.csv) · [Journal](github-hygiene-002/journal-suppressions.csv).

## Cloud et Preview 005

[`main` Cloud](https://github.com/pierre22400/interface-scenevibe/commit/8d9a6659daa2aa8a2dec186893537dabbc1824ee) intègre la [PR 76](https://github.com/pierre22400/interface-scenevibe/pull/76). La branche `work/scenevibe-prototype-consolidation-005` pointe sur `62def256745163d4305ff0d51e715268bfaa5758`. Le plan de contrôle Vercel confirme que l’alias stable désigne toujours le [déploiement `dpl_CB3ExF2uFbMzXkELm5mdRHVuTkqr`](https://vercel.com/archc-ode/scenevibe-operator-disposable/dpl_CB3ExF2uFbMzXkELm5mdRHVuTkqr) en état READY, au même SHA. Le scope `PROTOTYPE_005_PREVIEW` est celui de la [preuve hébergée](https://github.com/pierre22400/scenevibe-tv-companion/blob/24731f9ec67354febdec03802242ad3b55ce0d66/qualification/prototype005a/evidence/hosted-005a-results.md). La vérification de clôture a utilisé les métadonnées de Vercel. Les références du projet et de l’environnement de mesure sont conservées.

## Restauration et backlog

Pour consulter TV-FIRST 008 dans un checkout distinct, récupère le tag et crée une branche locale dessus.

```bash
git fetch origin tag archive/tv-first-008-before-retirement
git switch -c restauration/tv-first-008 'archive/tv-first-008-before-retirement^{commit}'
```

Pour recréer une ancienne branche documentaire, utilise son tag du tableau et vérifie le SHA du commit avec `git rev-parse` avant tout push. Le [bundle Git Android](https://chatgpt.com/library?file_id=libfile_6f3caa2d885081919321738949e32aeb&account_id=personal) vérifié avant intégration permet une restauration indépendante. SHA-256 `a28bae6776ed70940541ead3aae3c27c2447bba9977e5e34a0837b62c59d2f03`. Un retour sur l’intégration de `main` se prépare sur une branche dédiée avec `git revert -m 1 4121259eee7fcb1f78f4164801c960ee306858db`, puis par PR. Le retour fonctionnel sur Sony utilise l’APK v47 M5 en place.

Le renvoi volontaire d’une Track et le polish TV restent au backlog.
