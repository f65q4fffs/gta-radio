# GTA Radio (NeoForge)

## English

**GTA Radio** brings the iconic **Grand Theft Auto V** radio wheel and the **Grand Theft Auto VI** top-screen radio carousel directly into **Minecraft** (**NeoForge 1.21.1**), powered by a unified **`.m3u` / `.m3u8`** playlist and local **Self Radio** MP3 playback.

### Supported Versions

| Minecraft | Loader | Status | Latest | Branch |
| --- | --- | --- | --- | --- |
| **1.21.1** | NeoForge | Beta | `1.0.0` | `beta` |

### Description

Hold a key (`Tab` by default) to open the **GTA V radio wheel** (or the **GTA VI top carousel** when GTA VI is selected as the active game) over a blurred gameplay backdrop. Release the key to tune in live to GTA radio streams via Icecast/MP3 or your own local MP3 collection through **Self Radio**.

### Features

* **GTA V Radio Wheel**
  * **Story (18 stations)** and **Online (26 stations)** modes selectable in the settings.
  * Official clockwise GTA V wheel ordering starting from **Radio Off** at 6 o'clock.
  * Native `128×128` sprite scaling with optical centering offsets — no stretched or clipped logos.
  * **K.U.L.T. 99.1 FM** and **Still Slipping Los Santos** rendered full-edge without a grey rim, matching in-game visuals.
  * Clean 3-line center display: **Station Name**, **ARTIST (uppercase)**, and **Track Title**.
* **GTA VI Top Radio Carousel**
  * Anchored at the top of the screen with 5 square station tiles.
  * Toggle **OFF/ON** (`X` or click) keeps the current station selected and dims all tiles with an `OFF` indicator and **zero layout shift**.
  * Flat progress bar with exact-height white thumb, double-stroked chevron arrows, symmetrical left rail (`VEHICLE / RADIO / ON DEMAND` with `↕`), and keyboard keycap hints.
* **Two UI Styles (`GTA` & `Minecraft`)**
  * **GTA style**: faithful condensed typography with crisp 4-way black outline and translucent circular discs / rounded white keycaps.
  * **Minecraft style**: native Minecraft font with drop shadow, beveled `#8B8B8B` inventory-slot square badges (no overlap), and classic square GUI elements.
* **Audio & Integration**
  * Background HTTP MP3/Icecast streaming with live **ICY `StreamTitle`** metadata extraction (embedded `JLayer`).
  * Radio volume linked directly to Minecraft's **Master × Music** sliders (toggleable).
  * Automatically pauses vanilla Minecraft music while the radio is playing.
  * **Self Radio**: drop local `.mp3` files into `config/gtaradio/self_radio/` for shuffled continuous playback.
  * **3 UI sound modes**: `gta` (custom `.wav`/`.ogg` packs), `default` (subtle Minecraft click fallback), and `off`.
* **HUD & Customization**
  * **3 HUD modes**: **3-second toast**, **Always on (smooth scrolling marquee for long titles)**, or **Hidden**.
  * **Station Manager screen**: show/hide individual stations, reorder them with `▲` / `▼`, or reset to the official GTA order.
  * Unified **`gtaradio.m3u`** multi-game support via `group-title` (GTA III, Vice City, San Andreas, LCS, VCS, IV, V, VI).
  * Automatic async downloading and PNG caching of remote `.webp` / `.png` station logos in `config/gtaradio/cache/icons/` (embedded `webp-imageio`).
  * **2 languages included**: `en_us`, `fr_fr`.

### Controls & Configuration

* **Hold `Tab`** *(rebindable)* - Open the radio wheel (GTA V) or top carousel (GTA VI); release to confirm.
* **`M`** *(rebindable)* - Mute / Unmute radio (or toggle `OFF` / `ON` in GTA VI carousel).
* **`+` / `-`** *(Numpad, rebindable)* - Adjust radio volume multiplier.
* **`A` / `D` or `←` / `→` / Mouse Wheel** - Navigate stations in the carousel/wheel.
* **`X` or `Space`** *(GTA VI carousel)* - Toggle `TURN OFF` / `TURN ON`.
* **Mods → GTA Radio → Config** - Full in-game settings screen (active game, Story/Online, UI style, HUD mode, sound mode, MC Music link, Self Radio, station manager, M3U reload).

Local files are stored in `config/gtaradio/`:
* `gtaradio.m3u` — unified playlist (`#EXTINF` with `group-title` and `tvg-logo`).
* `settings.json` — user settings, hidden stations, and custom order.
* `self_radio/` — local `.mp3` files for **Self Radio**.
* `sounds/` — optional custom `.wav` UI sounds (`ui_open`, `ui_close`, `ui_hover`, `ui_select`, `radio_static`).
* `cache/icons/` — automatically cached `.png` station logos.

### Credits, Shoutout & License

