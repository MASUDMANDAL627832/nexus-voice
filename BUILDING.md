1. On github.com create a repository (Settings > Actions > General: any policy works, no actions are used).
2. Add file > Create new file: `.github/workflows/build.yml`, paste build.yml, commit.
3. Add file > Upload files: nexus.zip, commit. The build starts by itself (or Actions > Build APK > Run workflow).
4. When it is green, open Releases on the repo's main page and download app-debug.apk. Install it.
5. If Accessibility is greyed out: Settings > Apps > NEXUS Voice > menu > Allow restricted settings.
The signing key is fixed (app/nexus-debug.keystore), so newer builds install over older ones. It is public: for personal use only.
