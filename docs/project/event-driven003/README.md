# Banc Android — acquisition locale 003

Le mode `scenevibePublicAcquisition003` est désactivé par défaut. Les sorties de cette campagne sont des rapports JVM. La Sony reste sur sa référence v43 signée M5.

| Inventaire Gradle | Suites | Cas | Succès | Ignorés | Échecs |
|---|---:|---:|---:|---:|---:|
| 002, Debug | 124 | 1 444 | 1 443 | 1 | 0 |
| 003, Debug expérimental | 125 | 1 452 | 1 451 | 1 | 0 |
| 003, Debug par défaut | 125 | 1 452 | 1 451 | 1 | 0 |
| v43 signée, `tvux002` | 127 | 1 474 | 1 473 | 1 | 0 |
| 003, `tvux002` et profil v43 | 129 | 1 487 | 1 486 | 1 | 0 |

Le script compare les paires `(classe, méthode)` et leur statut. Les 1 444 cas Debug 002 et les 1 474 cas JVM de la v43 sont présents avec le même statut dans leur variante 003 respective. Debug ajoute sept cas sur l'acquisition et un cas sur l'absence de rattrapage au démarrage de la lecture locale seule. La comparaison directe de `tvux002` avec l'artefact CI v43 trouve treize ajouts, dont trois vérifications de migration du cache reprises depuis 001D et trois vérifications de l'ordonnanceur. Les rapports sont identifiés par leur tâche Gradle et comparés indépendamment.

`tvux002` découvre 53 cas absents de Debug, issus notamment de MUTE, du recalage, de l'association et des panneaux TV. Debug possède 18 cas propres sur ses vues et son service par défaut, exécutés dans sa propre suite. Les autres build types et leurs source sets (`adsync001`, `observation`, `release`, `studiomultimedia001`, `tvfirst008`, `tvfirst009`, `tvfirst009sony`, `tvux001`) et les tests instrumentés `androidTest` sont hors de ces deux tâches. Le cas ignoré commun reste `M1CloudInteropTest.originalColumboProjectionIsInstallable`. [Comparaison Debug](inventaire-debug.json) · [Comparaison des variantes](inventaire-tvux002.json) · [Comparaison v43 avec 003 TV](inventaire-v43-tvux002.json)

Le banc Robolectric recrée l'instance et les métadonnées du cache après perte d'identité et simule la dépublication et l'absence de Cloud. Il lit le manifeste TXT/AUDIO et exerce de vrais octets et empreintes locales. Le décodeur natif et le magasin chiffré Android sont injectés sur ce banc. Le MUTE et le recalage disposent des suites historiques `tvux002`. Le rendu natif hors réseau, l'amorçage Android avec AndroidKeyStore, le redémarrage physique, le D-pad et le changement de session MEDIA nécessitent la recette instrumentée.

La référence v43 provient du run `46308225396`, commit `a189671a0b7ec2edac6c9cbfc782f84f955699d8`. L'artefact CI récupéré porte l'empreinte SHA-256 `b65d73a773445b8b4263a0d7d7d185dbfb61edd93a66e38ebe8f557f3001d1a1`. Les 127 XML de cette archive sont conservés ici. Le journal 001D récupéré contient la compilation de la suite `tvux002`, sans export XML exploitable pour un rapprochement indépendant. [Run de référence](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/46308225396) · [XML v43](android-v43-reference-xml.zip) · [XML Debug expérimental](android-debug-junit.zip) · [XML Debug par défaut](android-default-junit.zip) · [XML TV](android-tvux002-junit.zip) · [Empreintes](SHA256SUMS)
