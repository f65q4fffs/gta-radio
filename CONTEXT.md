# CONTEXT.md

Document principal et routeur de contexte pour **GTA Radio (NeoForge 1.21.1)** (`gtaradio`, NeoForge `21.1.234`, Java `21`, Gradle `9.2.1`).
Zéro suppositions : s'en tenir aux chemins, versions et règles ci-dessous.

## Cartographie des fiches `.rules/`
- `.rules/ui-styling.md` : Roue radiale GTA (`RadioWheelScreen`), carrousel GTA VI (`GtaViRadioScreen`), HUD (`RadioHudOverlay`), config modulaire à sidebar (`GtaRadioConfigScreen`, `StationManagerScreen`, `PercentageSliderWidget`), cache d'icônes (`PNG`/`WebP`), sons UI (`RadioSoundManager`), 12 langues, isolation `Dist.CLIENT`.
- `.rules/state-data.md` : Parsing `.m3u` / `.m3u8` robuste (UTF-8 BOM / Windows-1252), `settings.json` atomique avec backup `.bak`, `self_radio/` (`.mp3`/`.ogg`/`.wav` + symlinks), moteur audio `RadioAudioEngine` (MP3/OGG/WAV, reconnexion, pause `Esc`, gain PCM), future synchro réseau `.optional()`.
- `.rules/workflow-rules.md` : Commandes Gradle (`./gradlew.bat build`, `runClient`, `runServer`), template `neoforge.mods.toml`, `jarJar` + `additionalRuntimeClasspath`, SemVer, règles Git.

## Protocole d'Auto-Maintenance
Avant chaque tâche, lis la fiche `.rules/` correspondante. Si tu découvres une convention non documentée, un bug récurrent ou une nouvelle brique technique, mets à jour toi-même la fiche concernée ou crée un nouveau fichier dans `.rules/` en l'enregistrant dans ce fichier `CONTEXT.md`.

---

## Règles de gouvernance du projet
- **Chirurgical & modulaire** : modifications ciblées, découper les écrans/moteurs volumineux pour rester maintenable.
- **Dépendances** : ne jamais inventer, ajouter ou installer de dépendance sans validation explicite.
- **Validation** : toujours diagnostiquer, proposer un plan et obtenir la validation explicite de l'utilisateur avant de modifier du code.
- **Internationalisation** : toutes les chaînes UI passent par `Component.translatable()` et doivent rester synchronisées dans les **36 langues** officielles Minecraft présentes dans `src/main/resources/assets/gtaradio/lang/`.
- **Git & auteur** : ne jamais `git commit` / `git push` sans accord explicite ; toujours utiliser `f65q4fffs` / `ifrsh7binks@protonmail.ch`.
- **Dépôt GitHub** : `https://github.com/f65q4fffs/gta-radio` (**public**, branche par défaut `main`).
- **Versioning** : `mod_version` dans `gradle.properties` reste un **SemVer pur** (ex. `1.0.0`) ; le préfixe `neoforge-` est ajouté au nom du JAR dans `build.gradle`.
- **Fin de session** : ne jamais terminer de manière autonome. Quand l'utilisateur le demande, rédiger le résumé final en **texte brut uniquement** (aucun markdown, un seul bloc continu).

---

## Source M3U de référence
Playlist fournie (`gtaradio.m3u`, 121 stations, 8 jeux via `group-title`, sondée en direct sur `audio.gtaradio.net`) :
- **GTA VI** : 25 stations (`tvg-logo` `.webp`, MP3 `192 kbps` `48 kHz` stéréo, `icy-metaint: 16000`)
- **GTA V** : 26 stations (`tvg-logo` `.webp`, MP3 `192 kbps` `48 kHz` stéréo, `icy-metaint: 16000` — incluant `Soulwax FM` et GTA Online)
- **GTA IV** : 22 stations (`tvg-logo` `.png`, MP3 `128 kbps` `32 kHz` stéréo, `icy-metaint: 16000`)
- **GTA Vice City Stories** : 9 stations (`.png`, MP3 `128 kbps` `32 kHz` mono)
- **GTA Liberty City Stories** : 10 stations (`.png`, MP3 `128 kbps` `32 kHz` mono)
- **GTA San Andreas** : 11 stations (`.png`, MP3 `128 kbps` `32 kHz` mono)
- **GTA Vice City** : 9 stations (`.png`, MP3 `128 kbps` `32 kHz` mono)
- **GTA III** : 9 stations (`.png`, MP3 `128 kbps` `32 kHz` mono)

## Roadmap

