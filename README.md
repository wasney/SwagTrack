# SwagTrack — Field Swag Inventory for Samsung Galaxy

Native Android inventory app (Kotlin + Jetpack Compose + Material 3) styled for **Samsung One UI 9 / 9.5** and adaptively laid out for **Galaxy Z Fold 8**, **Galaxy S26 / S27 Ultra**, and **Galaxy Tab S10+** (including multi-window and Samsung DeX).

## Download & Install (For You & Coworkers)
1. Open the [**Latest SwagTrack Release**](https://github.com/wasney/SwagTrack/releases/latest) on your Android device and download `SwagTrack-v*-release.apk`.
2. Tap the finished download in your browser / **My Files** and allow installing unknown apps if prompted.
3. Open **SwagTrack** — works 100% offline right away!

## Auto-Updates & Beta Channel
SwagTrack uses a SiteVault-inspired **GitHub Releases** updater inside **Settings → App Updates**:
- **Auto-check for updates** — automatically checks once per launch for newer builds (enabled by default).
- **Include Beta versions** — opt in to pre-release `-beta` builds before they roll out to Official releases.
- Updates download safely through your browser and install **in-place** over your current app (all inventory counts, photos, IOUs, and Google Sheet sync settings stay intact).
- Use **Settings → Share with Coworkers → Share App Download Link** to send the latest release link to teammates.

## Features
- **One UI 9 / 9.5 Adaptive UI:** Galaxy Dynamic Color Palette support, pure OLED black dark theme, 26dp Focus Block cards, floating frosted pill bottom bar on phones, collapsible left navigation rail / drawer on foldables & tablets (1 / 2 / 3-column inventory grid).
- **4-Bucket Swag Tracking:** Separate **In Car**, **Garage Available**, **Reserved**, and **Incoming** quantities with camera/gallery photo attachments and quick Load / Give / IOU / Return actions.
- **Optional Logging:** Give out items fast with zero typing, or optionally attach a **Note** (e.g., contest winners) or flag **Needs Follow-Up** (e.g., community fair/offsite event supplies).
- **IOUs & Reserved Pipeline:** Track field promises through **IOU • Pull at Home → Sticky-Noted in Garage → Loaded in Car → Delivered**.
- **Samsung Merch Store Order Importer:** Import directly from Outlook PDFs (**Share → SwagTrack** or **Orders → Import PDF**) or pasted confirmation email text — auto-extracts SKUs, colors, sizes, multi-pack counts (e.g., `2 × Packs of 20 → 40`), and embedded product thumbnails.

## 2-Minute Google Sheets Live Database & Drive Photo Backup Setup
Connect all of your Galaxy devices (Fold 8 + Tab S10+ + future S26/S27 Ultra) to the same live Google Sheet:
1. Open [sheets.new](https://sheets.new) and create a blank spreadsheet (e.g., `SwagTrack Inventory`).
2. Click **Extensions → Apps Script**, delete the starter code, and paste [`google-apps-script/SwagTrackSync.gs`](google-apps-script/SwagTrackSync.gs) (also bundled inside the app under **Settings → Copy Google Apps Script Code**).
3. Click **Deploy → New deployment → Web app**:
   - **Execute as**: `Me`
   - **Who has access**: `Anyone`
   - Click **Deploy**, authorize Sheets + Drive, and copy the Web App URL (ends in `/exec`).
4. In SwagTrack, go to **Settings**, paste the Web App URL, and tap **Test & Connect** → **Sync Now**.
5. SwagTrack automatically builds 4 formatted tabs (`Inventory`, `Reservations_IOUs`, `Activity_Log`, `Orders`), creates a **`SwagTrack Photos`** folder in Google Drive, renders `=IMAGE(...)` thumbnails right in your Sheet, and syncs any manual edits you make in Google Sheets right back to your devices!

## Building & Releasing
```bash
./gradlew testDebugUnitTest lintDebug assembleRelease
```
Signed release APK output: `app/build/outputs/apk/release/SwagTrack-v<version>-release.apk`

Tagging a commit with `v*` (e.g., `v1.2.0` or `v1.2.0-beta.1`) automatically runs GitHub Actions (`.github/workflows/build-apk.yml`) to test, lint, build, generate `.sha256`, and publish the GitHub Release (automatically marked Pre-release for `-beta` / `-alpha` / `-rc` / `-pre` tags).
