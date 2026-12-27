# .rules/ui-styling.md

## Contraintes UI & Client
- **NE PAS** importer `net.minecraft.client.*`, `Screen`, `GuiGraphics` ou `RegisterKeyMappingsEvent` dans `GtaRadioMod.java` (isolation stricte `Dist.CLIENT` pour éviter tout crash sur serveur dédié via `RuntimeDistCleaner`).
- Utiliser une classe d'entrée client dédiée (`@Mod(value = GtaRadioMod.MOD_ID, dist = Dist.CLIENT)` ou guard `FMLEnvironment.dist == Dist.CLIENT`).
- **NE PAS** coder de chaînes UI en dur : utiliser `Component.translatable("gtaradio....")` et synchroniser `src/main/resources/assets/gtaradio/lang/fr_fr.json` et `en_us.json`.
- **Logos de stations** : `gtaradio.m3u` contient des logos distants en `.webp` (GTA V, GTA VI) et `.png` (autres GTA). `NativeImage.read()` ne supporte pas nativement `.webp` → cache local (`config/gtaradio/cache/icons/`) + conversion/décodage validé avant ajout de dépendance.
- **Fidélité roue GTA V** :
  - Fond : flou gaussien plein écran (pas de disque opaque ni de secteurs colorés).
  - Icônes : disques gris foncé translucides (~50% opacité) ; sélectionnée = 100% opacité + anneau bleu GTA (`#4E8DD8`).
  - `Radio Off` positionné à **6h** (en bas), ordre horaire fidèle à GTA V.
  - Centre minimaliste : nom blanc avec fin contour noir + titre/artiste en dessous.
  - Touche par défaut : `Tab` maintenu.
- **HUD toast** : position **haut-centre** façon GTA V, durée **3 secondes** au changement de station.
- **Sons UI & feedback** : événements `ui_hover`, `ui_select`, `ui_open`, `ui_close`, `radio_static` avec modes `gta` / `default` / `off` (volume dédié dans la config).

## Auto-Maintenance
1. Mets à jour cette fiche si une convention UI, un format d'icône, un son d'interface ou un piège `Dist.CLIENT` change.
2. Documente tout bug de rendu/HUD/roue corrigé avec sa règle de non-régression.
3. Enregistre toute nouvelle fiche `.rules/` créée dans `CONTEXT.md`.
