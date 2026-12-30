# GaadiChahiye — Firebase Spark Deployment Guide

- **Firebase Project:** `gaadichahiye-pushp` (`projectNumber`: `1038774348805`)
- **Hosting URL:** https://gaadichahiye-pushp.web.app
- **GitHub Repository:** https://github.com/pushpendrarait/gaadichahiye
- **Android Release APK:** https://gaadichahiye-pushp.web.app/downloads/gaadichahiye-testing.apk (`302` redirect to GitHub Release `v1.0.0-qa`)
- **Plan:** Firebase Spark Free Tier (Auth Email/Password + Cloud Firestore `(default)` + Firebase Hosting)

## 1. Prerequisites
- Node.js `v20+` (`v24.14.1` verified)
- Firebase CLI `15.24.0+` signed in (`firebase login`)
- JDK 17 (`C:\Users\pushp\.jdks\corretto-17.0.4.1`) & Android SDK (`compileSdk 36`, `targetSdk 35`)
- `uv` Python runner (`0.11.2+`) for `factory_cli.py`

## 2. Deploy Auth, Firestore & Hosting
```powershell
cd C:\Users\pushp\googlews\gaadichahiye
firebase deploy --only auth,firestore,hosting --project gaadichahiye-pushp --non-interactive
```
- `firebase.json` enables `"auth": { "providers": { "emailPassword": true } }` (Spark-safe — no Blaze Identity Platform call).
- Deploys `firestore.rules` (Rules v2) and 8 composite indexes from `firestore.indexes.json`.
- Hosts `hosting/` static zero-bundler SPA using Firebase Web SDK `v11.6.0` ES modules.

## 3. Seed Demo Data (Idempotent)
```powershell
node scripts/seed-firebase.cjs
```
Default mode preserves non-seed users/vehicles (`--reset` wipes collections and non-seed Auth users). Uses local `firebase-tools` OAuth credentials (`no serviceAccountKey.json`).

Seeded demo accounts (PIN: `123456`):
- Owners (`ROLE_OWNER`): `9820011001` (Rajesh Sharma), `9820011002` (Vikram Patil), `9820011003` (Suresh Reddy)
- Customer (`ROLE_CUSTOMER`): `9810099001` (Priya Nair)

## 4. Build & Publish Android Testing APK
```powershell
cd C:\Users\pushp\googlews\gaadichahiye\android
$env:JAVA_HOME = "C:\Users\pushp\.jdks\corretto-17.0.4.1"
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
```
Copy `android/app/build/outputs/apk/debug/app-debug.apk` as `gaadichahiye-testing.apk` and publish via GitHub Releases (Spark Hosting rejects static `.apk` uploads):
```powershell
uv run C:\Users\pushp\.gemini\config\skills\multi-agent-app-factory\scripts\factory_cli.py github-release `
  --slug gaadichahiye `
  --tag v1.0.0-qa `
  --apk-path <path>\gaadichahiye-testing.apk `
  --output <path>\release-result.json
```
Current published release artifact (`v1.0.0-qa`):
- **Asset URL:** https://github.com/pushpendrarait/gaadichahiye/releases/download/v1.0.0-qa/gaadichahiye-testing.apk
- **Size:** `12,245,575` bytes (`11.68 MB`)
- **SHA-256:** `37412c9c608966b4f5112daf82e6db49c7e2d01b5031a7e23fcc0cfb6f068e69`

`firebase.json` redirects `/downloads/gaadichahiye-testing.apk` (`302`) to the GitHub Release asset URL; `hosting/index.html` and live Firestore `system/status` both publish the exact checksum and byte size.

## 5. Run Live E2E Verification
```powershell
node tests/verify-firebase-e2e.cjs
```
Always cleans up temporary `veh_qa_e2e_temp`, `veh_qa_e2e_temp__0`, and `ping_qa_e2e_temp` documents in `finally`.

## 6. Windows Git Push Note
If `git` fails TLS verification with `schannel`, pass `-c http.sslBackend=openssl`:
```powershell
git -c http.sslBackend=openssl push origin main
```
