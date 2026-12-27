# CONTEXT.md

Document principal et routeur de contexte pour **GTA Radio (NeoForge 1.21.1)** (`gtaradio`, NeoForge `21.1.234`, Java `21`, Gradle `9.2.1`).
Zéro suppositions : s'en tenir aux chemins, versions et règles ci-dessous.

## Cartographie des fiches `.rules/`
- `.rules/ui-styling.md` : Roue radiale GTA (`RadioWheelScreen`), HUD (`RadioHudOverlay`), cache d'icônes (`PNG`/`WebP`), sons d'UI (clicks, static, tuning), localisation (`lang/*.json`), isolation `Dist.CLIENT`.
- `.rules/state-data.md` : Parsing `.m3u` / `.m3u8` (`group-title`, `tvg-logo`, URLs `audio.gtaradio.net`), `settings.json`, `self_radio/`, future synchro réseau `CustomPacketPayload`.
- `.rules/workflow-rules.md` : Commandes Gradle (`runClient`, `runServer`, `build`), gestion du dépôt GitHub privé, branches, SemVer, interdictions strictes.

## Protocole d'Auto-Maintenance
Avant chaque tâche, lis la fiche `.rules/` correspondante. Si tu découvres une convention non documentée, un bug récurrent ou une nouvelle brique technique, mets à jour toi-même la fiche concernée ou crée un nouveau fichier dans `.rules/` en l'enregistrant dans ce fichier `CONTEXT.md`.

---

## Règles de gouvernance du projet
- **Chirurgical & modulaire** : modifications ciblées, découper les écrans/moteurs volumineux pour rester maintenable.
- **Dépendances** : ne jamais inventer, ajouter ou installer de dépendance sans validation explicite (notamment pour décoder `WebP` ou autres formats audio si besoin).
- **Validation** : toujours diagnostiquer, proposer un plan et obtenir la validation explicite de l'utilisateur avant de modifier du code.
- **Internationalisation** : toutes les chaînes UI passent par `Component.translatable()`. Langues ciblées au démarrage : `fr_fr` et `en_us` (extension multi-langues prévue plus tard).
- **Git & auteur** : ne jamais `git commit` / `git push` sans accord explicite ; toujours utiliser `f65q4fffs` / `ifrsh7binks@protonmail.ch`.
- **Dépôt GitHub** : `https://github.com/f65q4fffs/gta-radio` (**privé**).
- **Politique de branches** :
  - `main` : version stable prête pour la version Minecraft active.
  - `develop/<mc-version>` : développement actif (`develop/1.21.1`).
  - `feature/<nom>` : branches temporaires courtes créées depuis `develop/<mc-version>`.
- **Versioning** : `mod_version` dans `gradle.properties` reste un **SemVer pur** (ex. `1.0.0`).
- **Fin de session** : ne jamais terminer de manière autonome. Quand l'utilisateur le demande, rédiger le résumé final en **texte brut uniquement** (aucun markdown, un seul bloc continu).

---

## Source M3U de référence
Playlist fournie (`gtaradio.m3u`, 121 stations, 8 jeux via `group-title`) :
- **GTA VI** : 25 stations (`tvg-logo` en `.webp`, flux `https://audio.gtaradio.net/6/...`)
- **GTA V** : 26 stations (`tvg-logo` en `.webp`, flux `https://audio.gtaradio.net/5/...` — inclut les radios GTA Online)
- **GTA IV** : 22 stations (`tvg-logo` en `.png`, flux `https://audio.gtaradio.net/4/...`)
- **GTA Vice City Stories** : 9 stations (`.png`)
- **GTA Liberty City Stories** : 10 stations (`.png`)
- **GTA San Andreas** : 11 stations (`.png`)
- **GTA Vice City** : 9 stations (`.png`)
- **GTA III** : 9 stations (`.png`)

## Roadmap

### ✅ Prototype initial en place (à revoir avant refonte UI/audio)
- Projet NeoForge `1.21.1` / `21.1.234` compilable (`gtaradio-1.0.0.jar`, `jlayer` embarqué via `jarJar`).
- Parser M3U de base, moteur MP3 Icecast/local (`SourceDataLine`), roue radiale prototype, HUD toast, `Self Radio`.

### 🔄 Design validé (prêt pour implémentation)
- **Roue GTA V fidèle à la capture de référence** :
  - Fond : **flou gaussien plein écran** + très léger voile sombre uniforme (zéro disque noir opaque, zéro part de tarte colorée).
  - Icônes : disques gris foncé translucides (~50% opacité) sans bordure épaisse ; station sélectionnée à **100% d'opacité** avec **anneau bleu GTA V** (`#4E8DD8` / `#5599E6`) et fin contour noir intérieur.
  - Ordre exact des stations (sens horaire à partir de `Radio Off` à 6h, puis `West Coast Classics`, `East Los FM`, ..., `Media Player`).
  - Texte centré minimaliste : nom de la station en blanc pur avec fin contour noir ; titre/artiste en dessous si en lecture.
  - Touche d'ouverture : **`Tab` maintenu** (relâcher pour valider, configurable dans les contrôles).
  - Option **Histoire / Online** dans les réglages (18 stations Histoire vs 26 stations complètes Online + `Self Radio` + `Radio Off`).
- **Sons UI GTA** : événements `ui_hover`, `ui_select`, `ui_open`, `ui_close`, `radio_static` avec 3 modes (`gta` / `default` / `off`, comme *Grand Teleport*). Support des `.ogg` personnalisés dans `config/gtaradio/sounds/`.
- **Logos distants `tvg-logo`** : téléchargement et cache local dans `config/gtaradio/cache/icons/` avec support `.webp` → `.png`.
- **HUD toast** : **haut-centre** façon GTA V, affiché **3 secondes** au changement de station.
- **Écran de configuration in-game** : modulaire (menu Mods NeoForge, inspiré de *Grand Teleport*).
- **Synchro multijoueur** (plus tard) via canaux réseau `.optional()`.
