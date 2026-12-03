# Évolutions reportées

## Renvoi volontaire d’une Track sur la TV

Sur smartphone, Pierre a observé un bouton « Envoyer sur ma TV » désactivé pour une Track déjà envoyée. La protection des commandes concurrentes dans `public-viewer-controls.tsx` est une piste à vérifier. La cause n’a pas été démontrée. La future correction doit autoriser un nouveau renvoi et téléchargement explicites, maintenir l’idempotence des réessais réseau et la protection contre les doubles clics accidentels, et préserver la capacité du cache.

## Polish graphique Companion TV

SCENEVIBE TV — GRAPHICAL POLISH 001 suivra le polish PC. Préserver la barre de progression validée ainsi que les ressources Java/XML et les travaux graphiques existants.