* **Big Shoutout — Open-Source GTA Radio Streams**: Huge thanks to **[gtaradio.net](https://gtaradio.net/en)** for creating and maintaining the free, open-source GTA radio streams and station assets powering the default `gtaradio.m3u` playlist!
* **Author**: [f65q4fffs](https://github.com/f65q4fffs).
* **License**: Code is distributed under the **MIT License**. Radio streams, station names, and logos belong to their respective owners and **[gtaradio.net](https://gtaradio.net/en)**.

---

## Français

**GTA Radio** intègre la célèbre roue des radios de **Grand Theft Auto V** ainsi que le bandeau carrousel de **Grand Theft Auto VI** directement dans **Minecraft** (**NeoForge 1.21.1**), pilotés par une playlist unifiée **`.m3u` / `.m3u8`** et un support local **Self Radio** (`.mp3`).

### Versions supportées

| Minecraft | Loader | Statut | Dernière | Branche |
| --- | --- | --- | --- | --- |
| **1.21.1** | NeoForge | Bêta | `1.0.0` | `beta` |

### Description

Maintenez une touche (`Tab` par défaut) pour ouvrir la **roue des radios GTA V** (ou le **carrousel haut d'écran GTA VI** lorsque GTA VI est sélectionné) sur un fond de jeu flouté. Relâchez la touche pour lancer le flux radio en direct (Icecast/MP3) ou écouter vos propres MP3 locaux via **Self Radio**.

### Fonctionnalités

* **Roue des radios GTA V**
  * Modes **Histoire (18 stations)** et **Online (26 stations)** sélectionnables dans les réglages.
  * Ordre horaire officiel GTA V en partant de **Radio Off** à 6h.
  * Mise à l'échelle native `128×128` avec micro-décalages optiques — aucun logo étiré ni rogné.
  * **K.U.L.T. 99.1 FM** et **Still Slipping Los Santos** en plein-bord sans liseré gris, fidèles au jeu.
  * Affichage central propre sur 3 lignes : **Nom de la station**, **ARTISTE (majuscules)** et **Titre de la chanson**.
* **Carrousel radio GTA VI (haut d'écran)**
  * Ancré en haut de l'écran avec 5 pochettes carrées.
  * Le mode **OFF/ON** (`X` ou clic) garde la station courante sélectionnée, grise toutes les pochettes, affiche `OFF` sous le nom et ne provoque **aucun décalage d'interface**.
  * Barre plate avec curseur blanc de la même hauteur exacte, chevrons double-tracé, rail gauche symétrique (`VEHICLE / RADIO / ON DEMAND` avec touche `↕`) et indications clavier.
* **Deux styles d'interface (`GTA` et `Minecraft`)**
  * **Style GTA** : typographie condensée avec fin contour noir 4 directions, disques circulaires translucides / keycaps blancs.
  * **Style Minecraft** : police native du jeu avec ombre, slots carrés gris d'inventaire `#8B8B8B` biseautés (sans chevauchement) et éléments GUI carrés.
* **Audio & Intégration**
  * Streaming HTTP MP3/Icecast en arrière-plan avec extraction temps réel des titres **`StreamTitle` ICY** (`JLayer` embarqué).
  * Volume des radios calqué sur les réglages **Principal × Musique** de Minecraft (désactivable).
  * Met en pause la musique vanilla de Minecraft tant que la radio tourne.
  * **Self Radio** : déposez vos `.mp3` locaux dans `config/gtaradio/self_radio/` pour une lecture aléatoire en continu.
  * **3 modes de sons UI** : `gta` (packs `.wav`/`.ogg` personnalisés), `default` (clic Minecraft discret) et `off`.
* **HUD & Personnalisation**
  * **3 modes HUD** : **3 secondes**, **Permanent (défilement fluide des titres longs)** ou **Masqué**.
  * **Gestionnaire de stations** : afficher/masquer chaque station, changer l'ordre avec `▲` / `▼` ou réinitialiser l'ordre GTA.
  * Support multi-jeux unifié dans **`gtaradio.m3u`** via `group-title` (GTA III, Vice City, San Andreas, LCS, VCS, IV, V, VI).
  * Téléchargement asynchrone et mise en cache locale en PNG des logos `.webp` / `.png` dans `config/gtaradio/cache/icons/` (`webp-imageio` embarqué).
  * **2 langues incluses** : `fr_fr`, `en_us`.

### Contrôles et Configuration

* **Maintenir `Tab`** *(modifiable)* - Ouvrir la roue (GTA V) ou le carrousel (GTA VI) ; relâcher pour valider.
* **`M`** *(modifiable)* - Couper / rétablir la radio (ou basculer `OFF` / `ON` dans GTA VI).
* **`+` / `-`** *(pavé numérique, modifiable)* - Ajuster le volume radio.
* **`A` / `D` ou `←` / `→` / Molette** - Naviguer entre les stations.
* **`X` ou `Espace`** *(carrousel GTA VI)* - Basculer `TURN OFF` / `TURN ON`.
* **Mods → GTA Radio → Config** - Écran de réglages complet en jeu (jeu actif, Histoire/Online, style d'interface, mode HUD, sons UI, lien Musique MC, Self Radio, gestionnaire de stations, rechargement M3U).

Fichiers locaux dans `config/gtaradio/` :
* `gtaradio.m3u` — playlist unifiée (`#EXTINF` avec `group-title` et `tvg-logo`).
* `settings.json` — paramètres, stations masquées et ordre personnalisé.
* `self_radio/` — vos fichiers `.mp3` locaux pour **Self Radio**.
* `sounds/` — sons UI `.wav` optionnels (`ui_open`, `ui_close`, `ui_hover`, `ui_select`, `radio_static`).
* `cache/icons/` — logos mis en cache automatiquement en `.png`.

### Crédits, Remerciements et Licence

* **Gros shoutout — Radios GTA open-source** : Un énorme merci à **[gtaradio.net](https://gtaradio.net/en)** pour la création et la maintenance des flux radio GTA gratuits et open-source utilisés dans la playlist `gtaradio.m3u` par défaut !
* **Auteur** : [f65q4fffs](https://github.com/f65q4fffs).
* **Licence** : Le code est distribué sous licence **MIT**. Les flux radio, noms de stations et logos appartiennent à leurs propriétaires respectifs et à **[gtaradio.net](https://gtaradio.net/en)**.
