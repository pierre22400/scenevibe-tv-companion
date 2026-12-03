# SceneVibe 004-D · Configuration de la Preview

## État vérifié le 30 novembre 2026

Le projet existant **scenevibe-operator-disposable** de l’espace **archc-ode** est relié au dépôt **pierre22400/interface-scenevibe**. Les réglages **SCENEVIBE_004C_INBOX = pilot** et **SCENEVIBE_004C_PUBLIC_INBOX_HOURS = 24** sont enregistrés pour **Preview**, sur la seule branche **work/scenevibe-event-driven-architecture-004**. Le répertoire apps/autonomous-qualification et la commande de build de ce projet sont enregistrés, avec accès aux dépendances du monorepo. L’autorité d’envoi, le déploiement 004-D et l’APK M5 restent à qualifier.

- Cloud · 6a1e18e0c494e4c5230f65088cf95c4bd3c04de6
- Android · f14d7d05f0d0563767c1053d7e0ec481377e89ef
- Vercel · prj_YHwNQRpk4mQF7AyO6hOaok7VXdZj

## Dépôt propriétaire du secret Vercel

1. Dans **archc-ode → scenevibe-operator-disposable → Settings → Environment Variables**, choisis **Add Variable**.
2. Nomme la variable **SCENEVIBE_004_AUTHORITY_SOURCES**. Sélectionne **Secret**, **Preview** et la branche **work/scenevibe-event-driven-architecture-004**.
3. Dépose la valeur JSON directement dans Vercel. Elle contient trois objets nommés **viewer**, **historical** et **studio**. Toutes les valeurs de champs sont des chaînes. Utilise les valeurs originales des autorités de qualification issues de ton coffre. Les valeurs Secret existantes sont illisibles dans les projets Vercel. Ne les dépose ni dans GitHub, ni dans la conversation, ni dans des journaux.
4. Signale seulement que le secret est enregistré. La préparation, le déploiement de la Preview et la vérification des preuves se poursuivent ensuite sur le même mandat.

| Objet | Réglages d’identité (valeurs non secrètes) | Valeurs originales à fournir depuis le coffre |
|---|---|---|
| viewer | VERCEL=1, VERCEL_ENV=preview, VERCEL_PROJECT_ID=prj_NWywaKmj71Y1Hb3RHCfZimykqryx, VERCEL_GIT_REPO_OWNER=pierre22400, VERCEL_GIT_REPO_SLUG=interface-scenevibe, VERCEL_GIT_COMMIT_REF=work/scenevibe-public-viewer-e2e-001, SCENEVIBE_AUTONOMOUS_HOSTED=SYNTHETIC_001D | SCENEVIBE_AUTONOMOUS_DATABASE_URL, SCENEVIBE_AUTONOMOUS_PEPPER_HEX, SCENEVIBE_AUTONOMOUS_OPERATOR_KEY, SCENEVIBE_AUTONOMOUS_S3_ACCESS_KEY_ID, SCENEVIBE_AUTONOMOUS_S3_SECRET_ACCESS_KEY |
| historical | VERCEL=1, VERCEL_ENV=preview, VERCEL_PROJECT_ID=prj_dYcZN7J5JEoAIKUxei9SowiNuNIr, VERCEL_GIT_COMMIT_REF=work/scenevibe-public-viewer-historical-authority, SCENEVIBE_AUTONOMOUS_HOSTED=SYNTHETIC_001D, SCENEVIBE_001C_PREVIEW_SCOPE=prj_dYcZN7J5JEoAIKUxei9SowiNuNIr:work/scenevibe-public-viewer-historical-authority, VERCEL_URL=scenevibe-viewer001c-isolated-oly58kzpa-archc-ode.vercel.app | SCENEVIBE_001C_DATABASE_URL, SCENEVIBE_001C_PEPPER_HEX, SCENEVIBE_001C_OPERATOR_KEY, SCENEVIBE_001C_S3_ACCESS_KEY_ID, SCENEVIBE_001C_S3_SECRET_ACCESS_KEY, SCENEVIBE_001C_AUTH_DATABASE_URL, SCENEVIBE_001C_AUTH_SECRET, SCENEVIBE_001C_TVFIRST_DATABASE_URL, SCENEVIBE_001C_TVFIRST_OWNER_KEY, SCENEVIBE_001C_TVFIRST_DEVICE_KEY |
| studio | VERCEL=1, VERCEL_ENV=preview, VERCEL_PROJECT_ID=prj_TiY7amYNBD0uzKoEXT0ih8UnRuer, VERCEL_GIT_REPO_OWNER=pierre22400, VERCEL_GIT_REPO_SLUG=interface-scenevibe, VERCEL_GIT_COMMIT_REF=work/scenevibe-product-consolidation-001, VERCEL_BRANCH_URL=scenevibe-product-consolidation001q2-studi-git-5fd51d-archc-ode.vercel.app, SCENEVIBE_Q2_ORIGIN=https://scenevibe-product-consolidation001q2-studi-git-5fd51d-archc-ode.vercel.app, SCENEVIBE_AUTONOMOUS_HOSTED=PRODUCT_CONSOLIDATION_001Q2 | SCENEVIBE_Q2_DATABASE_URL, SCENEVIBE_Q2_PEPPER_HEX, SCENEVIBE_Q2_OPERATOR_KEY, SCENEVIBE_Q2_S3_ACCESS_KEY_ID, SCENEVIBE_Q2_S3_SECRET_ACCESS_KEY |

