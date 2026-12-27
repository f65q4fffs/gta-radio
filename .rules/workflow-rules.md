# .rules/workflow-rules.md

## Commandes & Interdictions Strictes
- Prérequis : JDK `21` (`JAVA_HOME=C:\Users\user\.gradle\jdks\jdk-21.0.11+10` ; absent du `PATH` par défaut sur cette machine Windows).
- Build / Dev : `gradle build` / `gradle runClient` / `gradle runServer` (Gradle `9.2.1` en cache local dans `C:\Users\user\.gradle\wrapper\dists\`).
- `mod_version` dans `gradle.properties` doit rester un **SemVer pur** (ex. `1.0.0`).
- **NE PAS** modifier de code avant validation explicite de l'utilisateur.
- **NE PAS** ajouter de dépendance sans validation explicite.
- **NE PAS** exécuter `git commit` / `git push` sans accord explicite de l'utilisateur.
- Auteur Git obligatoire : `f65q4fffs` / `ifrsh7binks@protonmail.ch`.
- Dépôt GitHub privé : `https://github.com/f65q4fffs/gta-radio`.

## Auto-Maintenance
1. Mets à jour cette fiche si une commande Gradle, un outil ou une règle Git change.
2. Documente tout bug de build ou de packaging (`jarJar`, dépendances audio/image) corrigé.
3. Enregistre toute nouvelle fiche `.rules/` créée dans `CONTEXT.md`.
