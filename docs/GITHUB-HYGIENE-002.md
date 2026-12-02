# Consolidation GitHub 002

Inventaire initial du 2 décembre 2026. Pour chaque branche d’origine les fichiers associés donnent le SHA, la date du commit de tête, sa relation au socle et ses dépendances. Les PR historiques et ouvertes sont recensées dans le même instantané.

| Indicateur avant traitement | Valeur |
|---|---:|
| Branches | 78 |
| PR ouvertes | 31 |
| PR historiques, ouvertes incluses | 53 |
| Commits d’avance du candidat sur `main` | 173 |
| Commits de retard du candidat sur `main` | 0 |
| Branches A, B, C, D, E, F au premier relevé | 14 / 5 / 8 / 1 / 49 / 1 |
| Têtes à archiver sous leur nom historique | 14 |
| PR identifiées pour clôture après vérification | 16 |

Les références exactes et les conclusions figurent dans [l’inventaire par branche](github-hygiene-002/branches.csv), [les commits uniques](github-hygiene-002/commits-uniques.json), [le tableau des PR](github-hygiene-002/pull-requests.csv), [le plan de suppression](github-hygiene-002/plan-suppression.csv) et [l’inventaire Actions](github-hygiene-002/actions.json). Les écarts Git sont calculés par rapport au candidat 005-A. La branche d’origine est indiquée quand une PR permet de l’inférer. Le point de divergence Git reste dans une colonne distincte.

A désigne une branche dont les commits appartiennent déjà au candidat. B désigne une qualification historique. C correspond à un travail divergent destiné à l’archive. D signale un chantier à préserver. E désigne une dépendance technique. F préserve un travail explicitement refusé. Un commit intégré reste conservé si un système dépend encore du nom de la branche.

## Bilan après clôture des PR

| Indicateur | Départ | Après |
|---|---:|---:|
| Branches distantes | 78 | 82 |
| PR ouvertes | 31 | 15 |
| PR clôturées par cette campagne | 0 | 16 |
| Tags historiques sur des têtes de branches | 0 | 14 |
| Tags de sauvegarde des trois références de départ | 0 | 3 |
| Releases publiées | 0 | 4 |
| Branches supprimées | 0 | 0 |
| Commits historiques perdus | 0 | 0 |

La branche `main` est toujours à `c8778c8789523920358397c980a2b5b0eab995de`. Toutes les têtes d’origine restent accessibles avec leur SHA initial. Les 4 références nouvelles servent à l’archivage, à l’ancrage des sources signées ou à la préparation. [Références relues](github-hygiene-002/references-apres.csv)

Les archives ont été vérifiées sur GitHub comme tags annotés résolus sur leur commit attendu. [Contrôle des tags](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46965484708) · [Registre des archives](github-hygiene-002/archives.csv)

Les catégories finales A, B, C, D, E et F comptent respectivement 14, 5, 8, 1, 49, 1 branches d’origine. L’analyse couvre 86 versions de 53 fichiers workflows sur les 78 têtes d’origine. L’inventaire Actions inclut 54 workflows enregistrés et 212 artefacts encore disponibles au moment de la collecte.