La table décrit les clés lues par les commits 004-C. Les métadonnées imbriquées identifient les sources légitimes. Dans le déploiement lui-même, les métadonnées Vercel de la branche et du projet doivent provenir du déploiement Git.

## Prévalidation Android et signature

La v43 historique a été retéléchargée. Le SHA-256 et le certificat M5 correspondent à la référence. La compilation locale à partir du commit Android 004-C confirme le package com.scenevibe.tvcompanionpoc, le VersionCode 44, le nom de version attendu et l’absence du flag debuggable. La compilation utilise une passerelle de fixture.

La seule différence entre les listes de permissions est ACCESS_NETWORK_STATE, déjà déclarée dans les sources 004-C. Android la classe comme permission normale accordée à l’installation, sans intervention utilisateur. [Documentation Android](https://developer.android.com/develop/connectivity/network-ops/connecting)

Le rapprochement compare chaque nom de cas et son résultat. La suite actuelle conserve les 1 473 succès Android v43 et l’ancien cas ignoré, puis ajoute 19 succès. Elle conserve les 1 489 succès Android 004-B et ajoute trois succès. Les 77 cas Web 004-B sont présents parmi les 140 succès Web actuels. Aucun statut ni inventaire ancien n’a changé. Les quatre essais Cloud sur banc ont également réussi. [Inventaire](test-inventory.json)

Le workflow de signature réutilise le certificat et les contrôles historiques. Il n’est déclenché que par l’ajout d’une preuve E2E hébergée complète sur la branche de qualification. Le chemin de preuve est volontairement absent tant que l’E2E n’est pas observé.

## Après configuration

- Déployer le commit Cloud indiqué sur cette branche à partir de **apps/autonomous-qualification**, avec **pnpm install --frozen-lockfile** et **pnpm --filter @scenevibe/autonomous-qualification build**. Inclure les fichiers du monorepo hors de la racine d’application. Utiliser uniquement la Preview isolée.
- Vérifier les migrations et droits SQL du journal de la Preview sur les bases isolées déjà prévues. La restauration hors ligne ne dépend d’aucune validation périodique.
- Exécuter un clic depuis chaque navigateur déjà associé au même environnement de qualification, puis QR et Studio. Vérifier la réception des envois pendant la veille, le réveil silencieux, la lecture groupée, le choix explicite, l’acquisition, le reçu réel et la restitution après coupure et hors ligne.
- Les cookies PC et smartphone restent liés à leur hôte. Si aucune session déjà associée n’existe sur l’origine de qualification, ce cas reste bloqué. Les origines opérationnelles v43 et leurs cookies doivent être préservés.
- Seul un E2E hébergé réussi autorise la signature M5. La référence M5 v43 est l’artefact 15329190837 du run 46308225396, disponible jusqu’au 29 décembre 2026 à 21 h 48, heure de Paris. Les relevés 004-B restent indépendants de cette décision.

[Réglages Git vérifiés](https://vercel.com/archc-ode/scenevibe-operator-disposable/settings/git) · [Recette Sony 004-C](../event-driven004c/Recette-Sony.md) · [Référence M5 v43](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46308225396/artifacts/15329190837)
