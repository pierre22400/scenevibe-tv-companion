# HYGIENE 002 — Clôture finale Android

**3 décembre 2026. Release v46 promue. Intégration de `main` suspendue par un écart CI sur le profil historique TV-FIRST 008.**

La [v46 M5 recommandée](https://github.com/pierre22400/scenevibe-tv-companion/releases/latest) utilise l’APK d’origine, SHA-256 `ca2ef54f1ebc0ad2758ff1153df3f32147be26c10d7718a5a5d584a5f0cd260f`. Le [run de promotion](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47024504017) a vérifié l’APK, ses métadonnées et le maintien du tag sur `41d3f54a7f5a8340afe8ae6310f5d31edcab2828`. La [v47 M5](https://github.com/pierre22400/scenevibe-tv-companion/releases/tag/v47-m5-rollback) conserve le profil de repli v44. Les Releases v44 et v45 sont pérennes.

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

## Fusion Android

La [PR 56](https://github.com/pierre22400/scenevibe-tv-companion/pull/56) prépare l’intégration à partir du candidat `e6ae7f08949e9c67aee8551ba14a9548a8d9649f`. `main` est à `c8778c8789523920358397c980a2b5b0eab995de`. La protection [SceneVibe Companion main](https://github.com/pierre22400/scenevibe-tv-companion/settings/rules/28605348) impose toujours une PR.

Deux assertions Python omettaient `ACCESS_NETWORK_STATE`. Les manifests des sources v44 et v46 déclarent déjà exactement la même liste de permissions. La vérification locale des quinze tests Python a réussi après alignement. La CI historique de la variante TV-FIRST 008 a ensuite montré le même écart de liste. L’assertion du profil recompilé compare toujours la liste complète. [Premier contrôle historique](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47024813295)

Sur le nouvel essai, le test détecte sur SDK 31 et 35 un service activé dans le profil recompilé. Le manifeste commun déclare `PublicCompanionService`. Le manifeste de variante désactive `OverlayService` et `MediaSessionAccessService`, et ne désactive pas `PublicCompanionService`. La CI exige que tous les services de ce profil soient désactivés. Le correctif de ce profil implique un choix sur le manifeste exécutable. L’intégration demeure en brouillon. [Écart sur le profil historique](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47025450930)

La revue d’identité vers la v46 ne montre que de la documentation et les deux fichiers de tests ajustés. La première CI suffisamment complète confirme que les tests d’installation, le smoke API 35, le test différentiel média et le build Android ont déjà passé sur la tête précédente, sans différence dans les sources de l’application. Les preuves de qualification TV API 31 et M5, en particulier le comportement de la v46 livrée, restent les références. [Qualification native](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46856681567) · [Qualification hébergée](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366) · [Livraison M5](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46910046079)

## Archivage

Le [tag de la PR 46](https://github.com/pierre22400/scenevibe-tv-companion/tree/archive/hygiene002/closure/android-pr46) ancre les documents de qualification HTTPS v33. La restauration du [bundle Git Android](https://chatgpt.com/library?file_id=libfile_6f3caa2d885081919321738949e32aeb&account_id=personal) a de nouveau réussi, avec `git fsck --full --no-dangling`. SHA-256 `a28bae6776ed70940541ead3aae3c27c2447bba9977e5e34a0837b62c59d2f03`. La branche actuelle et les anciennes versions s’appuient sur les sauvegardes et tags déjà vérifiés. [Journaux et procédure de restauration](https://github.com/pierre22400/scenevibe-tv-companion/blob/f54981f4789f43c228d04c8fdbfbed9097df94c3/docs/GITHUB-HYGIENE-002.md#archives-et-restauration)

## Suivi

La décision de promotion fonctionnelle Sony, la possibilité de renvoyer une Track et le polish TV sont documentés dans la [branche d’intégration de la PR 56](https://github.com/pierre22400/scenevibe-tv-companion/pull/56). Les opérations Cloud sont suivies dans le [dossier final Cloud](https://github.com/pierre22400/interface-scenevibe/blob/work/scenevibe-github-hygiene-002-archives/docs/HYGIENE-002-FINAL.md).

Le nouvel essai du build et de la suite JVM a rencontré 67 erreurs de téléchargement Robolectric. Les 67 rapports XML indiquent un HTTP 429 Maven. Le précédent passage Android debug reste le résultat de compilation et de validation sur le même arbre applicatif. Le contrôle distinct sur les services TV-FIRST 008 reste bloquant. [Relance CI](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47025450907)

## Bilan chiffré

| Indicateur | Départ | Après première phase | Relevé du 3 décembre |
|---|---:|---:|---:|
| Branches Android | 78 | 61 | 61 |
| Branches Cloud | 102 | 69 | 65 |
| Total | 180 | 130 | 126 |
| PR ouvertes Android | 31 | 15 | 16 |
| PR ouvertes Cloud | 21 | 13 | 2 |
| Releases | 0 | 5 | 5 |
| Branches supprimées | 0 | 55 | 59 |
| Commits historiques perdus | 0 | 0 | 0 |

Le relevé des SHA est antérieur à la publication de ce bilan sur les branches d’archives. Les nouveaux enregistrements versionnés détaillent les statuts finaux.

[Branches conservées](github-hygiene-002/final-branches.csv) · [Décisions sur les PR historiques](github-hygiene-002/final-pull-requests.csv) · [Tags vérifiés](github-hygiene-002/final-tags.csv) · [Journaux des suppressions](github-hygiene-002/journal-suppressions.csv)
