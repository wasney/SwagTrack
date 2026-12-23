### SwagTrack v1.1.0

#### What's New
- **In-App GitHub Releases Updater (inspired by SiteVault):**
  - **Auto-check for updates** toggle (checks once per launch when enabled and shows a clean One UI 9.5 bottom sheet when a newer release is posted).
  - **Include Beta versions** opt-in toggle so you or coworkers can test pre-release `-beta` builds early while everyone else stays on Official releases.
  - **Browser-based APK download** (`ACTION_VIEW`) avoids Play Protect / Samsung Auto Blocker "dropper" warnings, and persistent signing (`swagtrack.jks`) ensures seamless **in-place updates** with all local inventory, photos, IOUs, and Google Sheet settings preserved.
  - **Update badge** on the Settings tab whenever a newer release is available.
- **Share with Coworkers:** One-tap **Share App Download Link** button in **Settings** pointing straight to the latest GitHub Release.
- **Automated CI/CD:** Added GitHub Actions workflow (`.github/workflows/build-apk.yml`) to run unit tests, Android Lint, build signed release APKs with SHA-256 checksums, and auto-publish GitHub Releases (automatically tagging `-beta`/`-alpha`/`-rc` versions as Pre-releases).
- **Quality & Polish:** Resolved Android Lint `AppLinkUrlError` on PDF `ACTION_VIEW` intent filter, added JVM unit tests for SemVer/beta update channel filtering and merged PDFBox table parsing.
