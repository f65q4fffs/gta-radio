# .rules/ui-styling.md

## Contraintes UI & Client
- **NE PAS** importer `net.minecraft.client.*`, `Screen`, `GuiGraphics` ou `RegisterKeyMappingsEvent` dans `GtaRadioMod.java` (crash `RuntimeDistCleaner` sur serveur dédié).
- L'entrée client est `@Mod(value = GtaRadioMod.MOD_ID, dist = Dist.CLIENT)` dans `src/main/java/com/gtaradio/client/GtaRadioClient.java` (avec `ModContainer` injecté pour `IConfigScreenFactory`, jamais `ModLoadingContext.get()`).
- **NE PAS** appeler `this.renderBackground(...)` manuellement **et** `super.render(...)` dans un `Screen` en 1.21.1 (double flou GPU par frame).
- **NE PAS** appeler `GuiGraphics.enableScissor(...)` dans un `PoseStack` translaté/scalé en espérant qu'il soit transformé : `enableScissor` attend **toujours** des coordonnées GUI racines.
- Toujours appeler `gui.flush()` avant de modifier `RenderSystem.setShaderColor(...)` ou de dessiner via `Tesselator`, et restaurer l'état (`setShaderColor(1,1,1,1)`, `enableCull()`, `disableBlend()`) dans un bloc `try / finally`.
- Toujours encadrer `gui.blit(ResourceLocation, ...)` par `RenderSystem.enableBlend()` / `defaultBlendFunc()` / `disableBlend()` sur les couches HUD.
- **NE PAS** coder de chaînes UI en dur : utiliser `Component.translatable("gtaradio....")` et maintenir la parité des clés dans les **12 fichiers** `src/main/resources/assets/gtaradio/lang/*.json`. Toujours passer `Locale.ROOT` à `toLowerCase(Locale.ROOT)`.
- **Logos de stations** : ne jamais rogner en cercle (`circleCrop`) dans `RadioIconCache`. Enregistrer explicitement `WebPImageReaderSpi` au boot (requis sous `ModuleClassLoader` `jarJar`), attraper `Throwable` (fallback ARM64), limiter le téléchargement à `4 Mo` et écrire en cache de façon atomique (`.tmp` → `.png`).
- **Touches & mouvement** : utiliser `KeyConflictContext.IN_GAME` sur tous les `KeyMapping` et `KeyBindings.isPhysicallyDown(...)` pour éviter `GLFW_INVALID_ENUM`. Ne pas capturer `WASD`/`Space` dans les overlays radio ; synchroniser les touches mouvement via `MovementInputHelper` (`ClientTickEvent.Pre`) + `KeyMapping.setAll()` dans `removed()`.
- **HUD & styles** : `Radio Off` toujours à l'index `0` (6h). Double style `gta` / `minecraft` sur roue GTA V, carrousel GTA VI et HUD.

## Auto-Maintenance
1. Mets à jour cette fiche si une convention UI, un piège Blaze3D/GLFW ou une règle `Dist.CLIENT` change.
2. Documente tout bug de rendu/HUD/roue corrigé avec sa règle de non-régression.
3. Enregistre toute nouvelle fiche `.rules/` créée dans `CONTEXT.md`.