Les PR [\#28](https://github.com/pierre22400/scenevibe-tv-companion/pull/28), [\#34](https://github.com/pierre22400/scenevibe-tv-companion/pull/34), [\#35](https://github.com/pierre22400/scenevibe-tv-companion/pull/35), [\#40](https://github.com/pierre22400/scenevibe-tv-companion/pull/40), [\#41](https://github.com/pierre22400/scenevibe-tv-companion/pull/41), [\#43](https://github.com/pierre22400/scenevibe-tv-companion/pull/43), [\#45](https://github.com/pierre22400/scenevibe-tv-companion/pull/45), [\#47](https://github.com/pierre22400/scenevibe-tv-companion/pull/47), [\#48](https://github.com/pierre22400/scenevibe-tv-companion/pull/48), [\#49](https://github.com/pierre22400/scenevibe-tv-companion/pull/49), [\#50](https://github.com/pierre22400/scenevibe-tv-companion/pull/50), [\#51](https://github.com/pierre22400/scenevibe-tv-companion/pull/51), [\#52](https://github.com/pierre22400/scenevibe-tv-companion/pull/52), [\#53](https://github.com/pierre22400/scenevibe-tv-companion/pull/53), [\#54](https://github.com/pierre22400/scenevibe-tv-companion/pull/54), [\#55](https://github.com/pierre22400/scenevibe-tv-companion/pull/55) ont été closes individuellement. Les commits et les raisons de clôture sont dans le [journal](github-hygiene-002/journal-clotures.csv). GitHub n’a enregistré aucune fusion sur ces clôtures.

Les 21 propositions de suppression figurent avec leur SHA attendu et leur archive dans [la liste soumise à accord](github-hygiene-002/branches-proposees.csv). Le [plan exhaustif](github-hygiene-002/plan-suppression.csv) couvre également les branches conservées. Le statut des PR et les dépendances CI explicites ont été relus avant constitution de cette liste. Obtenir un accord groupé de Pierre sur la liste proposée, puis revérifier l’état distant, les PR et les dépendances avant suppression. [Journal des suppressions](github-hygiene-002/journal-suppressions.csv)

L’alias Preview 005 reste associé au déploiement `dpl_CB3ExF2uFbMzXkELm5mdRHVuTkqr`. Le point de contrôle a renvoyé HTTP 200, scope `PROTOTYPE_005_PREVIEW` et commit `62def256745163d4305ff0d51e715268bfaa5758` après les opérations. Le relevé Vercel n’a trouvé aucun déploiement sur la branche d’archive Cloud.

## Sources et intégration

`main` part de `c8778c8789523920358397c980a2b5b0eab995de`. Le candidat `e6ae7f08949e9c67aee8551ba14a9548a8d9649f` en descend directement. L’arbre du candidat diffère de `41d3f54a7f5a8340afe8ae6310f5d31edcab2828` uniquement par le rapport de livraison. Les fichiers Java/XML, Manifestes, profils, scripts Gradle, de qualification et de signature correspondent à la référence M5. La branche `work/scenevibe-github-hygiene-002` conserve le candidat et les registres.

La préparation maintient `main` à sa référence initiale jusqu’à la fin de la recette physique v46. Le contrôle final doit revalider les SHA, l’ascendance, les workflows et la Preview. Présenter l’intégration par PR GitHub, préserver tous les commits par fast-forward lorsque les règles le permettent et garder les SHA vérifiés. Les profils M5 produisent une candidate et un repli. La v44 reste la dernière version stable publiée.

## Contrôles conservés

Les 1 498 tests JVM, le test historiquement ignoré, les trois essais natifs et les six essais hébergés sont réutilisables parce que les sources exécutables sont identiques. Les APK M5 sont conservées à l’octet près, avec package, versions, permissions et certificat vérifiés. Les résultats Sony restent ceux déclarés par le propriétaire. Voir les [preuves et le protocole Sony](RELEASES-AND-QUALIFICATION.md).

## Archives et restauration

Les tags `archive/main-before-hygiene002-20261202`, `archive/consolidation005-before-hygiene002-20261202` et `archive/consolidation005a-before-hygiene002-20261202` ancrent les trois références de départ. Le [run de sauvegarde](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46961462848) complète ces références. Le bundle a été restauré dans un miroir distinct et comparé à chaque référence initiale. Aucun fichier Git LFS n’a été relevé dans ce résultat.

| Sauvegarde | SHA-256 |
|---|---|
| `scenevibe-tv-companion-pre-hygiene002.bundle` | `a28bae6776ed70940541ead3aae3c27c2447bba9977e5e34a0837b62c59d2f03` |

La copie propriétaire du bundle Android est conservée en dehors du dépôt. Les versions signées sont dans les [Releases du Companion](https://github.com/pierre22400/scenevibe-tv-companion/releases).

Pour contrôler et restaurer le bundle en local, travailler dans un répertoire neuf et substituer le nom du bundle au chemin indiqué.

```bash
git bundle verify /chemin/vers/sauvegarde.bundle
git clone --mirror /chemin/vers/sauvegarde.bundle scenevibe-restored.git
git -C scenevibe-restored.git fsck --full
git -C scenevibe-restored.git for-each-ref refs/heads
```

Pour recréer une seule branche sous un nom nouveau de restauration à partir d’un tag, récupérer le tag dans une copie de travail et comparer le SHA au CSV. Puis exécuter `git branch <nom-de-restauration> '<tag>^{commit}'`. Garder la référence historique archivée.

## Travaux graphiques

La branche `kiro/scenevibe-multiplatform-product-ux-002` et les références Banner et UI techniques demeurent. La base qualifiée conserve `scenevibe_colors.xml`, `scenevibe_dimens.xml`, `scenevibe_styles.xml`, `TvShellController.java` et les ressources graphiques. La future campagne TV suit le polish PC. L’inventaire GitHub ne permet pas de confirmer des maquettes Figma non reliées à Git ni des modifications locales non poussées sur le poste de Pierre.

## Protection et méthode de travail

Au début de la campagne, `main` n’avait pas de protection active. Le dépôt public permet les protections GitHub. La règle `SceneVibe Companion main` est préparée sur la branche par défaut, actuellement `main`. Elle exige une PR avec zéro revue obligatoire et bloque la suppression et le force push. Le contrôle automatique d’approbation a bloqué sa création avant enregistrement, car cette règle persistante refuse les mises à jour directes. GitHub a renvoyé zéro ruleset actif après le contrôle. Obtenir l’autorisation explicite de Pierre avant activation. Vérifier la CI pertinente lors de la promotion. Un statut CI absent sur cet ancien `main` empêcherait la première intégration s’il était rendu obligatoire immédiatement. Conserver une branche de travail par campagne. À sa fin, qualifier, livrer, documenter, intégrer, archiver et clore. Demander un accord groupé avant toute suppression proposée dans le cadre de cette campagne.
