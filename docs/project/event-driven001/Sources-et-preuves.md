# H. Reproduction et références

## Rejouer sans appel aux applications

Les scripts n'ont besoin d'aucun compte SceneVibe. Trois miniservices écoutent uniquement sur 127.0.0.1, sur ports éphémères et avec données synthétiques. Aucun test externe, aucune charge fournisseur. Scripts et modèle documentent leurs fonctions. Les dépendances ci-dessous étaient disponibles dans l'environnement de test ; les chemins doivent être adaptés à ton installation.

```bash
python3 bench/transport.py > data/transport.json
bash bench/run-postgres.sh /chemin/vers/postgres16 /chemin/vers/pg/lib/index.js > data/postgres.json
SCENEVIBE_CHROMIUM=/chemin/vers/chrome-headless-shell python3 bench/browser-lan.py > data/browser-lan.json
python3 model.py > data/hypotheses.txt
python3 bench/test-model.py
MPLBACKEND=Agg python3 charts.py
```

Les tests économiques s'exécutent avec la bibliothèque standard. Simulations et banque de mesures dépendent de Python 3.12 et websockets 16, Chromium 131 de banc, Node 24.22.3, pg 8.23 et PostgreSQL 16.15 temporaire. matplotlib et NumPy produisent les figures ; les mesures vraies sont déjà dans data/. Les valeurs de latence varient lors d'un rejeu. Le test Chromium ne contourne aucune protection d'un navigateur utilisateur : profil jetable et origines de boucle locale. Le PostgreSQL configuré pour le banc est inutilisable hors de sa session locale et supprimé à la fin.

## Provenance Git et déploiements

- Android [9c2f42ce47881924d29809dadf4584a6906226ac](https://github.com/pierre22400/scenevibe-tv-companion/commit/9c2f42ce47881924d29809dadf4584a6906226ac), [branche de recherche](https://github.com/pierre22400/scenevibe-tv-companion/tree/work/scenevibe-event-driven-architecture-001-study/docs/project/event-driven001).
- Cloud [a374236799ff353ae5ec4d8d7d011e762a253a87](https://github.com/pierre22400/interface-scenevibe/commit/a374236799ff353ae5ec4d8d7d011e762a253a87), [branche de recherche](https://github.com/pierre22400/interface-scenevibe/tree/work/scenevibe-event-driven-architecture-001-study/docs/project/event-driven001).
- Jalons initiaux Android `3a40b1366de9dd2bbc7cedaf3247e76d1f28ebd9` et Cloud `909d5a41625e461ec575c3447f03f41f3c8a53f3` ; jalons banc Android `f286215fb5ab8890792eeb9a77e2eade9f191c30` et Cloud `c2ccac69fe8b90fe3070ee09a953ae3581b08213`, vérifiés sur leurs branches distantes. Les derniers SHA, vérifiés après sauvegarde, sont consignés dans l'archive de livraison.
- Branches de recherche seulement. Côté Cloud, désactivation de l'intégration Git pour cette branche dans apps/web/vercel.json ; règles racine conservées. Aucun dispatch de workflow de recette, aucune PR ouverte ou fusionnée. Aucun code produit Android modifié ni recompilé.

Identification Vercel relue via API de gestion en lecture seule le 30 novembre. Le code exact de l'étude Cloud n'est pas le déploiement servi par les origines historiques.

| Rôle | Déploiement READY | SHA |
|---|---|---|
| Récepteur public Sony | dpl_CxRtG6Xa6Qim3NGGicdcEZxSqyKL | e0bd2d094dc236ecfec5a5a32cff2883cc4467ae |
| Source Viewer Q2 | dpl_HvMT17uGcGMaYh4sQAjaEVRcLKbV | 6236a3ce23859331ba9edceaf6c75ab69013cbc2 |
| Studio Q2 | dpl_cHWdjaAySvPcjhoJWQCac1eCf8at | b4591b90d1430d3d5da8eaa67fa08ecab6e5f6ce |
| Référence ancienne qualification 001-D, déploiement contrôlé par ID | dpl_A3cynCTC6A4dFYjFu2WEZEFAytMF | 21f0c63dfbb47e433c853375e0cccb5f0f31cda5 |

Niveaux de preuve : résultats physiques 001-D communiqués par Pierre ; références gestion des déploiements relues ; expérimentations de l'étude en loopback ; modèle industriel paramétré ; barèmes fournisseurs révisables. Les mesures d'usage du compte et le dossier F sont fournis à Pierre directement, pas dans les branches de recherche. Les tableaux d'étude n'incluent aucun token, adresse privée, cookie, secret, contenu privé ni identifiant d'installation réel.

## Sources officielles principales

- Vercel [WebSocket GA](https://vercel.com/changelog/websocket-support-is-now-generally-available), [guide WebSocket](https://vercel.com/kb/guide/using-websocket-server-in-vercel-functions), [durées Functions](https://vercel.com/docs/functions/limitations), [CPU/mémoire/units](https://vercel.com/docs/functions/usage-and-pricing), [tarifs régionaux](https://vercel.com/docs/pricing/regional-pricing), [Flat Rate CDN](https://vercel.com/docs/pricing/flat-rate-cdn), [Spend Management](https://vercel.com/docs/spend-management).
- Cloudflare [cycle de vie DO](https://developers.cloudflare.com/durable-objects/concepts/durable-object-lifecycle/), [tarifs DO](https://developers.cloudflare.com/durable-objects/platform/pricing/), [tarifs Workers](https://developers.cloudflare.com/workers/platform/pricing/), [limites Workers](https://developers.cloudflare.com/workers/platform/limits/), [tarifs R2](https://developers.cloudflare.com/r2/pricing/).
- PostgreSQL [NOTIFY](https://www.postgresql.org/docs/current/sql-notify.html), [PgBouncer](https://www.pgbouncer.org/features.html), Neon [tarifs](https://neon.com/pricing), [Realtime](https://neon.com/blog/neon-now-has-realtime).
- Firebase [Android](https://firebase.google.com/docs/cloud-messaging/android/get-started), [priorités](https://firebase.google.com/docs/cloud-messaging/android-message-priority), [quotas](https://firebase.google.com/docs/cloud-messaging/throttling-and-quotas), [tarifs](https://firebase.google.com/pricing). AWS [tarifs IoT Core](https://aws.amazon.com/iot-core/pricing/).
- Google [Local Network Access](https://developer.chrome.com/docs/modern-web-guidance/guides/security/local-network-access), Android [NSD](https://developer.android.com/develop/connectivity/wifi/use-nsd), [WebRTC](https://webrtc.org/getting-started/peer-connections).

Les sources sont placées en fin des sections qui en dépendent. [Matrice](Matrice.md) · [Données de banc](data)
