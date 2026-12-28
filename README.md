# GTA Radio (NeoForge)

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-5b9d3b?style=flat-square)
![NeoForge](https://img.shields.io/badge/NeoForge-21.1.234-d97706?style=flat-square)
![Java 21](https://img.shields.io/badge/Java-21-3b82f6?style=flat-square)
![36 Languages](https://img.shields.io/badge/Languages-36-8b5cf6?style=flat-square)
![License: MIT](https://img.shields.io/badge/License-MIT-10b981?style=flat-square)
![Version](https://img.shields.io/badge/Release-v1.0.0_Stable-2563eb?style=flat-square)

![GTA VI Top Radio Carousel](https://raw.githubusercontent.com/f65q4fffs/gta-radio/main/docs/screenshots/gtavi-carousel.jpg)

**[English](#english) | [Français](#français)**

---

## English

**GTA Radio** brings the iconic **Grand Theft Auto V** radio wheel, the **Grand Theft Auto VI** top-screen radio carousel, a full **Custom Radio Studio (`My Radio`)**, and an **optional multiplayer Server Mode** directly into **Minecraft** (**NeoForge 1.21.1**), powered by a unified **`.m3u` / `.m3u8`** playlist and local **`.mp3` / `.ogg` / `.wav`** playback.

### Supported Versions

| Minecraft | Loader | Status | Latest | Branch |
| --- | --- | --- | --- | --- |
| **1.21.1** | NeoForge | Stable | `neoforge-1.0.0` | `main` |

Download **GTA Radio**:
* Modrinth: [https://modrinth.com/mod/gtaradio](https://modrinth.com/mod/gtaradio)
* CurseForge: [https://www.curseforge.com/minecraft/mc-mods/gta-radio](https://www.curseforge.com/minecraft/mc-mods/gta-radio)

### Screenshots

| GTA VI Top Carousel | GTA V Radial Wheel |
| :---: | :---: |
| ![GTA VI Top Carousel](https://raw.githubusercontent.com/f65q4fffs/gta-radio/main/docs/screenshots/gtavi-carousel.jpg) | ![GTA V Radial Wheel](https://raw.githubusercontent.com/f65q4fffs/gta-radio/main/docs/screenshots/gtav-wheel.jpg) |
| *Top-anchored carousel with crisp vector keycaps, left rail (`SETTINGS / RADIO / MY RADIO`) & live track metadata.* | *Official GTA V layout with blue selection ring, integrated **Settings** & **Select Radio** badges, and 3-line display.* |

| Visual Game Selector (8 GTA Games + My Radio) | Custom Radio Studio (`My Radio`) |
| :---: | :---: |
| ![Visual Game Selector](https://raw.githubusercontent.com/f65q4fffs/gta-radio/main/docs/screenshots/settings-games.jpg) | ![Custom Radio Studio](https://raw.githubusercontent.com/f65q4fffs/gta-radio/main/docs/screenshots/custom-radio-studio.png) |
| *Pick any of the 8 GTA games, **My Radio**, or **Server Radio** in one click with bundled logos.* | *Drag & drop audio/images/M3U files, reorder vertically, swipe left to delete with Undo, and preview stations live.* |

| Always-On Compact HUD | Interactive HUD Position Editor |
| :---: | :---: |
| ![Always-On Compact HUD](https://raw.githubusercontent.com/f65q4fffs/gta-radio/main/docs/screenshots/hud-compact.png) | ![Interactive HUD Position Editor](https://raw.githubusercontent.com/f65q4fffs/gta-radio/main/docs/screenshots/hud-editor.jpg) |
| *Smooth TrueType typography with logo and scrolling marquee for long titles.* | *Drag the live HUD anywhere on screen with center-snap guides, resize (`50%–200%`), font, layout & card background options.* |

### Features

* **GTA V Radio Wheel**
  * **Story (18 stations)** and **Online (26 stations)** modes selectable in settings (including `Soulwax FM` in its official position).
  * Official clockwise ordering starting from **Radio Off** at 6 o'clock (**Radio Off** locked at 6 o'clock across all 8 GTA games).
  * Native `128×128` sprite scaling with optical centering offsets — no stretched or clipped logos.
  * **K.U.L.T. 99.1 FM** and **Still Slipping Los Santos** rendered full-edge without a grey rim, matching in-game visuals.
  * Integrated monochrome **Settings** (gear) and **Select Radio** (`2×2` grid) utility badges on the wheel — reorderable and hideable in the Station Manager.
  * Adjustable **wheel size (`50%–130%`)** and crisp TrueType **3-line center display** (**Station Name**, **ARTIST**, **Track Title**).
* **GTA VI Top Radio Carousel**
  * Top-anchored 5-tile carousel with smooth anti-aliased **vector rounded keycaps**, crisp vector arrows (`▲▼` / `◀▶`), and a rounded progress bar with flush white thumb.
  * Interactive left rail: **`SETTINGS`** (opens mod config), **`RADIO`** (opens visual game selector), and **`MY RADIO`** (opens Custom Radio Studio).
  * Toggle **OFF / ON** (`X` or click) keeps the current station selected and dims all tiles with an `OFF` indicator and **zero layout shift**.
  * Adjustable **carousel size (`50%–130%`)** and `↑` / `↓` quick game switching.
* **Seamless Gameplay While Open**
  * Full movement support via `MovementInputUpdateEvent` — **walk, sprint, jump, sneak, and steer boats/vehicles** while holding `Tab`.
  * **Right-click pass-through**: eating, throwing items (eggs, ender pearls), shielding, or interacting with blocks/entities works directly while the wheel/carousel is open — without closing or reopening it.
  * Anti-reopen lock ensures manual closes never bounce open again while `Tab` is still held; automatically hides the multiplayer `TAB_LIST` while open.
* **Two UI Styles (`GTA` & `Minecraft`)**
  * **GTA style**: bundled SIL OFL TrueType fonts (**Barlow Condensed** & **Plus Jakarta Sans**, `oversample 6.0`) with crisp smooth black outline — zero pixelated text.
  * **Minecraft style**: native Minecraft bitmap font with drop shadow, beveled `#8B8B8B` inventory-slot square badges (no overlap), and classic square GUI elements.
* **Custom Radio Studio (`My Radio`)**
  * Dedicated customizable pack with its own neon vinyl emblem and selectable **GTA V Wheel** or **GTA VI Carousel** layout.
  * Mix stations from any of the **8 GTA games** (with built-in live **Play / Stop preview** + animated equalizer before adding), add custom HTTP/HTTPS streams, or build local **MP3 / OGG / WAV** playlists.
  * **Native Windows drag & drop**: drop `.mp3` / `.ogg` / `.wav` to import audio into a playlist, `.png` / `.jpg` / `.webp` to assign a logo, or `.m3u` / `.m3u8` to batch-import stations.
  * **Vertical drag & drop** to reorder + **swipe left to trash** (crimson strip with vector trash icon + 5-second **Undo** button).
* **Single-Column Station Manager**
  * **Vertical drag & drop** to reorder active stations (`Radio Off` locked at row 0) with insertion indicator and auto-scroll.
  * **Swipe sideways** (or click the `ON`/`OFF` pill) to disable/re-enable with a smooth slide + flash transition into the greyed-out **Disabled** section at the bottom.
  * **Reset all** button restores official GTA ordering **and** re-enables every hidden station.
* **Visual HUD Editor & Always-On Mode**
  * Drag & drop the live radio HUD anywhere on screen with alignment/center-snap guides and mouse-wheel resize (`50%–200%`).
  * Customize **mode** (`3 seconds`, `Always on`, `Hidden`), **font** (`Auto`, `GTA Condensed`, `GTA Sans`, `Minecraft`), **layout** (**Stacked** or **Compact**), **alignment** (`Auto`/`Left`/`Center`/`Right`), optional **dark rounded card background**, **logo** toggle, and **track title** toggle with smooth scrolling marquee.
* **Optional Multiplayer Server Mode**
  * 100% optional on both client and server (`PayloadRegistrar.optional()`, `displayTest="IGNORE_ALL_VERSION"` — vanilla clients connect to modded servers and modded clients connect to vanilla servers seamlessly).
  * Configure `config/gtaradio/server_radio.json` (`enabled`, `serverName`, `uiLayout`, `uiStyle`, `allowPlayerOverride`, HTTP/HTTPS `stations[]`) — synced automatically when players join and live via OP command `/gtaradioserver`.
  * Players' solo settings are automatically restored when disconnecting from the server.
* **Hardened Streaming Audio Engine & UI Sounds**
  * Live HTTP/HTTPS **MP3** (`JLayer`) and **OGG** (`JOrbisAudioStream`) streaming with manual cross-protocol redirects, backoff reconnect, live **ICY `StreamTitle`** metadata (auto-clears on ads/DJ breaks), corrupt-frame tolerance, and immediate socket cleanup on zapping.
  * **Self Radio** & **local playlists** supporting `.mp3`, `.ogg`, `.wav`, and symlinks with clean `line.drain()` endings.
  * Volume linked to Minecraft's **Master × Music** sliders (with software PCM gain fallback); automatically pauses vanilla Minecraft music while playing; **continues playing seamlessly on the Esc pause menu by default** (toggleable in **Audio**).
  * **3 UI sound modes**: `gta` (custom `config/gtaradio/sounds/*.ogg|*.wav` or soft built-in tactile ticks/static), `default` (Minecraft click), and `off`.
* **Modern Settings & 36 Languages**
  * 100% flat dark sidebar settings screen (**Games / General / Audio / Interface / Stations...**) that keeps radio music playing while open, with real sliders and per-tab Reset.
  * Automatic async downloading and atomic PNG caching of remote `.webp` / `.png` logos in `config/gtaradio/cache/icons/` (embedded `webp-imageio`, ARM64-safe fallback).
  * **36 languages included**: `en_us`, `en_gb`, `fr_fr`, `fr_ca`, `de_de`, `es_es`, `es_mx`, `it_it`, `pt_br`, `pt_pt`, `nl_nl`, `sv_se`, `no_no`, `da_dk`, `fi_fi`, `pl_pl`, `cs_cz`, `sk_sk`, `hu_hu`, `ro_ro`, `bg_bg`, `uk_ua`, `ru_ru`, `tr_tr`, `el_gr`, `hr_hr`, `vi_vn`, `id_id`, `th_th`, `ar_sa`, `he_il`, `hi_in`, `ja_jp`, `ko_kr`, `zh_cn`, `zh_tw`.

### Controls & Commands

| Control | Action |
| --- | --- |
| **Hold `Tab`** *(rebindable)* | Open radio wheel / carousel (auto-hides multiplayer player list); release to tune in |
| **`X`** *(rebindable)* | Mute / Unmute radio (or toggle `TURN OFF` / `TURN ON` in GTA VI carousel) |
| **`+` / `-`** *(Numpad, rebindable)* | Adjust radio volume |
| **`←` / `→` / Mouse Wheel** | Browse stations (while `WASD`, sprint, jump & right-click stay live!) |
| **`↑` / `↓`** *(GTA VI carousel)* | Switch active GTA game on the fly |
| **Right-click** *(wheel open)* | Passes directly through to in-game item/block/entity interaction |
| **`/radio`** *(alias `/gtaradio`)* | `config`, `off`, `next`, `prev`, `mute`, `volume <0-100>`, `game <name>`, `style <gta\|minecraft>`, `hud <toast\|always\|off>`, `reload`, `status` |
| **`/gtaradioserver`** *(OP level 2)* | `status`, `enable`, `disable`, `reload`, `sync`, `name <name>`, `ui <gtav_wheel\|gtavi_carousel> [gta\|minecraft]`, `override <true\|false>`, `add <id> "<url>" <name>`, `addlogo <id> "<logoUrl>"`, `remove <id>`, `list` |

Local files in `config/gtaradio/`: `gtaradio.m3u`, `settings.json` (atomic writes + `.bak` recovery), `server_radio.json` (server mode), `self_radio/`, `custom_audio/` (+ `logos/`), `sounds/`, `cache/icons/`.

### Build

```bash
./gradlew build
```

### Credits, Shoutout & License

* **Big Shoutout — Open-Source GTA Radio Streams**: Huge thanks to **[gtaradio.net](https://gtaradio.net/en)** for creating and maintaining the free, open-source GTA radio streams and station assets powering the default `gtaradio.m3u` playlist!
* **Bundled Fonts (SIL Open Font License 1.1)**: `Barlow Condensed Bold` and `Plus Jakarta Sans Bold`.
* **Author**: [f65q4fffs](https://github.com/f65q4fffs).
* **License**: Code is distributed under the **MIT License** (see [LICENSE](https://github.com/f65q4fffs/gta-radio/blob/main/LICENSE)). External radio streams, broadcast music, station names, and logos remain the property of their respective owners and **[gtaradio.net](https://gtaradio.net/en)**.

---

## Français

**GTA Radio** intègre la célèbre roue des radios de **Grand Theft Auto V**, le bandeau carrousel de **Grand Theft Auto VI**, un **Studio Radio Personnalisée (`Ma Radio`)** et un **mode Serveur multijoueur optionnel** directement dans **Minecraft** (**NeoForge 1.21.1**), pilotés par une playlist unifiée **`.m3u` / `.m3u8`** et la lecture locale **`.mp3` / `.ogg` / `.wav`**.

### Versions supportées

| Minecraft | Loader | Statut | Dernière | Branche |
| --- | --- | --- | --- | --- |
| **1.21.1** | NeoForge | Stable | `neoforge-1.0.0` | `main` |

Télécharger **GTA Radio** :
* Modrinth : [https://modrinth.com/mod/gtaradio](https://modrinth.com/mod/gtaradio)
* CurseForge : [https://www.curseforge.com/minecraft/mc-mods/gta-radio](https://www.curseforge.com/minecraft/mc-mods/gta-radio)

### Captures d'écran

| Carrousel GTA VI (haut d'écran) | Roue radiale GTA V |
| :---: | :---: |
| ![Carrousel GTA VI](https://raw.githubusercontent.com/f65q4fffs/gta-radio/main/docs/screenshots/gtavi-carousel.jpg) | ![Roue radiale GTA V](https://raw.githubusercontent.com/f65q4fffs/gta-radio/main/docs/screenshots/gtav-wheel.jpg) |
| *Carrousel haut d'écran à boutons vectoriels lissés, rail gauche (`SETTINGS / RADIO / MY RADIO`) et titre en direct.* | *Ordre officiel GTA V avec anneau bleu, ronds intégrés **Réglages** & **Choisir Radio**, et affichage central sur 3 lignes.* |

| Sélecteur visuel (8 jeux GTA + Ma Radio) | Studio Radio Personnalisée (`Ma Radio`) |
| :---: | :---: |
| ![Sélecteur visuel de jeux](https://raw.githubusercontent.com/f65q4fffs/gta-radio/main/docs/screenshots/settings-games.jpg) | ![Studio Radio Personnalisée](https://raw.githubusercontent.com/f65q4fffs/gta-radio/main/docs/screenshots/custom-radio-studio.png) |
| *Sélection directe des 8 jeux GTA, de **Ma Radio** ou de **Server Radio** en un clic avec leurs logos.* | *Glisser-déposer audio/images/M3U, tri vertical, glisser à gauche pour supprimer (avec Annuler) et préécoute en direct.* |

| HUD Compact permanent | Éditeur visuel de position HUD |
| :---: | :---: |
| ![HUD Compact permanent](https://raw.githubusercontent.com/f65q4fffs/gta-radio/main/docs/screenshots/hud-compact.png) | ![Éditeur visuel de position HUD](https://raw.githubusercontent.com/f65q4fffs/gta-radio/main/docs/screenshots/hud-editor.jpg) |
| *Typographie TrueType lissée avec logo et défilement fluide des titres longs.* | *Glissez le HUD n'importe où avec magnétisme au centre, taille (`50 %–200 %`), police, disposition et fond carte.* |

### Fonctionnalités

* **Roue des radios GTA V**
  * Modes **Histoire (18 stations)** et **Online (26 stations)** (`Soulwax FM` replacée à sa position officielle).
  * Ordre horaire officiel GTA V depuis **Radio Off** à 6h (**Radio Off** verrouillée à 6h sur les 8 jeux GTA).
  * Mise à l'échelle native `128×128` avec micro-décalages optiques — aucun logo étiré ni rogné.
  * **K.U.L.T. 99.1 FM** et **Still Slipping Los Santos** en plein-bord sans liseré gris.
  * Ronds utilitaires monochromes **Réglages** (engrenage) et **Choisir Radio** (grille `2×2`) intégrés à la roue, réordonnables et masquables dans le gestionnaire de stations.
  * **Taille de la roue réglable (`50 %–130 %`)** et affichage central net sur 3 lignes (**Station**, **ARTISTE**, **Titre**) en vraie police TrueType.
* **Carrousel radio GTA VI (haut d'écran)**
  * Bandeau 5 pochettes avec **boutons arrondis vectoriels lissés**, flèches vectorielles (`▲▼` / `◀▶`) et barre arrondie à curseur blanc aligné.
  * Rail gauche interactif : **`SETTINGS`** (ouvre les réglages), **`RADIO`** (ouvre la grille des jeux/radios) et **`MY RADIO`** (ouvre le Studio Radio Perso).
  * Le mode **OFF / ON** (`X` ou clic) garde la station courante sélectionnée, grise toutes les pochettes, affiche `OFF` et ne provoque **aucun décalage**.
  * **Taille du carrousel réglable (`50 %–130 %`)** et changement rapide de jeu avec `↑` / `↓`.
* **Jouabilité fluide roue ouverte**
  * Déplacements complets via `MovementInputUpdateEvent` : **marcher, courir, sauter, sneak et diriger un bateau/véhicule** tout en maintenant `Tab`.
  * **Clic droit transmis au jeu** : manger, jeter un œuf ou une ender pearl, bloquer ou interagir avec un bloc/entité fonctionne sans fermer ni rouvrir la roue.
  * Verrou anti-réouverture après fermeture manuelle ; masque automatiquement la liste des joueurs (`TAB_LIST`) en multijoueur.
* **Deux styles d'interface (`GTA` et `Minecraft`)**
  * **Style GTA** : vraies polices TrueType SIL OFL (**Barlow Condensed** & **Plus Jakarta Sans**, `oversample 6.0`) avec contour noir lissé — zéro texte pixellisé.
  * **Style Minecraft** : police native avec ombre, slots carrés gris d'inventaire `#8B8B8B` biseautés (sans chevauchement) et éléments GUI carrés.
* **Studio Radio Personnalisée (`Ma Radio`)**
  * Pack dédié avec son propre logo vinyle néon et choix d'interface (**Roue GTA V** ou **Carrousel GTA VI**).
  * Piochez des stations depuis les **8 jeux GTA** (avec **préécoute Play/Stop** et égaliseur animé avant d'ajouter), ajoutez des flux HTTP/HTTPS ou créez des playlists locales **MP3 / OGG / WAV**.
  * **Glisser-déposer Windows natif** : déposez des `.mp3` / `.ogg` / `.wav` (import audio), `.png` / `.jpg` / `.webp` (logo) ou `.m3u` / `.m3u8` (import en lot).
  * **Glisser-déposer vertical** pour trier + **glisser vers la gauche** vers la corbeille avec bouton **Annuler** pendant `5 s`.
* **Gestionnaire de stations en 1 colonne**
  * **Glisser-déposer vertical** pour l'ordre (`Radio Off` verrouillée en ligne 0) avec barre bleue d'insertion et auto-scroll.
  * **Glisser sur le côté** (ou cliquer la pastille `OUI`/`NON`) pour désactiver/réactiver avec animation de glissement/flash vers la section grisée **Désactivées**.
  * Bouton **Remise à zéro** qui restaure l'ordre officiel GTA **et** réactive toutes les stations masquées.
* **Éditeur visuel du HUD & mode permanent**
  * Glissez le HUD radio n'importe où sur l'écran avec guides/magnétisme au centre et redimensionnement à la molette (`50 %–200 %`).
  * Personnalisez le **mode** (`3 secondes`, `Permanent`, `Masqué`), la **police** (`Auto`, `GTA Condensed`, `GTA Sans`, `Minecraft`), la **disposition** (**Empilé** ou **Compact**), l'**alignement**, le **fond carte sombre arrondi**, le **logo** et le **titre en cours** (défilement marquee).
* **Mode Serveur multijoueur optionnel**
  * 100 % optionnel côté client et serveur (`PayloadRegistrar.optional()`, `displayTest="IGNORE_ALL_VERSION"` — les clients vanilla rejoignent un serveur moddé et inversement sans blocage).
  * Fichier `config/gtaradio/server_radio.json` (`enabled`, `serverName`, `uiLayout`, `uiStyle`, `allowPlayerOverride`, `stations[]` HTTP/HTTPS) synchronisé automatiquement à la connexion et en live via la commande OP `/gtaradioserver`.
  * Restauration automatique des réglages solo du joueur à la déconnexion.
* **Moteur audio renforcé & sons UI**
  * Streaming HTTP/HTTPS **MP3** (`JLayer`) et **OGG** (`JOrbisAudioStream`) avec redirections cross-protocole, reconnexion automatique avec backoff, métadonnées **`StreamTitle` ICY**, tolérance aux frames corrompues et fermeture immédiate des sockets.
  * **Self Radio** & **playlists locales** (`.mp3`, `.ogg`, `.wav`, symlinks) avec fin propre (`line.drain()`).
  * Volume lié aux réglages **Principal × Musique** de Minecraft (avec gain PCM logiciel de secours) ; met en pause la musique vanilla tant que la radio joue ; **continue de jouer dans le menu Échap par défaut** (désactivable dans **Audio**).
  * **3 modes de sons UI** : `gta` (fichiers `config/gtaradio/sounds/*.ogg|*.wav` ou sons tactiles discrets intégrés), `default` (clic Minecraft) et `off`.
* **Réglages modernes & 36 langues**
  * Interface sombre moderne à barre latérale (**Jeux / Général / Audio / Interface / Stations...**) qui laisse la musique tourner, avec vrais sliders et réinitialisation par onglet.
  * Cache local atomique PNG des logos `.webp`/`.png` dans `config/gtaradio/cache/icons/` (`webp-imageio` embarqué, fallback propre ARM64).
  * **36 langues incluses** : `fr_fr`, `fr_ca`, `en_us`, `en_gb`, `de_de`, `es_es`, `es_mx`, `it_it`, `pt_br`, `pt_pt`, `nl_nl`, `sv_se`, `no_no`, `da_dk`, `fi_fi`, `pl_pl`, `cs_cz`, `sk_sk`, `hu_hu`, `ro_ro`, `bg_bg`, `uk_ua`, `ru_ru`, `tr_tr`, `el_gr`, `hr_hr`, `vi_vn`, `id_id`, `th_th`, `ar_sa`, `he_il`, `hi_in`, `ja_jp`, `ko_kr`, `zh_cn`, `zh_tw`.

### Contrôles et Commandes

| Contrôle | Action |
| --- | --- |
| **Maintenir `Tab`** *(modifiable)* | Ouvrir la roue / le carrousel (masque la liste des joueurs en multi) ; relâcher pour valider |
| **`X`** *(modifiable)* | Couper / rétablir la radio (ou basculer `TURN OFF` / `TURN ON` dans GTA VI) |
| **`+` / `-`** *(pavé numérique, modifiable)* | Ajuster le volume radio |
| **`←` / `→` / Molette** | Naviguer entre les stations (`ZQSD`, sprint, saut & clic droit restent actifs !) |
| **`↑` / `↓`** *(carrousel GTA VI)* | Changer de jeu GTA à la volée |
| **Clic droit** *(roue ouverte)* | Transmis directement à l'action en jeu (manger, lancer, interagir) |
| **`/radio`** *(alias `/gtaradio`)* | `config`, `off`, `next`, `prev`, `mute`, `volume <0-100>`, `game <nom>`, `style <gta\|minecraft>`, `hud <toast\|always\|off>`, `reload`, `status` |
| **`/gtaradioserver`** *(OP niveau 2)* | `status`, `enable`, `disable`, `reload`, `sync`, `name <nom>`, `ui <gtav_wheel\|gtavi_carousel> [gta\|minecraft]`, `override <true\|false>`, `add <id> "<url>" <nom>`, `addlogo <id> "<logoUrl>"`, `remove <id>`, `list` |

Fichiers locaux dans `config/gtaradio/` : `gtaradio.m3u`, `settings.json` (écriture atomique + récupération `.bak`), `server_radio.json` (mode serveur), `self_radio/`, `custom_audio/` (+ `logos/`), `sounds/`, `cache/icons/`.

### Compilation

```bash
.\gradlew.bat build
```

### Crédits, Remerciements et Licence

* **Gros shoutout — Radios GTA open-source** : Un énorme merci à **[gtaradio.net](https://gtaradio.net/en)** pour la création et la maintenance des flux radio GTA gratuits et open-source utilisés dans la playlist `gtaradio.m3u` par défaut !
* **Polices embarquées (SIL Open Font License 1.1)** : `Barlow Condensed Bold` et `Plus Jakarta Sans Bold`.
* **Auteur** : [f65q4fffs](https://github.com/f65q4fffs).
* **Licence** : Le code est distribué sous licence **MIT** (voir [LICENSE](https://github.com/f65q4fffs/gta-radio/blob/main/LICENSE)). Les flux radio, musiques, noms de stations et logos restent la propriété de leurs ayants droit respectifs et de **[gtaradio.net](https://gtaradio.net/en)**.
