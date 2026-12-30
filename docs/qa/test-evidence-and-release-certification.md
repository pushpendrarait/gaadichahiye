# GaadiChahiye — Test Evidence & Release Certification

- **Release Tag:** `v1.0.0-qa`
- **Firebase Project:** `gaadichahiye-pushp`
- **Live Portal:** https://gaadichahiye-pushp.web.app
- **Android APK:** `com.gaadichahiye.app` (`12,245,575` bytes, SHA-256 `37412c9c608966b4f5112daf82e6db49c7e2d01b5031a7e23fcc0cfb6f068e69`)

## 1. Live Firebase Spark E2E & Security Rules (`tests/verify-firebase-e2e.cjs`)
- **Result:** **28/28 PASS (0 FAIL)** — full matrix in [`docs/qa/e2e-report.md`](./e2e-report.md).
- Verified public `system/status` `200` (`status=UP`, `totalVehicles=10`, `availableVehicles=9`, `activeCities=10`).
- Verified unauthenticated reads on `vehicles` and `users` return `403`.
- Verified Owner/Customer `signInWithPassword` + `securetoken` refresh.
- Verified RBAC rules: customer blocked from reading another user's doc, creating/editing/deleting vehicles, or reading owner `location_pings`; owner blocked from mutating `role`, writing invalid `capacityKg`/`pricePerKm`, uploading oversized image (`sizeBytes: 600000`), or modifying append-only `location_pings`.
- Verified Haversine matching on live docs (Mumbai 5 km vs 15 km, Pune/Chakan open-route toggle OFF vs ON, Mumbai -> Pune 10 km).
- Verified Hosting HTTP `200` (`45,256` bytes) containing `GaadiChahiye` and `id="apk-sha256"`.
- Verified cleanup of temporary QA documents (`ping_qa_e2e_temp`, `veh_qa_e2e_temp__0`, `veh_qa_e2e_temp`).

## 2. APK Distribution Check
- `HEAD https://gaadichahiye-pushp.web.app/downloads/gaadichahiye-testing.apk` (`redirect: manual`): **HTTP 302** -> `https://github.com/pushpendrarait/gaadichahiye/releases/download/v1.0.0-qa/gaadichahiye-testing.apk`.
- Followed `HEAD` (`redirect: follow`): **HTTP 200**, `Content-Length: 12245575`.

## 3. Android Build & JVM Unit Tests
- Command: `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon` (JDK 17 `corretto-17.0.4.1`) -> **BUILD SUCCESSFUL** (42 actionable tasks).
- **Unit Tests:** **13/13 PASS (0 failures, 0 errors, 0 skipped)**:
  - `FirestoreCodecAndJsonTest` (4/4): empty `arrayValue: {}`, stringified `integerValue`, int/double coords, nested maps + seed string fallback, `system/status` array & int `activeCities`, malformed JSON rejection.
  - `GeoMatcherTest` (4/4): Mumbai–Pune Haversine, `5 km` default / `10 km` / custom radius, To match + open-route toggle ON/OFF, unavailable excluded, filters & 4 sorts.
  - `PhoneAuthUtilsTest` (5/5): `+91`/hyphen/`0`-prefix normalization, invalid rejection, synthetic `<phone>@gaadichahiye.app`, PIN/plate validation, `tel:` / `wa.me/91...` / Google Maps URLs.

## 4. Android Emulator Smoke Evidence & Environment Notes
- Emulator: `medium_phone` (Android 36 / `x86_64`) booted (`READY=True`).
- `adb install -r -g app-debug.apk`: **Success**.
- Launched `com.gaadichahiye.app/.MainActivity`.
- `android layout -p` captured live UI tree (`docs/qa/screenshots/01-layout.json`) confirming connection to live `gaadichahiye-pushp` Firestore:
  - Header: `GaadiChahiye`, `Commercial Vehicle Discovery`, **`LIVE · 9 ready`**
  - Telemetry: **`9` Available**, **`10`** total vehicles
  - Quick-fill Demo chips + `"No Payments · No Bookings · No SMS OTP"` banner verified.
- **Note on Incomplete Visual Captures:** A host server restart interrupted the background emulator task before post-login screenshot walkthroughs finished, and the `chrome_devtools` MCP browser server was unavailable in this environment for automated Web UI screenshots. Both are documented transparently for manual spot-check on device/browser.

## 5. Static Scope Exclusions Check
- No iOS source directory (`ios/` removed).
- No SMS OTP, Cloud Functions, Cloud Storage, payment gateways, wallets, checkout, booking confirmation, or paid Google Maps API keys.
- All map & address search powered by free Leaflet 1.9.4 + OpenStreetMap + debounced Nominatim + built-in Indian freight hubs catalog.
