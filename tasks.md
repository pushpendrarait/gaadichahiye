# Execution Tasks & Work Packages — GaadiChahiye

- **Mission:** `001-gaadichahiye-firebase-mvp`
- **Firebase Project:** `gaadichahiye-pushp` (`https://gaadichahiye-pushp.web.app`)
- **Android Package:** `com.gaadichahiye.app`
- **Canonical Constraint:** Zero iOS, zero payments/wallets/escrow/booking checkout/ratings/bidding, zero SMS OTP, zero Cloud Storage, zero Cloud Functions, zero paid Google Maps keys.

> **Note on Legacy Scaffold Files:** Starter template entries in `kanban.json` and `agents/agents.config.json` reference `WP05B` / `gaadichahiye-ios`. Per the frozen canonical contract, **iOS is explicitly out of scope and cancelled** for v1.0. This task plan defines the authoritative work packages `WP-01` through `WP-08`.

---

## Work Package Overview

| WP ID | Title | Owner Agent | Depends On | Primary Outputs | Status |
| --- | --- | --- | --- | --- | --- |
| **WP-01** | Governance & Canonical Contract Setup | `gaadichahiye-pm` | — | Repo init, agent config alignment, scope freeze | Done (Scaffold) |
| **WP-02** | Stage A Specification Suite | `gaadichahiye-ba` | WP-01 | `docs/brd.md`, `docs/prd.md`, `spec.md`, `plan.md`, `docs/technical-spec.md`, `tasks.md` | Done (Stage A) |
| **WP-03** | Firestore Rules, Indexes, Data Model & Seed | `gaadichahiye-db` | WP-02 | `firestore.rules`, `firestore.indexes.json`, `data-model.md`, `scripts/seed-firebase.cjs` | Pending |
| **WP-04** | Firebase Hosting Web SPA (`v11.6.0` + Leaflet) | `gaadichahiye-web` | WP-03 | `.firebaserc`, `firebase.json`, `hosting/*` | Pending |
| **WP-05** | Android Core, Auth REST & Firestore REST v1 | `gaadichahiye-android` | WP-03 | Gradle setup, Identity Toolkit & Firestore REST clients, models, Haversine, hubs fallback | Pending |
| **WP-06** | Android Compose UI, Leaflet WebView & 15m Sync | `gaadichahiye-android` | WP-05 | Compose screens, `WebView` bridge, image compressor, `JobScheduler` service, intents | Pending |
| **WP-07** | Spark Deploy, Release APK & QA Certification | `gaadichahiye-deploy-qa` | WP-04, WP-06 | Live deploy, seeded DB, APK + SHA-256, `system/status`, `docs/deployment/*`, `docs/qa/*` | Pending |
| **WP-08** | PM Release Audit & Sign-Off | `gaadichahiye-pm` | WP-07 | Final FR/BR/AC audit, `docs/pm-status-report.md`, GitHub push/release verification | Pending |

---

## WP-01 — Governance & Canonical Contract Setup
- **Owner:** `gaadichahiye-pm`
- **Scope:** Initialize repository (`https://github.com/pushpendrarait/gaadichahiye`), establish folder structure, confirm Firebase project ID `gaadichahiye-pushp` and Android package `com.gaadichahiye.app`.
- **Exit Criteria:**
  - Repository skeleton created with `docs/`, `hosting/`, `android/`, `scripts/`, `tests/`.
  - Canonical zero-cost Spark contract communicated to all agents.

## WP-02 — Stage A Specification Suite
- **Owner:** `gaadichahiye-ba`
- **Owned Files (Strict):** `docs/brd.md`, `docs/prd.md`, `spec.md`, `plan.md`, `docs/technical-spec.md`, `tasks.md`
- **Subtasks:**
  1. Author `docs/brd.md` with business goals, exclusions, `BR-01..BR-15`, KPIs, risks.
  2. Author `docs/prd.md` with personas, journeys, `FR-01..FR-20`, screen inventory, `AC-01..AC-15`.
  3. Author `spec.md` with exact 5-collection schema, enums, Haversine contract, 15m heartbeat, URI templates, security rule invariants.
  4. Author `plan.md` with Mermaid diagrams, Spark quota budget math, repo layout, phases, risk matrix.
  5. Author `docs/technical-spec.md` with Web SDK `v11.6.0`, Firestore REST v1 payloads, composite indexes, compression pipeline, Nominatim/hubs fallback, `JobScheduler`, `WebView` bridge, QA matrix.
  6. Author `tasks.md` with `WP-01..WP-08` and traceability.
- **Exit Criteria:**
  - All 6 markdown files exist and agree verbatim on identifiers, enums, field bounds, matching defaults (`5 km`, presets `5/10/25/Custom 1..500 km`), `BR-01..BR-15`, and strict exclusions.
  - Zero code or `.rules` files modified during WP-02.

