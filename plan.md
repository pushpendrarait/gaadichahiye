# Architecture & Delivery Plan — GaadiChahiye

- **Mission:** `001-gaadichahiye-firebase-mvp`
- **Target Project:** `gaadichahiye-pushp` (`https://gaadichahiye-pushp.web.app`)
- **Android App:** `com.gaadichahiye.app`
- **GitHub:** `https://github.com/pushpendrarait/gaadichahiye`
- **Version:** `1.0.0`

---

## 1. System Architecture

GaadiChahiye uses a serverless, client-heavy architecture hosted 100% on the Firebase Spark Free Tier. Zero custom servers, zero Cloud Functions, zero Cloud Storage, zero iOS targets.

```mermaid
flowchart LR
    subgraph Clients["Clients (Zero iOS)"]
        Web["Web SPA (Firebase Hosting)\nFirebase Web SDK v11.6.0\nLeaflet + OSM"]
        Android["Android App (Jetpack Compose)\nHttpURLConnection REST v1\nJobScheduler 15m + Leaflet WebView"]
    end

    subgraph Firebase["Firebase Spark Free Tier (gaadichahiye-pushp)"]
        Auth["Firebase Auth\nEmail/Password\n(<phone>@gaadichahiye.app)"]
        FS["Cloud Firestore\nusers | vehicles | vehicle_images\nlocation_pings | system/status"]
        Host["Firebase Hosting\nStatic SPA + downloads/"]
    end

    subgraph ExternalFree["Free External / Local Services"]
        OSM["OpenStreetMap Tiles\n& Nominatim Geocoding"]
        Hubs["Embedded Indian Hubs\nOffline Fallback Dataset"]
        Actions["Native Intents / Links\ntel: | wa.me/91 | Maps URL"]
    end

    Host --> Web
    Web --> Auth
    Web --> FS
    Android -->|"Identity Toolkit REST"| Auth
    Android -->|"Firestore REST v1"| FS
    Web --> OSM
    Web --> Hubs
    Android --> OSM
    Android --> Hubs
    Web --> Actions
    Android --> Actions
```

### 1.1 Location Heartbeat & Matching Sequence

```mermaid
sequenceDiagram
    participant OS as Android JobScheduler (15m)
    participant App as Android App / Web Tab
    participant Auth as Firebase Auth REST/SDK
    participant FS as Cloud Firestore
    participant Cust as Customer Discover UI

    OS->>App: Trigger periodic job (autoShareLocation=true)
    App->>Auth: Refresh idToken (if expired)
    App->>App: Read fused/last-known GPS coordinate
    App->>FS: PATCH vehicles/{id} (currentLat/Lng, BACKGROUND_15M)
    App->>FS: POST location_pings/{pingId}
    Cust->>FS: GET available vehicles (isAvailable == true)
    FS-->>Cust: Return vehicle metadata (no base64 blobs)
    Cust->>Cust: Client Haversine filter (From <= R1, To <= R2 or Open-Route)
    Cust->>FS: GET vehicle_images/{id}__0 (lazy, only on visible card/detail)
```

---

## 2. Technology Choices & Rationale

| Layer | Choice | Rationale |
| --- | --- | --- |
| Auth | Firebase Email/Password (`<phone>@gaadichahiye.app`) | Zero SMS OTP cost; supported natively by Web SDK and Identity Toolkit REST API. |
| Database | Cloud Firestore (Native Mode) | Generous Spark quota (50k reads, 20k writes, 1 GiB storage/day), strong declarative security rules, REST v1 support. |
| Image Storage | Inline JPEG Base64 in `vehicle_images` | Eliminates Firebase Cloud Storage dependency (Blaze-gated in new projects/buckets) while keeping vehicle doc payloads small. |
| Web SPA | Static HTML/ES Modules + Firebase Web SDK `v11.6.0` | Zero server cost, instant Hosting deploy, fast cold load, no heavy bundler overhead required. |
| Android | Kotlin + Jetpack Compose + pure `HttpURLConnection` | Zero bloat, no Play Services Firestore SDK overhead, explicit REST v1 control, reliable `JobScheduler`. |
| Maps & Geocoding | Leaflet + OSM tiles + Nominatim + embedded Indian hubs | Zero paid Google Maps keys; resilient fallback when Nominatim throttles. |
| Background Sync | Android `JobScheduler` (15m) / Web `setInterval` (15m) | OS-native scheduling with zero push server requirement. |
| APK Distribution | GitHub Releases + `hosting/downloads/` pointer in `system/status` | Free HTTPS binary delivery with verifiable `apkSha256`. |

