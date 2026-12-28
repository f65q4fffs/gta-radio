# .rules/workflow-rules.md

## Commandes & Interdictions Strictes
- Prérequis : JDK `21` (`JAVA_HOME=C:\Users\user\.gradle\jdks\jdk-21.0.11+10` ; absent du `PATH` par défaut sur cette machine Windows).
- Build / Dev : `.\gradlew.bat build` (sortie `build/libs/GtaRadio-NeoForge-1.21.1-neoforge-1.0.0.jar`), `.\gradlew.bat runClient`, `.\gradlew.bat runServer`.
- `mod_version` dans `gradle.properties` doit rester un **SemVer pur** (ex. `1.0.0`) ; le préfixe `neoforge-` est ajouté uniquement pour l'archive dans `build.gradle`.
- `neoforge.mods.toml` est templatisé dans `src/main/templates/META-INF/` via `generateModMetadata` (`neoForge.ideSyncTask`).
- Toutes les dépendances externes (`jlayer`, `webp-imageio`) doivent être déclarées en `implementation`, `additionalRuntimeClasspath` (indispensable en dev NeoForge `1.21.1`) et `jarJar` avec plage bornée + `prefer`.
- Ne **pas** réintroduire de références `assets/gtaradio/sounds/*.ogg` dans `sounds.json` sans les fichiers `.ogg` correspondants (sinon 5 `FileNotFoundException` au chargement).
- **NE PAS** modifier de code avant validation explicite de l'utilisateur.
- **NE PAS** ajouter de dépendance sans validation explicite.
- **NE PAS** exécuter `git commit` / `git push` sans accord explicite de l'utilisateur.
- Auteur Git obligatoire : `f65q4fffs` / `ifrsh7binks@protonmail.ch`.
- Dépôt GitHub privé : `https://github.com/f65q4fffs/gta-radio`.

## Auto-Maintenance
1. Mets à jour cette fiche si une commande Gradle, un outil ou une règle Git change.
2. Documente tout bug de build ou de packaging (`jarJar`, dépendances audio/image) corrigé.
3. Enregistre toute nouvelle fiche `.rules/` créée dans `CONTEXT.md`.
