# Consolidation GitHub 002

Inventaire initial du 2 décembre 2026. Pour chaque branche d’origine les fichiers associés donnent le SHA, la date du commit de tête, sa relation au socle et ses dépendances. Les PR historiques et ouvertes sont recensées dans le même instantané.

| Indicateur avant traitement | Valeur |
|---|---:|
| Branches | 78 |
| PR ouvertes | 31 |
| PR historiques, ouvertes incluses | 53 |
| Commits d’avance du candidat sur `main` | 173 |
| Commits de retard du candidat sur `main` | 0 |
| Branches A, B, C, D, E, F | 14 / 5 / 8 / 1 / 49 / 1 |
| Têtes à archiver sous leur nom historique | 14 |
| PR identifiées pour clôture après vérification | 16 |

Les références exactes et les conclusions figurent dans [l’inventaire par branche](github-hygiene-002/branches.csv), [les commits uniques](github-hygiene-002/commits-uniques.json), [le tableau des PR](github-hygiene-002/pull-requests.csv), [le plan de suppression](github-hygiene-002/plan-suppression.csv) et [l’inventaire Actions](github-hygiene-002/actions.json). Les écarts Git sont calculés par rapport au candidat 005-A. La branche d’origine est indiquée quand une PR permet de l’inférer. Le point de divergence Git reste dans une colonne distincte.

A désigne une branche dont les commits appartiennent déjà au candidat. B désigne une qualification historique. C correspond à un travail divergent destiné à l’archive. D signale un chantier à préserver. E désigne une dépendance technique. F préserve un travail explicitement refusé. Un commit intégré reste conservé si un système dépend encore du nom de la branche.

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

Au début de la campagne, `main` n’avait pas de protection active. Le dépôt public permet les protections GitHub. Les objectifs sont une PR, un contrôle CI pertinent et l’interdiction du force push et de la suppression, sans second approbateur obligatoire. Conserver une branche de travail par campagne. À sa fin, qualifier, livrer, documenter, intégrer, archiver et clore. Demander un accord groupé avant toute suppression proposée dans le cadre de cette campagne.
