# .rules/state-data.md

## Contraintes État, M3U & Réseau
- Playlists : format `.m3u` / `.m3u8` standard avec `group-title="<Jeu>"` et `tvg-logo="<url ou chemin>"`.
- Ne jamais supposer que tous les flux sont uniquement en HTTP MP3 : vérifier les en-têtes `Content-Type` / redirections / `icy-metaint` de `https://audio.gtaradio.net/...` (MP3 vs AAC vs Opus/Ogg/HLS).
- **NE PAS** faire confiance aux valeurs numériques brutes lues depuis `settings.json` ou le réseau : borner systématiquement le volume (`0.0f..1.0f`) et les indices.
- **Self Radio** : dossier `config/gtaradio/self_radio/` pour les MP3 locaux.
- **Future synchro multijoueur** : utiliser `CustomPacketPayload` / `StreamCodec` sur un registrar `.optional()` (inspiré de *Grand Teleport* PR #11) afin qu'un client seul puisse rejoindre un serveur NeoForge sans le mod.

## Auto-Maintenance
1. Mets à jour cette fiche si le format `.m3u`, les clés de config, le moteur audio ou un payload réseau évolue.
2. Documente tout bug de parsing/streaming/désync corrigé avec sa règle de non-régression.
3. Enregistre toute nouvelle fiche `.rules/` créée dans `CONTEXT.md`.