---

## 3. Firebase Spark Free Tier Quota Budget

Spark Limits (per project/day or month):
- Firestore Reads: `50,000 / day`
- Firestore Writes: `20,000 / day`
- Firestore Deletes: `20,000 / day`
- Firestore Storage: `1 GiB`
- Hosting Storage: `10 GiB` / Bandwidth: `10 GiB / month`

### 3.1 Optimization & Budget Math (Target MVP Load)
Assume 200 active vehicles, 50 owners running 8 hrs/day, 300 customer discovery sessions/day:
- **Heartbeat writes:** `50 owners * 32 pings/day (every 15m) * 2 docs (vehicle patch + ping)` = `3,200 writes/day` (16% of 20k limit).
- **Discovery reads:** Metadata query fetches available vehicles (`~200 docs`), cached in memory for 60s inside a session -> `~100 fresh loads/day * 200` = `20,000 reads/day`? **Optimization:** default query caps at `limit(150)` or filters by `isAvailable == true` + optional `vehicleType`, plus client session cache (TTL 2 min) and manual "Refresh" button -> realistic `~8,000–15,000 reads/day` (16–30% of limit).
- **Image reads:** Stored in separate `vehicle_images` collection, **never** embedded in `vehicles/{vehicleId}`. Only fetched lazily for cover thumbnail (when expanded/visible) and gallery on detail open. In-memory / IndexedDB / LRU cache avoids refetching unchanged `updatedAtMs`.
- **Storage footprint:** `200 vehicles * 2 avg photos * 280 KB base64` ≈ `112 MB` (11% of 1 GiB). Note: `location_pings` rows (~250 bytes each) at 1,600 pings/day ≈ `12 MB / month`; periodic operator cleanup script keeps history bounded (e.g., 30-day retention).

---

## 4. Repository Layout

```text
C:\Users\pushp\googlews\gaadichahiye\
├── docs/
│   ├── brd.md                      # Stage A (BA)
│   ├── prd.md                      # Stage A (BA)
│   ├── technical-spec.md           # Stage A (BA/TL)
│   ├── deployment/                 # Deployment guide (Deploy/QA)
│   └── qa/                         # Test evidence & screenshots (Deploy/QA)
├── spec.md                         # Stage A (BA)
├── plan.md                         # Stage A (BA/TL)
├── tasks.md                        # Stage A (BA)
├── data-model.md                   # Firestore Architect (WP-03)
├── firestore.rules                 # Firestore Architect (WP-03)
├── firestore.indexes.json          # Firestore Architect (WP-03)
├── firebase.json                   # Hosting/Rules config (WP-04)
├── .firebaserc                     # Project alias gaadichahiye-pushp (WP-04)
├── scripts/
│   └── seed-firebase.cjs           # Idempotent demo seed + system/status updater
├── hosting/
│   ├── index.html                  # Web SPA shell
│   ├── styles.css                  # Minimalist responsive CSS
│   ├── app.js                      # Firebase v11.6.0 SPA modules
│   ├── geo.js                      # Haversine, Nominatim, Indian hubs fallback
│   ├── images.js                   # JPEG canvas compressor + LRU cache
│   └── downloads/                  # Release APK staging/metadata
├── android/
│   └── app/                        # Native Jetpack Compose (com.gaadichahiye.app)
└── tests/                          # Haversine, validation, rules, smoke tests
```

