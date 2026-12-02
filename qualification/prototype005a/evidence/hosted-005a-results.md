# SceneVibe 005-A · Qualification hébergée de la v46

**2 décembre 2026 · Preview 005 et émulateur Android TV API 31**

Le Studio propriétaire et le Viewer ont associé le même émulateur. La Track publique « Qualification 005 · TXT et AUDIO » a été envoyée depuis le PC. Le Viewer a confirmé l’envoi à 15 h 58. Le lien court QR, ouvert dans ce navigateur associé, a retrouvé la même destination et l’état « Téléchargement vérifié · préparation des commentaires ». Le bouton d’envoi est resté indisponible pendant le traitement de la même commande. [Fiche publique](https://scenevibe-operator-disposable-git-work-scenevi-799196-archc-ode.vercel.app/track/track-01d8ea390eb54311ef6e98f2cd483add40e6dad4) · [Lien court QR](https://scenevibe-operator-disposable-git-work-scenevi-799196-archc-ode.vercel.app/t/track-01d8ea390eb54311ef6e98f2cd483add40e6dad4)

La demande privée de la révision 2 de « Q2-D — Test Cloud privé 001 » a ciblé l’émulateur ajouté lors de cette session. Après actualisation explicite, le Studio a affiché « Cache TV confirmé » pour la demande du 2 décembre à 15 h 58 min 41 s, heure de Paris. Les marqueurs Android confirment les reçus liés aux commandes Viewer et Studio. [Run hébergé](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366) · [Archive vérifiée](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366/artifacts/15618444396)

| Référence | Valeur |
|---|---|
| Android hébergé | [`2cfa6a2bddc9d76fde151b628d878bc0cf11b6b0`](https://github.com/pierre22400/scenevibe-tv-companion/commit/2cfa6a2bddc9d76fde151b628d878bc0cf11b6b0) |
| Android natif | [`b2136f339d1a2061d6f9173d08708dc8c9af4001`](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46856681567) |
| Cloud réellement servi | [`62def256745163d4305ff0d51e715268bfaa5758`](https://github.com/pierre22400/interface-scenevibe/commit/62def256745163d4305ff0d51e715268bfaa5758) |
| Déploiement et clone | [`dpl_CB3ExF2uFbMzXkELm5mdRHVuTkqr`](https://vercel.com/archc-ode/scenevibe-operator-disposable/dpl_CB3ExF2uFbMzXkELm5mdRHVuTkqr) · `br-polished-sound-bahrpcri` |
| Origine 005 | [Contrôle HTTPS](https://scenevibe-operator-disposable-git-work-scenevi-799196-archc-ode.vercel.app/api/qualification/autonomous/studio-build) |

Les deux commits Android diffèrent uniquement par l’archivage des preuves natives et les deux fichiers de déclenchement du banc. Les 1 498 tests JVM et les trois essais instrumentés natifs demeurent applicables. [Comparaison des commits](https://github.com/pierre22400/scenevibe-tv-companion/compare/b2136f339d1a2061d6f9173d08708dc8c9af4001...2cfa6a2bddc9d76fde151b628d878bc0cf11b6b0) · [Archive native](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46856681567/artifacts/15592430569)

## Marqueurs recueillis

| Essai | Résultat dans l’artefact |
|---|---|
| Studio | `SV005_HOSTED_STUDIO_ASSOCIATION` |
| Viewer | Création du code associé à la même installation, puis reçu `scope=VIEWER` |
| Réveil associé | `SV005_HOSTED_ASSOCIATED_WAKE uid_tx_delta=0` |
| Réception publique | `SV005_HOSTED_ANDROID_RECEIPT scope=VIEWER` et `SV005_HOSTED_NETWORK_RECOVERY` |
| Réception privée | `SV005_HOSTED_ANDROID_RECEIPT scope=STUDIO` puis `SV005_HOSTED_RENDER scope=STUDIO txt=2 audio=1` |
| Redémarrage hors ligne | `SV005_HOSTED_RENDER scope=PUBLIC_OFFLINE txt=1 audio=1` et `SV005_HOSTED_OFFLINE_RESTART uid_tx_delta=0` |

Les six journaux se terminent par `OK (1 test)`. L’archive GitHub a été vérifiée contre son SHA-256 `7edc6a297a6085b14e6f5ebb7ab20d9811b22a290e12d13c47bbd1b36b0b8871`. Elle expire le 1er janvier 2027 à 16 h 00, heure de Paris. [Archive d’origine](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366/artifacts/15618444396)

## Contrôles de livraison

| Contrôle | Portée et preuve |
|---|---|
| `publicPc` | Association puis envoi effectifs depuis la fiche publique du PC. Reçu Android de la commande Viewer. [Run hébergé](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366/artifacts/15618444396) |
| `publicMobile` | Compatibilité navigateur mobile acquise sur la Preview qui sert le même code. Fiche, lien court, récupération du choix obsolète et formulaire vérifiés. Le nouvel envoi hébergé est celui du Viewer PC. [Relevé PC et mobile](https://github.com/pierre22400/interface-scenevibe/blob/8c59bf338e7dc2a83d1677a0ff5de560f1b33aeb/infra/event-driven004/prototype005a-evidence/viewer-smoke.json) |
| `qr` | Le lien court réel retrouve l’émulateur associé et la commande vérifiée en cours. Le contrôle utilise la commande PC déjà engagée pour cette même révision. [Relevé navigateur](https://github.com/pierre22400/interface-scenevibe/blob/8c59bf338e7dc2a83d1677a0ff5de560f1b33aeb/infra/event-driven004/prototype005a-evidence/viewer-smoke.json) · [Reçu hébergé](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366/artifacts/15618444396) |
| `studio` | Association avec le compte propriétaire via OAuth et confirmation native de l’émulateur. [Run hébergé](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366/artifacts/15618444396) |
| `private` | Révision distribuable, envoi Studio vers l’émulateur et reçu confirmé. Deux TEXT et un AUDIO restitués dans le banc. [Run hébergé](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366/artifacts/15618444396) |
| `privateDenied` | HTTP 401 sur la surface privée sans session. Les contrats PostgreSQL vérifient l’isolation du cookie Viewer et l’expiration du droit privé. [Rapport Cloud](https://github.com/pierre22400/interface-scenevibe/blob/8c59bf338e7dc2a83d1677a0ff5de560f1b33aeb/infra/event-driven004/PROTOTYPE-005A-RESULTS.md) · [Contrat 005](https://github.com/pierre22400/interface-scenevibe/blob/62def256745163d4305ff0d51e715268bfaa5758/infra/event-driven004/prototype005.test.ts) |
| `androidReceipt` | Reçus natifs des commandes publique et privée. L’instrumentation rapproche chaque reçu de la commande ou de l’intention sélectionnée. [Run hébergé](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366/artifacts/15618444396) |
| `offlinePlayback` | En mode avion après redémarrage, la v46 rejoue le TEXT et l’AUDIO de la Track publique acquise. Zéro octet émis par l’UID pendant le rendu. [Run hébergé](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366/artifacts/15618444396) |
| `explicitSelection` | Le transfert sans choix est refusé dans le contrat. Le banc hébergé constate l’absence d’activation avant le choix et la réception après sélection. [Contrat 005](https://github.com/pierre22400/interface-scenevibe/blob/62def256745163d4305ff0d51e715268bfaa5758/infra/event-driven004/prototype005.test.ts) · [Run hébergé](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366/artifacts/15618444396) |
| `networkRecovery` | Coupure et reprise réseau, puis reçu public authentique. [Run hébergé](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366/artifacts/15618444396) |
| `wake` | Réveil depuis le lanceur d’un émulateur associé, avec zéro octet émis par l’UID sur la fenêtre mesurée. [Run hébergé](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366/artifacts/15618444396) |
| `groupedOpen` | Lecture groupée testée dans les contrats et utilisée à l’ouverture volontaire lors de la réception des deux commandes hébergées. [Contrat 005](https://github.com/pierre22400/interface-scenevibe/blob/62def256745163d4305ff0d51e715268bfaa5758/infra/event-driven004/prototype005.test.ts) · [Run hébergé](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366/artifacts/15618444396) |
| `inbox24h` | Échéance exacte de 24 h contrôlée en PostgreSQL à horloge contrôlée. [Contrat 005](https://github.com/pierre22400/interface-scenevibe/blob/62def256745163d4305ff0d51e715268bfaa5758/infra/event-driven004/prototype005.test.ts) |
| `privateContinuity` | Les deux parcours partagent l’installation. Le droit privé reste utilisable après l’association et l’envoi Viewer. Son échéance distincte est vérifiée dans le contrat Cloud. [Contrat 005](https://github.com/pierre22400/interface-scenevibe/blob/62def256745163d4305ff0d51e715268bfaa5758/infra/event-driven004/prototype005.test.ts) · [Run hébergé](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46907965366/artifacts/15618444396) |
| `progress` | Comptage d’octets, passage à la vérification et gestion de l’échec couverts par les tests natifs. Barre visible à taille indéterminée sur AVD. [Archive native](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46856681567/artifacts/15592430569) · [Capture](https://github.com/pierre22400/scenevibe-tv-companion/blob/b96acbd55bc82372518bd2e459b14f444ee9b99f/qualification/prototype005a/evidence/android-tv-bibliotheque-progression-fixture.png) |
| `reselect` | Nouveau choix natif en v46 après veille injectée, avec zéro octet émis dans la fenêtre. [Marqueurs v46](https://github.com/pierre22400/scenevibe-tv-companion/blob/b96acbd55bc82372518bd2e459b14f444ee9b99f/qualification/prototype005a/evidence/android-46.log) |
| `deactivation` | Le test natif attend l’arrêt effectif et un titre de désactivation renseigné. La Bibliothèque rend ce titre dans « Track désactivée ». [Archive native](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46856681567/artifacts/15592430569) · [Test et assertions](https://github.com/pierre22400/scenevibe-tv-companion/blob/b2136f339d1a2061d6f9173d08708dc8c9af4001/app/src/androidTest/java/com/scenevibe/tvcompanionpoc/Prototype005aAndroidTest.java#L106-L110) |
| `cacheAndPairing` | Le même émulateur conserve le reçu public, le cache et sa génération d’association v44 → v46 → v47 dans le banc natif. [Archive native](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46856681567/artifacts/15592430569) |
| `regressionInventory` | 1 493 cas précédemment réussis sont conservés, 5 nouveaux cas réussissent et le seul cas ignoré est historique. [Inventaire](https://github.com/pierre22400/scenevibe-tv-companion/blob/b96acbd55bc82372518bd2e459b14f444ee9b99f/qualification/prototype005a/unit-inventory.json) |
| `rollback` | La v47 au profil v44 s’installe en place au-dessus de la v46 sur AVD et conserve la génération et le cache. [Marqueurs v47](https://github.com/pierre22400/scenevibe-tv-companion/blob/b96acbd55bc82372518bd2e459b14f444ee9b99f/qualification/prototype005a/evidence/android-47.log) |

La recette physique v46 sur Sony vérifiera les gestes Prime Video, le parcours smartphone et la mesure du réveil avec contrôle positif. La mesure Sony v44 garde sa réserve sur la fraîcheur des statistiques Android. [Recette Sony](https://github.com/pierre22400/scenevibe-tv-companion/blob/b96acbd55bc82372518bd2e459b14f444ee9b99f/qualification/prototype005a/README.md) · [Réserve métrologique](https://github.com/pierre22400/interface-scenevibe/blob/8c59bf338e7dc2a83d1677a0ff5de560f1b33aeb/infra/event-driven004/PROTOTYPE-005A-RESULTS.md)