### ✅ En place (`main` — `v1.0.0` stable)
- **Isolation `Dist.CLIENT`** (`@Mod(dist = Dist.CLIENT)` sur `GtaRadioClient`, `GtaRadioMod` / `network` / `server` / `model` 100 % propres sans imports client, `displayTest="IGNORE_ALL_VERSION"`).
- **Packaging production** : wrapper Gradle `9.2.1`, `generateModMetadata` (`src/main/templates/`), `additionalRuntimeClasspath` + `jarJar` borné (`jlayer` + `webp-imageio`), `LICENSE` MIT + notice flux tiers, icône `assets/gtaradio/icon.png` (`256×256`), 10 logos `textures/games/*.png` (8 GTA dont `VI` seul + `custom_radio.png` vinyle néon + `server_radio.png`), 2 polices TrueType SIL OFL (`BarlowCondensed-Bold.ttf`, `PlusJakartaSans-Bold.ttf`), `sounds.json` propre sans warnings.
- **Moteur audio béton** : MP3/OGG/WAV, redirections manuelles HTTP/HTTPS, auto-reconnexion backoff, tolérance aux frames corrompues Icecast live, changement dynamique mono/stéréo/Hz, `line.drain()` sur pistes locales, gain PCM logiciel fallback, fermeture immédiate des sockets au zapping, `IcyMetaInputStream` corrigé (sans `\\0` invalide) effaçant `StreamTitle='';`, support `LOCAL_PLAYLIST` et lecture continue sur le menu `Échap` par défaut (`settingsVersion = 2`, configurable dans **Audio**).
- **Self Radio** : scan récursif tolérant (`.mp3`/`.ogg`/`.wav` + symlinks Windows), anti-boucle 100 % CPU sur fichier corrompu, tri hors shuffle, anti-répétition au reshuffle.
- **UI/UX vectorielle & polices TTF** :
  - `RadioFonts` (`GTA Condensed`, `GTA Sans`, `Minecraft`) + `VectorGuiUtils` (rectangles arrondis lissés, ombres douces, flèches vectorielles `▲▼`/`◀▶`, icônes `Gear`, `GameGrid`, `Play`, `Stop`, `Trash`, égaliseur animé).
  - Roue GTA V (Histoire 18 / Online 26, `Soulwax FM` corrigée, ratios `128×128` 1:1, offsets optiques, `Radio Off` à 6h, ronds **Settings** & **Sélection Radio** désactivables, taille réglable `50–130 %`).
  - Carrousel GTA VI (haut d'écran, OFF grisé sans décalage, rail interactif **`SETTINGS / RADIO / MY RADIO`**, touche `X` par défaut propre AZERTY, taille réglable `50–130 %`).
  - Double style **GTA / Minecraft**, déplacements libres (`MovementInputUpdateEvent`), **clic droit transmis au jeu** (manger, lancer, interagir), verrou anti-réouverture (`suppressWheelReopen`), masquage `TAB_LIST`.
- **Sélecteur, Studio Perso, Gestionnaire & Éditeur HUD** :
  - `GameSelectorScreen` (grille visuelle `Server Radio` / 8 GTA / `My Radio` + indicateur verrouillage serveur).
  - `CustomRadioStudioScreen` (**Ma Radio** : choix Roue GTA V / Carrousel GTA VI, glisser-déposer Windows `.mp3`/`.ogg`/`.wav`/`.png`/`.jpg`/`.webp`/`.m3u`, tri vertical, glisser à gauche corbeille + **Annuler** `5 s`, préécoute live Play/Stop + égaliseur dans **Mes stations** et **Radios GTA**).
  - `StationManagerScreen` 1 colonne (glisser-déposer vertical, swipe latéral désactiver/réactiver avec animation + section *Désactivées*, **Remise à zéro**).
  - `GtaRadioConfigScreen` 100 % sombre plat (`ModernWidgets`, onglets **Jeux / Général / Audio / Interface / Stations...**, sans pause audio).
  - `HudEditorScreen` + `RadioHudOverlay` (glisser-déposer magnétisé au centre, taille `50–200 %`, police, alignement, modes **Empilé / Compact**, **fond carte sombre arrondi**, logo/titre ON/OFF, marquee `enableScissor` corrigé).
- **Mode Serveur multijoueur optionnel** : `ServerRadioSyncPayload` + `GtaRadioNetwork` (`PayloadRegistrar.optional()`, check `hasChannel`), `ServerRadioConfig` (`config/gtaradio/server_radio.json`, `allowPlayerOverride`), `ServerRadioEvents` (synchro auto connexion + commandes OP `/gtaradioserver`), restauration automatique solo à la déconnexion.
- **Documentation & 36 langues** : `README.md` bilingue illustré par 6 captures dans `docs/screenshots/`, **36 langues** synchronisées (`155` clés chacune), commandes `/radio` (`/gtaradio`).
- **Sons UI** : cache PCM mémoire (`config/gtaradio/sounds/*.ogg|*.wav`), sons tactiles doux intégrés (silence open/close, tick grave `8 ms`, thump `14 ms`, souffle FM `45 ms`), respect du slider `MASTER` Minecraft.
- **CI/CD & Publication Modrinth/CurseForge** : plugins `com.modrinth.minotaur` (`2.9.0`) & `net.darkhax.curseforgegradle` (`1.1.28`) dans `build.gradle`, IDs externalisés dans `gradle.properties`, `CHANGELOG.md`, `CHANGELOG_CURSEFORGE.html`, workflow `.github/workflows/publish.yml` (tags `v*` ou `workflow_dispatch`).

### 🔄 À faire plus tard
- **Synchro de lecture temps réel entre joueurs** (partager la même station / piste dans un véhicule ou groupe).