## WP-03 — Firestore Rules, Indexes, Data Model & Seed
- **Owner:** `gaadichahiye-db`
- **Depends On:** WP-02
- **Owned Files:** `firestore.rules`, `firestore.indexes.json`, `data-model.md`, `scripts/seed-firebase.cjs`
- **Subtasks:**
  1. Implement `firestore.rules` matching `spec.md` Section 7 invariants (immutable role/phone/email, owner-scoped vehicle/image/ping writes, JPEG/size/base64 guards, max 10 destinations, max 4 photos, `system/status` client read-only).
  2. Create `firestore.indexes.json` with composite indexes from `docs/technical-spec.md` Section 4.2.
  3. Write `data-model.md` mirroring exact field docs and example JSON documents.
  4. Build idempotent `scripts/seed-firebase.cjs` seeding demo Indian owners, vehicles spanning major hubs (`SEED` source), optional valid sample JPEG base64 thumbnails (`<= 350 KB`), sample `location_pings`, and accurate `system/status`.
  5. Add negative security validation cases (unauth write, role escalation, cross-owner edit, invalid enum, >550 KB image, `data:` prefix, >10 destinations).
- **Traceability:** `BR-01..BR-07`, `BR-11`, `BR-12`, `BR-15`, `AC-03`, `AC-05`, `AC-06`.
- **Exit Criteria:**
  - `firestore.rules` compiles cleanly; negative test cases verified.
  - `scripts/seed-firebase.cjs` runs idempotently without duplicating vehicles or corrupting `system/status`.

## WP-04 — Firebase Hosting Web SPA
- **Owner:** `gaadichahiye-web`
- **Depends On:** WP-03
- **Owned Files:** `.firebaserc`, `firebase.json`, `hosting/index.html`, `hosting/styles.css`, `hosting/app.js`, `hosting/geo.js`, `hosting/images.js`
- **Subtasks:**
  1. Configure `.firebaserc` (`default: gaadichahiye-pushp`) and `firebase.json` (Hosting `public: "hosting"`, SPA rewrites, Firestore rules/indexes paths).
  2. Implement Firebase Web SDK `v11.6.0` Auth (mobile + 6+ char PIN -> `<phone>@gaadichahiye.app`, role selection) and Firestore client.
  3. Build `hosting/geo.js`: Haversine function, Nominatim forward/reverse geocoding with debounce/rate-limit/cache, and 22-city Indian logistics hubs fallback.
  4. Build `hosting/images.js`: Canvas JPEG compressor targeting `<= 350 KB` (`<= 550 KB` cap, raw base64 no `data:` prefix `<= 750,000` chars) + LRU image cache.
  5. Build Discover view (Leaflet + OSM map with From/To radius rings, synchronized list, `5/10/25/Custom 1..500 km`, open-route toggle, vehicle/body filters, deterministic sorting, lazy image fetch).
  6. Build Vehicle Detail drawer/modal (<=4 photo carousel, specs, route tags, ping freshness badge, `tel:`, `wa.me/91`, keyless Google Maps link, disclaimer).
  7. Build Owner Fleet & Editor (1-tap availability, manual ping, CRUD, <=10 destinations picker, <=4 photo slots + cover select) + Profile (`autoShareLocation`).
  8. Add Web `setInterval` 15-minute heartbeat (only while owner tab open & visible, `autoShareLocation == true`, active available vehicle exists; cleans up on sign out).
  9. Build `#/status` view reading `system/status` with APK version, size, SHA-256, and download link.
  10. Escape all user-generated strings before DOM/Leaflet popup rendering.
- **Traceability:** `FR-01..FR-20`, `AC-01..AC-15`.
- **Exit Criteria:**
  - Local/emulator/live Web SPA passes all Discover, Auth, Fleet, Image, Heartbeat, and Contact checks with zero console errors and zero banned SDKs/APIs.

## WP-05 — Android Core, Auth REST & Firestore REST v1
- **Owner:** `gaadichahiye-android`
- **Depends On:** WP-03
- **Owned Files:** `android/build.gradle.kts`, `android/app/build.gradle.kts`, `android/app/src/main/AndroidManifest.xml`, `android/app/src/main/java/com/gaadichahiye/app/data/*`, `.../domain/*`, `android/app/src/test/*`
- **Subtasks:**
  1. Configure Android Gradle (`applicationId = "com.gaadichahiye.app"`, `minSdk 26`, Compose Material 3, pure `HttpURLConnection`, zero Firebase Android SDK / zero Google Maps SDK).
  2. Implement `PhoneAuthRestClient` (`accounts:signUp`, `accounts:signInWithPassword`, `securetoken` refresh, synthetic email mapping, private token store).
  3. Implement `FirestoreRestClient` (full REST v1 typed JSON codec for `stringValue`, `integerValue`, `doubleValue`, `booleanValue`, `arrayValue`, `mapValue`, `nullValue`; `runQuery`, `updateMask` PATCH, retry/backoff).
  4. Implement repositories for `users`, `vehicles`, `vehicle_images` (with LRU cache), `location_pings`, and `system/status`.
  5. Implement pure Kotlin `GeoMatcher` (Haversine, presets, bounds `1..500`, open-route toggle, deterministic sort), `NominatimClient` (throttled `>= 1.1s`), and embedded Indian hubs list.
  6. Implement `ImageCompressor` (`BitmapFactory` downsample + iterative JPEG quality loop targeting `<= 350 KB`, cap `<= 550 KB`, raw base64 no `data:` prefix `<= 750,000` chars).
  7. Write JUnit unit tests covering Haversine vectors, phone/PIN validation, open-route inclusion, sort order, REST JSON codec roundtrip, and base64 cap enforcement.
