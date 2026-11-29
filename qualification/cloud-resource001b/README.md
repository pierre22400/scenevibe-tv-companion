# SceneVibe Android v43, reconstruction 001-C-R

Cette branche repart du commit v42 8aece982f0eab5122cadbd0c7f1cc8f66e00733d.
Le commit compilé 001-B 2995a117920f4a34e5888b85742dc2be02ca93bb et la tête du
lanceur 7971a75f66544ac391ebced745fa7315d340dd58 n'ont pas été retrouvés.
La comparaison avec l'APK unsigned 001-B a servi à retrouver les signaux natifs,
la cadence de 130 s, la relecture du bail, la coordination et le backoff.

Les changements conservent la base v42 et ses interfaces de cache, de commande
et de réception. La coordination est activée par le profil v43 explicite.
Les anciens profils conservent leur rythme et leurs formats. Les scripts
reconstruits et les preuves JVM portent les nouveaux SHA de cette branche.

Le test Loopback exécute le vrai ordonnanceur avec une horloge accélérée.
Il distingue la fin d'un échange déjà admis de l'ouverture d'un nouveau poll.
La qualification sur la Sony demeure une étape distincte. Une mise à jour
conserve les données si l'APK v42 installée correspond à la référence du run
44272393247, et si le candidat signé vérifie le même package et certificat
avec versionCode supérieur. L'ancien versionCode 42 ne garantit pas un
retour direct après v43.
