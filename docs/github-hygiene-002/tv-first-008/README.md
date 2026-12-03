# TV-FIRST 008 · Archivage et vérification Android

## Références historiques

| Instantané | Tag annoté | Commit |
|---|---|---|
| Jalon source avec code, manifestes, tests et documentation de qualification | [archive/tv-first-008-original](https://github.com/pierre22400/scenevibe-tv-companion/tree/archive/tv-first-008-original) | `43cf9d3094b6bf497457b310d320844f261baa9c` |
| Dernier état de la consolidation avant retrait | [archive/tv-first-008-before-retirement](https://github.com/pierre22400/scenevibe-tv-companion/tree/archive/tv-first-008-before-retirement) | `660523a07d463aa22db6dcf66a23384e509f233d` |

Les deux objets de tags et les commits pointés ont été vérifiés après le [run d’archivage 47049162961](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47049162961). Les branches d’archive pointent aussi sur les deux commits. La variante Gradle autonome et les contrôles propres à son manifeste sont retirés de la PR 56. Les parcours spécifiques à ce profil restent restaurables depuis l’archive.

Les profils v46 et v47 sont construits avec `tvux002`. Ils continuent à inclure le code Java et les ressources de `src/tvfirst008`. Le profil `tvfirst009` garde sa référence au manifeste historique. Les valeurs d’héritage utilisées par `tvfirst009sony` et ses descendants sont reconduites. La suite actuelle conserve les tests d’identité, de cache et du transport HTTPS, ainsi que l’interdiction du démarrage TEXT dans le profil debug.

## Qualification de l’arbre Android

Le [run 47049291882](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47049291882) a utilisé le commit `d0348325b49fe73da4bfd3d39823c7a10bc71ab1`. Le commit suivant `470535b29ad498bcbe40b9cd46be9ef3b9a8c74d` ajoute à la suite commune une assertion de refus des origines invalides. Le code de l’application, les manifests, les ressources, les paramètres de compilation et le banc natif sont identiques entre ces deux arbres.

| Contrôle | Constat |
|---|---|
| Tests JVM du profil v46 | 1 524 réussis sur 1 525. Le cas `M1CloudInteropTest.originalColumboProjectionIsInstallable` est ignoré dans ce banc. |
| Installation en place sur Android TV API 31 | Trois tests instrumentés réussis. Une installation v44 puis des mises à jour v46 et v47 sur le même AVD. |
| Cache et association | Indice de version, génération d’association, reçu, 6 événements et 3 ressources audio contrôlés après mise à jour et repli. |
| Veille et rechoix local en v46 | Flux local réengagé par le service natif dans le scénario de test. Delta d’octets sortants de l’UID SceneVibe égal à zéro dans la fenêtre instrumentée. |
| Sony et signature M5 | Les constats physiques et les APK signées d’origine sont documentés dans la clôture. Ce run emploie la signature de test de l’AVD. |

| Journal du run | SHA-256 |
|---|---|
| [Version 44](android-44.log) | `668e01de52d3b7318d01cc176e778b40f4f396f6b030af458ce24e8d700c5d85` |
| [Version 46](android-46.log) | `d4014e2ed58e3a8847de570b45dab0b99118b608b62afcc5f09a98a828786b1a` |
| [Version 47](android-47.log) | `0877d9f55645d17727078b6711c7eb677345d12f70c5a2e917cb71393fc9a148` |

L’[archive Actions](https://github.com/pierre22400/scenevibe-tv-companion/actions/runs/47049291882/artifacts/15691792709) comprend aussi les rapports XML et la capture du banc. Son SHA-256 vérifié est `d6bd71d819ca53cf2cd726ceec1e6f941607a7ce98e2e3c830af112e0eafb8b4`. Elle expire le 2 janvier 2027 à 7 h 26, heure de Paris.