- **Traceability:** `BR-02`, `BR-05..BR-10`, `BR-13`, `AC-02`, `AC-05`, `AC-07..AC-10`, `AC-13`.
- **Exit Criteria:**
  - `./gradlew testDebugUnitTest` passes 100%; REST codec handles all 5 collections cleanly.

## WP-06 — Android Compose UI, Leaflet WebView & 15m Sync
- **Owner:** `gaadichahiye-android`
- **Depends On:** WP-05
- **Owned Files:** `android/app/src/main/java/com/gaadichahiye/app/ui/*`, `.../service/LocationPingJobService.kt`, `android/app/src/main/assets/map.html`
- **Subtasks:**
  1. Build bundled Leaflet `assets/map.html` implementing `window.GaadiMap.*` and `AndroidBridge` (`onVehicleClick`, `onMapPick`, `onReady`) with HTML escaping and safe `WebView` settings (`allowFileAccess=false`).
  2. Build Compose screens: `DiscoverScreen` (Map + List toggle, From/To pickers, radius presets/custom, open-route toggle, filters), `VehicleDetailSheet` (gallery, specs, freshness, `tel:`, `wa.me/91`, Maps URL), `AuthScreen`, `OwnerFleetScreen`, `VehicleEditorScreen` (<=10 destinations, <=4 photos, map picker), `ProfileScreen`, `AboutStatusDialog`.
  3. Implement `LocationPingJobService` (`JobScheduler`, `JOB_ID = 41501`, 15m periodic, `NETWORK_TYPE_ANY`, `setPersisted(true)`, `LocationManager` GPS/network fix, graceful `SecurityException` & token refresh handling, skip unavailable vehicles).
  4. Wire scheduling/cancellation on sign-in, sign-out, `autoShareLocation` toggle, availability toggle, and boot receiver.
  5. Add 1-tap foreground **Ping Location Now** button (`GPS` or `MANUAL`).
- **Traceability:** `FR-01..FR-20`, `AC-01..AC-15`.
- **Exit Criteria:**
  - `./gradlew assembleDebug` (and release APK when signing configured) succeeds with zero warnings/errors blocking build.
  - Given an owner toggles `autoShareLocation = true` with an available vehicle, `JobScheduler` registers periodic job `41501` at 15-min interval.

## WP-07 — Spark Deploy, Release APK & QA Certification
- **Owner:** `gaadichahiye-deploy-qa`
- **Depends On:** WP-04, WP-06
- **Owned Files:** `docs/deployment/deployment-guide.md`, `docs/qa/test-evidence-and-release-certification.md`, `docs/qa/screenshots/*`, `hosting/downloads/*`
- **Subtasks:**
  1. Run static exclusion audit across entire repository (verify zero iOS code, payments, escrow, OTP, Cloud Storage, Cloud Functions, paid Google Maps keys).
  2. Deploy `firestore.rules`, `firestore.indexes.json`, and `hosting` to `gaadichahiye-pushp` via Firebase CLI.
  3. Run `scripts/seed-firebase.cjs` (idempotent) to populate initial fleet and `system/status`.
  4. Build Android APK (`com.gaadichahiye.app`), compute exact `apkSizeBytes` and `apkSha256`, upload to GitHub Releases (and/or `hosting/downloads/`), and update `system/status`.
  5. Verify live URL `https://gaadichahiye-pushp.web.app`: HTTP 200, guest discovery, From/To Haversine matching, open-route toggle, auth, vehicle CRUD, image upload, `tel:` / `wa.me` / Maps links, `#/status` checksum display; capture screenshots in `docs/qa/screenshots/`.
  6. Verify Android APK install/smoke (or emulator/device check), unit tests, and Spark Free Tier usage check.
  7. Write deployment runbook and QA certification report.
- **Traceability:** `BR-01`, `BR-15`, `AC-01..AC-15`.
- **Exit Criteria:**
  - Live Web SPA and downloadable APK verified with matching SHA-256 in `system/status`.
  - Zero failed P0/P1 acceptance criteria.

## WP-08 — PM Release Audit & Sign-Off
- **Owner:** `gaadichahiye-pm`
- **Depends On:** WP-07
- **Owned Files:** `docs/pm-status-report.md`, `kanban.json` (updated by PM only)
- **Subtasks:**
  1. Audit traceability across `BR-01..BR-15`, `FR-01..FR-20`, `AC-01..AC-15` against QA evidence.
  2. Confirm `WP05B` / iOS remains excluded and zero paid services were enabled in Firebase Console.
  3. Verify all project changes, tags, and APK release assets are pushed to `https://github.com/pushpendrarait/gaadichahiye`.
  4. Publish `docs/pm-status-report.md` with Go/No-Go sign-off.
- **Exit Criteria:**
  - Clean final status report, all MVP work packages closed, live URL + APK release verified.
