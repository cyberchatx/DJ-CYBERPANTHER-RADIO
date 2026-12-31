# GitHub-Upload & Firebase-Checkliste (DJ CYBERPANTHER RADIO)

Beim Synchronisieren aus AI Studio werden manche Dateien aus Sicherheits- oder Filtergründen nicht automatisch übertragen:
1. `.github/workflows/build-apk-pages.yml` → die aktuelle Version liegt sichtbar unter **`ci/build-apk-pages.yml`**. Kopiere ihren Inhalt auf GitHub in `.github/workflows/build-apk-pages.yml`.
2. `gradle/wrapper/gradle-wrapper.jar` → **nicht nötig!** Der Workflow installiert **Gradle 9.3.1** automatisch.
3. `app/google-services.json` → lade deine `app/google-services.json` aus der Firebase Console (`dj-cyberpanther-radio`) herunter und speichere ihren Inhalt auf GitHub unter **Settings → Secrets and variables → Actions → New repository secret** als **`GOOGLE_SERVICES_JSON`** (oder lade sie direkt als `app/google-services.json` ins Repo hoch).
4. `TOMTOM_API_KEY` → optional als GitHub Secret für Live-Verkehrsdaten in der Schweiz.
5. **Firebase Google-Login (`KBDJCYBERPANTHER@gmail.com`):**
   - **Authentication → Sign-in method → Google** aktivieren.
   - **Project settings → Android-App (`com.aistudio.cyberpantherradio.vkbxqm`) → SHA-1 hinzufügen:**
     `94:8D:59:C8:B2:59:E8:B3:A3:28:38:AD:DA:77:58:1F:CB:1F:1D:91`
6. **GitHub Pages aktivieren:** `Settings → Pages → Source: GitHub Actions`.