*(Note: Legacy starter files `kanban.json` and `agents/agents.config.json` contain generic template references to `WP05B` / `gaadichahiye-ios`. Per the canonical zero-iOS contract, no `ios/` directory or SwiftUI deliverables will be created or implemented.)*

---

## 5. Delivery Phases

1. **Stage A — Specification (Current):** Complete `docs/brd.md`, `docs/prd.md`, `spec.md`, `plan.md`, `docs/technical-spec.md`, `tasks.md` (`WP-01`, `WP-02`).
2. **Stage B — Backend Contract & Seed:** Implement `firestore.rules`, `firestore.indexes.json`, `data-model.md`, and `scripts/seed-firebase.cjs` with realistic Indian hubs seed fleet (`WP-03`).
3. **Stage C — Web SPA:** Build `hosting/` SPA with Firebase Web SDK `v11.6.0`, Leaflet/OSM, Nominatim + hubs fallback, owner CRUD, inline JPEG compression, 15m tab heartbeat, and `#/status` APK panel (`WP-04`).
4. **Stage D — Native Android App:** Build Jetpack Compose app using pure `HttpURLConnection` for Identity Toolkit + Firestore REST v1 (`WP-05`), then Compose screens, Leaflet `WebView` bridge, `JobScheduler` 15m sync, and APK release build (`WP-06`).
5. **Stage E — Deploy, QA & Sign-Off:** Deploy Firestore rules/indexes/Hosting to `gaadichahiye-pushp`, run seed script, publish APK + update `system/status`, execute end-to-end verification + screenshot evidence (`WP-07`), and complete PM release sign-off (`WP-08`).

---

## 6. Risk Matrix & Mitigations

| Risk | Probability | Impact | Mitigation |
| --- | --- | --- | --- |
| Spark read quota spike | Medium | High | Separate `vehicle_images` collection, lazy loading, session cache (2m TTL), explicit refresh, limit cap on initial query. |
| Storage exhaustion from `location_pings` | Low | Medium | Compact records (~250B), skip ping if vehicle unavailable or `autoShareLocation == false`, document 30-day CLI pruning script. |
| Nominatim 429 / outage | High | Medium | 500ms input debounce, `>= 1s` rate limiter, in-memory cache, embedded Indian hubs fallback, direct map-pin tap. |
| Android Doze / OEM killing `JobScheduler` | Medium | Medium | `setPersisted(true)` + `BOOT_COMPLETED`, foreground manual **Ping Now**, battery optimization help hint, visible ping freshness badge. |
| Base64 image size exceeding Firestore 1 MiB doc limit | Low | High | Iterative JPEG canvas/Bitmap compression targeting `<= 350 KB` binary (`~467 KB` base64); hard client + rules reject at `550 KB` binary / `750,000` chars. |
| Unverified phone spoof | Medium | Medium | PIN requirement, owner-scoped Firestore rules, visible vehicle number and freshness age, explicit user verification notice. |
| Accidental paid service addition | Low | High | QA gate (`WP-07`) greps repo for `firebase-storage`, `firebase-functions`, `maps.googleapis.com/maps/api/js`, `stripe`, `razorpay`, `signInWithPhoneNumber`, and `ios/`. |

---

## 7. Security & Privacy Architecture

- Clients contain only public Firebase Web API config (`apiKey`, `projectId`, `authDomain`), never Admin SDK credentials or service account JSONs.
- All authorization is enforced server-side in `firestore.rules` (not merely UI hiding).
- Android persists `idToken` + `refreshToken` in private app storage (`EncryptedSharedPreferences` or `MODE_PRIVATE` SharedPreferences), cleared completely on Sign Out.
- Only `isAvailable == true` vehicles expose owner contact phone publicly to discovery users; owners can hide phone instantly by toggling availability OFF.
- Web SPA escapes all user-generated strings (`title`, `notes`, `address`, `ownerName`) before DOM/Leaflet popup injection to prevent XSS.
