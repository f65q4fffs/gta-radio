# .rules/state-data.md

## Contraintes État, M3U, Audio & Réseau
- **Playlist M3U** (`config/gtaradio/gtaradio.m3u`) : lecture UTF-8 stricte avec fallback `windows-1252`, strip du BOM `\uFEFF`, recherche de la 1re virgule hors guillemets dans `#EXTINF:`, normalisation NFD dans `slugify`, dédoublonnage des IDs par groupe (IDs réservés : `"off"`, `"self_radio"`), protection `InvalidPathException` sous Windows.
- **Settings** (`config/gtaradio/settings.json`) : écriture atomique (`.tmp` → move), capture `IOException | RuntimeException` (avec sauvegarde `settings.json.bak` sur JSON corrompu), sanitisation/clamp de toutes les valeurs numériques et enums (`Locale.ROOT`), sauvegarde différée (`markDirty` / `saveIfDirty`) lors des drags de sliders / appuis volume.
- **Ordre des stations** : `Radio Off` est toujours inséré à l'index `0` pour tous les jeux et verrouillé dans `StationManagerScreen`. `Soulwax FM` incluse dans `GtaVStationOrder.CLOCKWISE_FROM_6`.
- **Flux `audio.gtaradio.net`** (vérifié en direct) : MP3 `audio/mpeg` (`icy-metaint: 16000`), `192 kbps 48 kHz` stéréo (GTA V/VI), `128 kbps 32 kHz` stéréo (GTA IV), `128 kbps 32 kHz` mono (SA/VCS/LCS/VC/III).
- **Moteur audio (`RadioAudioEngine`)** : `StreamSession` isolée (fermeture immédiate des sockets au zapping), redirections manuelles HTTP→HTTPS (max 5), auto-reconnexion backoff (max 5), tolérance aux frames MP3 corrompues, réouverture `SourceDataLine` sur changement mono/stéréo/Hz, `line.drain()` sur pistes locales, gain PCM logiciel fallback, support `.mp3`/`.ogg`/`.wav` locaux et `audio/ogg` distant.
- **`IcyMetaInputStream`** : émettre `StreamTitle='';` pour effacer l'ancien titre pendant les pubs/jingles, `markSupported() == false`, `skip()` synchronisé.
- **`SelfRadioPlaylist`** : `synchronized`, `walkFileTree` avec `FOLLOW_LINKS` (tolère erreurs/symlinks cassés), tri hors shuffle, anti-répétition au reshuffle, support `.mp3`/`.ogg`/`.wav`.
- **Future synchro multijoueur** : utiliser `CustomPacketPayload` / `StreamCodec` sur un registrar `.optional()` afin qu'un client seul puisse rejoindre un serveur NeoForge sans le mod.

## Auto-Maintenance
1. Mets à jour cette fiche si le format `.m3u`, les clés de config, le moteur audio ou un payload réseau évolue.
2. Documente tout bug de parsing/streaming/désync corrigé avec sa règle de non-régression.
3. Enregistre toute nouvelle fiche `.rules/` créée dans `CONTEXT.md`.
