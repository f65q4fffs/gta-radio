# Changelog

All NeoForge releases use the `neoforge-` prefix for JAR and release naming while keeping pure SemVer (`1.0.0`) inside `neoforge.mods.toml`.

---

## neoforge-1.0.0

### English

First stable release of **GTA Radio** for **Minecraft 1.21.1 (NeoForge 21.1.234)**!

#### Added
- **GTA V Radio Wheel**
  - **Story (18 stations)** and **Online (26 stations)** modes selectable in settings, including `Soulwax FM` in its official position.
  - Official clockwise order with **Radio Off** locked at 6 o'clock across all 8 GTA games.
  - Native `128×128` sprite scaling with optical centering offsets; full-bleed **K.U.L.T. 99.1 FM** and **Still Slipping Los Santos**.
  - Integrated monochrome **Settings** (gear) and **Select Radio** (`2×2` grid) utility badges (reorderable and hideable in Station Manager).
  - Adjustable wheel size (`50%–130%`) and crisp TrueType 3-line center display (Station Name, Artist, Track Title).
- **GTA VI Top Radio Carousel**
  - Top-anchored 5-tile carousel with anti-aliased vector rounded keycaps, vector arrows (`▲▼` / `◀▶`), and rounded progress bar with flush thumb.
  - Interactive left rail: **`SETTINGS`**, **`RADIO`** (visual game selector), and **`MY RADIO`** (Custom Radio Studio).
  - Zero-shift **OFF / ON** toggle (`X` keybind by default, AZERTY-friendly) dimming all tiles while keeping the active station selected.
  - Quick game switching (`↑` / `↓`) and adjustable carousel size (`50%–130%`).
