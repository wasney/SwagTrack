# SwagTrack — Field Swag Inventory for Samsung Galaxy

Native Android inventory app (Kotlin + Jetpack Compose + Material 3) styled for **Samsung One UI 9 / 9.5** and adaptively laid out for **Galaxy Z Fold 8**, **Galaxy S26 / S27 Ultra**, and **Galaxy Tab S10+** (including multi-window and Samsung DeX).

## Quick Install on Your Galaxy Devices
1. Copy [`SwagTrack-v1.0.0.apk`](SwagTrack-v1.0.0.apk) to your Galaxy Z Fold 8 and/or Galaxy Tab S10+ (via USB, Quick Share, or Google Drive).
2. Tap the `.apk` file in **My Files** and allow installing unknown apps for My Files / Drive if prompted.
3. Open **SwagTrack** — works 100% offline right away!

## 2-Minute Google Sheets Live Database & Drive Photo Backup Setup
Connect all of your Galaxy devices (Fold 8 + Tab S10+ + future S26/S27 Ultra) to the same live Google Sheet:
1. Open [sheets.new](https://sheets.new) and create a blank spreadsheet (e.g., `SwagTrack Inventory`).
2. Click **Extensions → Apps Script**, delete the starter code, and paste [`google-apps-script/SwagTrackSync.gs`](google-apps-script/SwagTrackSync.gs) (also bundled inside the app under **Sync → Copy Google Apps Script Code**).
3. Click **Deploy → New deployment → Web app**:
   - **Execute as**: `Me`
   - **Who has access**: `Anyone`
   - Click **Deploy**, authorize Sheets + Drive, and copy the Web App URL (ends in `/exec`).
4. In SwagTrack, go to **Sync**, paste the Web App URL, and tap **Test & Connect** → **Sync Now**.
5. SwagTrack automatically builds 4 formatted tabs (`Inventory`, `Reservations_IOUs`, `Activity_Log`, `Orders`), creates a **`SwagTrack Photos`** folder in Google Drive, renders `=IMAGE(...)` thumbnails right in your Sheet, and syncs any manual edits you make in Google Sheets right back to your devices!

## Importing Samsung Merch Store Orders
- **From Outlook for Android**: Save/Print your order confirmation email as a PDF and either **Share → SwagTrack** or tap **Orders → Import PDF** inside the app.
- **Or Paste Email Text**: Copy the email text in Outlook and tap **Orders → Paste Email**.
- Automatically extracts Order #, Date, Shipping method, SKUs, Colors, Sizes, Pack Multipliers (e.g., `2 × Packs of 20 → 40`), AND embedded product thumbnails!

## Building from Source
```bash
gradle testDebugUnitTest assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`
