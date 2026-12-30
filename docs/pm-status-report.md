# GaadiChahiye — PM Status Report (`v1.0.0-qa`)

- **Date:** 2026-12-30
- **Mission:** `001-gaadichahiye-firebase-mvp`
- **Status:** **Delivered & Live on Firebase Spark**
- **Live Web Portal:** https://gaadichahiye-pushp.web.app
- **GitHub Repository:** https://github.com/pushpendrarait/gaadichahiye
- **GitHub Release (`v1.0.0-qa`):** https://github.com/pushpendrarait/gaadichahiye/releases/tag/v1.0.0-qa
- **Firebase Project:** `gaadichahiye-pushp` (`projectNumber`: `1038774348805`)

## Delivered Scope
1. **Authentication (Mobile + 6+ char PIN/Password, Zero SMS OTP):**
   - Synthetic `<10-digit-mobile>@gaadichahiye.app` via Firebase Auth Email/Password on Spark.
   - Dual roles: `ROLE_OWNER` (Vehicle Owner / Transporter) and `ROLE_CUSTOMER` (Customer / Lease Seeker).
2. **Owner Fleet & 15-Minute Location Heartbeat:**
   - Full vehicle CRUD (title, plate number, 8 vehicle types, 5 body types, carrying capacity kg, `₹/km`, availability toggle, notes).
   - Up to 4 JPEG photos per vehicle compressed client-side (`<= 320 KB` target) stored in `vehicle_images/{vehicleId}__{slot}` on Firestore Spark (no Cloud Storage).
   - Current location (GPS / Nominatim / city hubs / map pin) and up to 10 structured `desiredDestinations` (`{label, city, lat, lng}`).
   - Automatic 15-minute updates: Android `JobScheduler` (`JOB_ID = 1501`, persisted periodic 15 min) and Web `setInterval` (15 min while owner tab open), plus manual ping button and `location_pings` history.
3. **Customer Search ("From" & "To" + Radius Range):**
   - Default `5 km` radius for both `From` and `To`, with `5 km`, `10 km`, `25 km`, and `Custom` (`1..500 km`).
   - Free Leaflet 1.9.4 + OpenStreetMap + debounced Nominatim + built-in Indian freight hubs fallback (zero paid Google Maps key).
   - Haversine distance matching, optional `"Include open-route vehicles"` toggle, vehicle type / min capacity / max `₹/km` filters, 4 sorts.
   - Direct contact actions (`tel:`, `wa.me/91...`, external Google Maps route URL). **Zero payments, wallets, or bookings.**
4. **Live Quality Gates:**
   - Firebase Auth + Firestore Rules v2 + 8 composite indexes + Hosting deployed.
   - Seeded 4 Auth users, 10 Indian commercial vehicles across 10 cities, 10 pings, and `system/status`.
   - Live Firebase E2E & RBAC suite: **28/28 PASS** (`tests/verify-firebase-e2e.cjs`).
   - Android JVM unit tests: **13/13 PASS**; `assembleDebug` APK published (`12,245,575` bytes, SHA-256 `37412c9c608966b4f5112daf82e6db49c7e2d01b5031a7e23fcc0cfb6f068e69`); Hosting `302 -> 200` download verified.
   - Emulator `medium_phone` booted, APK installed/launched, live `system/status` (`LIVE · 9 ready`) confirmed via `android layout`.

## Work Package Completion
- `WP01` Governance & Multi-Agent Setup: **done**
- `WP02` BA Specs & Firebase Architecture: **done**
- `WP03` Firebase Auth, Firestore Rules & Seed: **done**
- `WP04` Firebase Hosting Web App & Portal: **done**
- `WP05` Jetpack Compose Android App (Firestore REST): **done**
- `WP06` Firebase Spark Deploy, Release & QA: **done**
- `WP07` PM Release Sign-Off: **done**

## Follow-Ups / Known Environment Notes
- Automated Chrome DevTools Web UI screenshots were skipped because `chrome_devtools` MCP is not installed in this environment.
- Post-login Android emulator screenshots were interrupted by a host restart; `01-layout.json` verified live Firestore connectivity on launch.
- Before public production rollout, change/disable quick-fill demo account passwords if real fleet data is entered, and run a manual spot-check on a physical Android phone for background 15-minute `JobScheduler` GPS permissions (`Allow all the time`).