- **8 GTA Games & 10 Bundled Logos**
  - Unified `.m3u` / `.m3u8` playlist powered by open-source streams from **[gtaradio.net](https://gtaradio.net/en)** (`GTA VI`, `GTA V`, `GTA IV`, `GTA Vice City Stories`, `GTA Liberty City Stories`, `GTA San Andreas`, `GTA Vice City`, `GTA III`).
  - Crisp `256×256` bundled emblems for all 8 GTA games (standalone gradient `VI`), **My Radio** (neon vinyl), and **Server Radio**.
- **Seamless Gameplay While Open**
  - Full movement support via `MovementInputUpdateEvent` (walk, sprint, jump, sneak, steer vehicles/boats) while browsing stations.
  - **Right-click pass-through** (eat, throw eggs/ender pearls, block, interact with blocks/entities) without closing or reopening the wheel.
  - Anti-reopen lock and automatic multiplayer `TAB_LIST` hiding while open.
- **Dual UI Styles (`GTA` & `Minecraft`)**
  - **GTA style**: bundled SIL OFL TrueType fonts (**Barlow Condensed Bold** & **Plus Jakarta Sans Bold**, `oversample 6.0`) with smooth black outline.
  - **Minecraft style**: native bitmap font with drop shadow and beveled `#8B8B8B` inventory-slot square badges.
- **Custom Radio Studio (`My Radio`)**
  - Choose **GTA V Wheel** or **GTA VI Carousel** layout for your custom pack.
  - Mix stations from any of the 8 GTA games (with live **Play / Stop preview** + animated equalizer), custom HTTP/HTTPS streams, and local **MP3 / OGG / WAV** playlists.
  - Native Windows drag & drop for `.mp3` / `.ogg` / `.wav` (audio), `.png` / `.jpg` / `.webp` (logos), and `.m3u` / `.m3u8` (batch import).
  - Vertical drag & drop reordering and swipe-left-to-trash with 5-second **Undo**.
- **Single-Column Station Manager**
  - Vertical drag & drop reordering (`Radio Off` locked at row 0) with insertion indicator and auto-scroll.
  - Horizontal swipe (or `ON`/`OFF` pill) to disable/re-enable with slide animation into the greyed-out **Disabled** section, plus **Reset all**.
- **Visual HUD Editor & Always-On Mode**
  - Drag & drop positioning with center-snap guides and mouse-wheel resize (`50%–200%`).
  - Modes (`3 seconds`, `Always on`, `Hidden`), font (`Auto`, `GTA Condensed`, `GTA Sans`, `Minecraft`), layout (**Stacked** / **Compact**), alignment, optional dark rounded card background, logo toggle, and track title marquee.
- **Optional Multiplayer Server Mode**
  - 100% optional on both client and server (`PayloadRegistrar.optional()`, `displayTest="IGNORE_ALL_VERSION"`).
  - Configurable `config/gtaradio/server_radio.json` (`enabled`, `serverName`, `uiLayout`, `uiStyle`, `allowPlayerOverride`, `stations[]`) synced on join and live via OP command `/gtaradioserver`; solo settings restored automatically on disconnect.
- **Hardened Audio Engine & UI Sounds**
  - Live HTTP/HTTPS **MP3** (`JLayer`) & **OGG** (`JOrbisAudioStream`) streaming with manual cross-protocol redirects, backoff reconnect, live ICY `StreamTitle` metadata, corrupt-frame tolerance, and immediate socket cleanup.
  - **Self Radio** & local playlists (`.mp3`, `.ogg`, `.wav`, symlinks) with clean `line.drain()` endings.
  - Synced to Minecraft **Master × Music** volume (with software PCM gain fallback), pauses vanilla music while active, **keeps playing on the Esc pause menu by default** (toggleable in Audio).
  - 3 UI sound modes (`gta` soft built-in ticks/static or custom `sounds/*.ogg|*.wav`, `default`, `off`).
- **36 Languages & Custom Mod Icon**
  - Full localization across **36 official Minecraft languages** (`155` synchronized keys each).
  - Hand-crafted GTA V-inspired radio wheel mod icon (`256×256` RGBA).
  - Flat dark sidebar Settings screen (`Games / General / Audio / Interface / Stations...`) that keeps music playing while open.

#### Credits
- Open-source GTA radio streams and station assets: **[gtaradio.net](https://gtaradio.net/en)**
- Bundled fonts (SIL OFL 1.1): `Barlow Condensed Bold`, `Plus Jakarta Sans Bold`

### Français

Première version stable de **GTA Radio** pour **Minecraft 1.21.1 (NeoForge 21.1.234)** !

#### Ajouts
- **Roue des radios GTA V**
  - Modes **Histoire (18 stations)** et **Online (26 stations)** sélectionnables dans les réglages, incluant `Soulwax FM` à sa position officielle.
  - Ordre horaire officiel avec **Radio Off** verrouillée à 6h sur les 8 jeux GTA.
  - Mise à l'échelle native `128×128` avec micro-décalages optiques ; **K.U.L.T. 99.1 FM** et **Still Slipping Los Santos** en plein-bord.
  - Ronds utilitaires monochromes **Réglages** (engrenage) et **Choisir Radio** (grille `2×2`) intégrés, réordonnables et masquables dans le gestionnaire de stations.
  - Taille réglable (`50 %–130 %`) et affichage central TrueType net sur 3 lignes (Station, Artiste, Titre).
- **Carrousel radio GTA VI (haut d'écran)**
  - Bandeau 5 pochettes avec boutons vectoriels arrondis lissés, flèches vectorielles (`▲▼` / `◀▶`) et barre arrondie à curseur blanc aligné.
  - Rail gauche interactif : **`SETTINGS`**, **`RADIO`** (sélecteur visuel de jeux) et **`MY RADIO`** (Studio Radio Perso).
  - Bascule **OFF / ON** sans décalage (touche `X` par défaut, compatible AZERTY) qui grise toutes les pochettes en conservant la station sélectionnée.
  - Changement rapide de jeu (`↑` / `↓`) et taille réglable (`50 %–130 %`).
- **8 jeux GTA & 10 logos embarqués**
  - Playlist `.m3u` / `.m3u8` unifiée alimentée par les flux open-source de **[gtaradio.net](https://gtaradio.net/en)** (`GTA VI`, `GTA V`, `GTA IV`, `GTA Vice City Stories`, `GTA Liberty City Stories`, `GTA San Andreas`, `GTA Vice City`, `GTA III`).
  - Logos `256×256` nets pour les 8 jeux GTA (logo `VI` dégradé seul), **Ma Radio** (vinyle néon) et **Server Radio**.
- **Jouabilité fluide roue ouverte**
  - Déplacements complets via `MovementInputUpdateEvent` (marcher, courir, sauter, sneak, diriger bateaux/véhicules).
  - **Clic droit transmis au jeu** (manger, lancer œufs/ender pearls, bloquer, interagir avec blocs/entités) sans fermer ni rouvrir la roue.
  - Verrou anti-réouverture et masquage automatique de la liste `TAB_LIST` en multijoueur.
- **Deux styles d'interface (`GTA` & `Minecraft`)**
  - **Style GTA** : vraies polices TrueType SIL OFL (**Barlow Condensed Bold** & **Plus Jakarta Sans Bold**, `oversample 6.0`) avec contour noir lissé.
  - **Style Minecraft** : police bitmap native avec ombre et slots carrés gris `#8B8B8B` biseautés.
- **Studio Radio Personnalisée (`Ma Radio`)**
  - Choix d'interface **Roue GTA V** ou **Carrousel GTA VI** pour votre pack perso.
  - Mélange de stations des 8 jeux GTA (avec **préécoute Play / Stop** + égaliseur animé), flux HTTP/HTTPS personnalisés et playlists locales **MP3 / OGG / WAV**.
  - Glisser-déposer Windows natif pour `.mp3` / `.ogg` / `.wav` (audio), `.png` / `.jpg` / `.webp` (logos) et `.m3u` / `.m3u8` (import en lot).
  - Tri vertical par glisser-déposer et glisser vers la gauche vers la corbeille avec bouton **Annuler** pendant `5 s`.
- **Gestionnaire de stations en 1 colonne**
  - Tri vertical par glisser-déposer (`Radio Off` verrouillée en ligne 0) avec barre d'insertion et auto-scroll.
  - Glisser sur le côté (ou pastille `OUI`/`NON`) pour désactiver/réactiver avec animation vers la section grisée **Désactivées**, et bouton **Remise à zéro**.
- **Éditeur visuel du HUD & mode permanent**
  - Glisser-déposer avec magnétisme au centre et redimensionnement à la molette (`50 %–200 %`).
  - Modes (`3 secondes`, `Permanent`, `Masqué`), police (`Auto`, `GTA Condensed`, `GTA Sans`, `Minecraft`), disposition (**Empilé** / **Compact**), alignement, fond carte sombre arrondi optionnel, affichage logo et marquee des titres longs.
- **Mode Serveur multijoueur optionnel**
  - 100 % optionnel côté client et serveur (`PayloadRegistrar.optional()`, `displayTest="IGNORE_ALL_VERSION"`).
  - Fichier `config/gtaradio/server_radio.json` (`enabled`, `serverName`, `uiLayout`, `uiStyle`, `allowPlayerOverride`, `stations[]`) synchronisé à la connexion et en live via la commande OP `/gtaradioserver` ; restauration automatique des réglages solo à la déconnexion.
- **Moteur audio renforcé & sons UI**
  - Streaming HTTP/HTTPS **MP3** (`JLayer`) & **OGG** (`JOrbisAudioStream`) avec redirections cross-protocole, reconnexion automatique avec backoff, métadonnées ICY `StreamTitle`, tolérance aux frames corrompues et fermeture immédiate des sockets.
  - **Self Radio** et playlists locales (`.mp3`, `.ogg`, `.wav`, symlinks) avec fin propre (`line.drain()`).
  - Volume calqué sur **Principal × Musique** de Minecraft (avec gain PCM logiciel de secours), pause de la musique vanilla pendant la lecture, **lecture maintenue dans le menu Échap par défaut** (désactivable dans Audio).
  - 3 modes de sons UI (`gta` sons tactiles discrets intégrés ou fichiers `sounds/*.ogg|*.wav`, `default`, `off`).
- **36 langues & icône du mod**
  - Traduction complète dans **36 langues officielles Minecraft** (`155` clés synchronisées chacune).
  - Icône roue radio inspirée de GTA V (`256×256` RGBA).
  - Écran de réglages sombre moderne à barre latérale (`Jeux / Général / Audio / Interface / Stations...`) sans couper la musique.

#### Crédits
- Flux radio GTA open-source et logos : **[gtaradio.net](https://gtaradio.net/en)**
- Polices embarquées (SIL OFL 1.1) : `Barlow Condensed Bold`, `Plus Jakarta Sans Bold`
