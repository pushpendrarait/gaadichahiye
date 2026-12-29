# Technical Specification — GaadiChahiye

- **Version:** `1.0.0`
- **Mission:** `001-gaadichahiye-firebase-mvp`
- **Firebase Project:** `gaadichahiye-pushp`
- **Hosting URL:** `https://gaadichahiye-pushp.web.app`
- **Android Package:** `com.gaadichahiye.app`
- **Contract:** Strict Firebase Spark Free Tier — ZERO iOS, payments, wallets, escrow, booking checkout, ratings/bidding, SMS OTP, Cloud Storage, Cloud Functions, paid Google Maps API keys.

---

## 1. Platform & SDK Versions

| Component | Exact Technical Target |
| --- | --- |
| Firebase Web SDK | `v11.6.0` modular ES imports (`https://www.gstatic.com/firebasejs/11.6.0/firebase-app.js`, `firebase-auth.js`, `firebase-firestore.js`) |
| Web Map Library | Leaflet `1.9.x` + OpenStreetMap raster tiles (`https://tile.openstreetmap.org/{z}/{x}/{y}.png`) |
| Android Stack | Kotlin, Jetpack Compose (Material 3), `minSdk 26`, `targetSdk 35` (or installed SDK stable), zero Firebase Android SDK bloat |
| Android Networking | Pure `java.net.HttpURLConnection` + `org.json` against Identity Toolkit REST & Firestore REST v1 |
| Android Background Sync | `android.app.job.JobScheduler` + `JobService` (`RECEIVE_BOOT_COMPLETED`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION` optional graceful degrade) |
| Android Map | `android.webkit.WebView` hosting local bundled Leaflet asset + OSM tiles, paired with native Compose list view |

---

## 2. Authentication REST & Synthetic Email Specification

### 2.1 Normalization & Validation
1. Strip whitespace, `-`, `(`, `)`. If prefixed with `+91` (len 13) or `91` (len 12) or `0` (len 11), strip prefix to obtain 10 digits.
2. Validate regex: `^[6-9][0-9]{9}$`.
3. Validate PIN/Password length: `>= 6` characters (no max truncation below 64 chars).
4. Derive synthetic email: `email = "${phone}@gaadichahiye.app"`.

### 2.2 Android Identity Toolkit REST Endpoints
Base: `https://identitytoolkit.googleapis.com/v1` (query param `?key=<FIREBASE_WEB_API_KEY>`)

| Operation | Method & Path | Request JSON Body | Key Response Fields |
| --- | --- | --- | --- |
| Sign Up | `POST /accounts:signUp` | `{"email","password","returnSecureToken":true}` | `localId` (`uid`), `idToken`, `refreshToken`, `expiresIn` |
| Sign In | `POST /accounts:signInWithPassword` | `{"email","password","returnSecureToken":true}` | `localId` (`uid`), `idToken`, `refreshToken`, `expiresIn` |
| Refresh Token | `POST https://securetoken.googleapis.com/v1/token?key=<KEY>` | `application/x-www-form-urlencoded`: `grant_type=refresh_token&refresh_token=<RT>` | `id_token`, `refresh_token`, `expires_in`, `user_id` |

Refresh policy: Proactively refresh when `nowMs >= expiresAtMs - 120_000`. If refresh returns `400` / `INVALID_REFRESH_TOKEN`, clear session and prompt Sign In.

---

## 3. Cloud Firestore REST v1 Contract (Android)

Base URL:
```text
https://firestore.googleapis.com/v1/projects/gaadichahiye-pushp/databases/(default)/documents
```

Auth header (for authenticated requests):
```text
Authorization: Bearer <idToken>
```
Unauthenticated discovery reads omit `Authorization`.

### 3.1 Value Type Encoding Rules
| Domain Type | Firestore REST v1 JSON Key | Example |
| --- | --- | --- |
| `string` | `stringValue` | `{"stringValue": "ROLE_OWNER"}` |
| `integer` (timestamps, slots, counts) | `integerValue` (JSON string!) | `{"integerValue": "1735453273000"}` |
| `number` (lat/lng/capacityKg/pricePerKm) | `doubleValue` | `{"doubleValue": 18.5204}` |
| `boolean` | `booleanValue` | `{"booleanValue": true}` |
| `null` | `nullValue` | `{"nullValue": null}` |
| `array` | `arrayValue.values` | `{"arrayValue": {"values": [...]}}` |
| `map` | `mapValue.fields` | `{"mapValue": {"fields": {...}}}` |

### 3.2 Core REST Operations
| Action | HTTP Request |
| --- | --- |
| Create/overwrite user profile | `PATCH /users/{uid}` |
| Read user profile | `GET /users/{uid}` |
| Query available vehicles | `POST :runQuery` with `structuredQuery` (`from: vehicles`, `where: isAvailable == true`, `limit: 200`) |
| Query owner vehicles | `POST :runQuery` (`from: vehicles`, `where: ownerUid == uid`) |
| Create vehicle | `POST /vehicles?documentId={vehicleId}` |
| Partial update vehicle (e.g., availability or ping) | `PATCH /vehicles/{vehicleId}?updateMask.fieldPaths=currentLat&updateMask.fieldPaths=currentLng&updateMask.fieldPaths=currentAddress&updateMask.fieldPaths=currentCity&updateMask.fieldPaths=locationSource&updateMask.fieldPaths=locationUpdatedAtMs&updateMask.fieldPaths=updatedAtMs` |
| Delete vehicle | `DELETE /vehicles/{vehicleId}` (also delete each `/vehicle_images/{vehicleId}__{slot}`) |
| Upsert vehicle image | `PATCH /vehicle_images/{vehicleId}__{slot}` |
| Read vehicle image | `GET /vehicle_images/{vehicleId}__{slot}` |
| Append location ping | `POST /location_pings?documentId={pingId}` |
| Read system health | `GET /system/status` |

HTTP timeout recommendations: connect `10_000 ms`, read `15_000 ms`. On `5xx` or transient `IOException`, retry idempotent GET/PATCH up to 2 times with exponential backoff (`500 ms`, `1500 ms`). Never retry `400`, `401` (except single token refresh), or `403`.

---

## 4. Collection Enumerations & Composite Indexes

### 4.1 Enumerations (Exact String Literals)
- `role`: `ROLE_OWNER`, `ROLE_CUSTOMER`
- `vehicleType`: `THREE_WHEELER`, `MINI_TRUCK`, `PICKUP`, `TEMPO`, `LCV_14FT`, `TRUCK_19FT`, `CONTAINER_20FT`, `FLATBED`
- `bodyType`: `OPEN`, `CLOSED`, `CONTAINER`, `REFRIGERATED`, `FLATBED`
- `locationSource` / `ping.source`: `GPS`, `MANUAL`, `BACKGROUND_15M`, `SEED`
- `system/status.status`: `UP`

Human display labels (UI only — never persisted):
- `THREE_WHEELER` -> "3-Wheeler"
- `MINI_TRUCK` -> "Mini Truck"
- `PICKUP` -> "Pickup"
- `TEMPO` -> "Tempo"
- `LCV_14FT` -> "14ft LCV"
- `TRUCK_19FT` -> "19ft Truck"
- `CONTAINER_20FT` -> "20ft Container"
- `FLATBED` -> "Flatbed"

### 4.2 Recommended Composite Indexes (`firestore.indexes.json`)
| Collection | Fields & Order | Purpose |
| --- | --- | --- |
| `vehicles` | `isAvailable ASC`, `locationUpdatedAtMs DESC` | Default Discover feed ordered by freshness |
| `vehicles` | `isAvailable ASC`, `vehicleType ASC`, `locationUpdatedAtMs DESC` | Filtered discovery query |
| `vehicles` | `ownerUid ASC`, `updatedAtMs DESC` | Owner fleet dashboard |
| `location_pings` | `vehicleId ASC`, `createdAtMs DESC` | Owner ping history per vehicle |
| `location_pings` | `ownerUid ASC`, `createdAtMs DESC` | Owner recent ping audit |

---

## 5. Firestore Security Rule Matrix

| Collection | Unauth `get`/`list` | Auth `ROLE_CUSTOMER` | Auth `ROLE_OWNER` (non-owner) | Auth `ROLE_OWNER` (owner) |
| --- | --- | --- | --- | --- |
| `users/{uid}` | Deny | Own `get`/`create`/`update` (immutable `role/phone/email/uid/createdAtMs`) | Deny other users | Own `get`/`create`/`update` (immutable `role/phone/email/uid/createdAtMs`) |
| `vehicles/{id}` | Allow if `isAvailable == true` | Allow if `isAvailable == true`; writes denied | Allow if `isAvailable == true`; writes denied | Full `get`/`list`/`create`/`update`/`delete` on own docs (`ownerUid == uid`) |
| `vehicle_images/{id}` | Allow `get` (and `list` scoped by `vehicleId`) | Allow read; writes denied | Allow read; writes denied | Create/update/delete own (`ownerUid == uid`, JPEG, `<=550000`, base64 `<=750000`, no `data:` prefix, `slot 0..3`) |
| `location_pings/{id}` | Deny | Deny | Deny | `get`/`list`/`create` own (`ownerUid == uid`); `update`/`delete` denied |
| `system/status` | Allow `get` | Allow `get` | Allow `get` | Allow `get`; all client writes denied |

---

## 6. Image Compression & Storage Pipeline

1. Accept user-selected image (`image/jpeg`, `image/png`, `image/webp`).
2. Decode bitmap/canvas; downscale keeping aspect ratio to max long edge `1280 px` (step down to `1024 px` -> `800 px` -> `640 px` if needed).
3. Encode JPEG starting at quality `0.78`, decreasing by `0.08` down to `0.40` until `byteLength <= 350_000` (client target).
4. Hard validation: if still `> 550_000` bytes OR raw base64 length `> 750_000` chars, reject with `ERR_IMAGE_TOO_LARGE`.
5. Strip any `data:image/jpeg;base64,` prefix before saving into `imageBase64`.
6. Document ID must be `${vehicleId}__${slot}` where `slot` is `0..3`.
7. Rendering prepends `data:image/jpeg;base64,` in-memory only (Web `<img>`) or decodes `Base64.decode` -> `BitmapFactory` (Android).
8. Maintain `vehicles/{vehicleId}.photoIds` (max 4 IDs) and `coverImageId` (`photoIds[0]` fallback when unset/deleted).

---

## 7. Geocoding, Nominatim & Indian Hubs Fallback

### 7.1 Nominatim Endpoints
- Forward search: `https://nominatim.openstreetmap.org/search?format=jsonv2&countrycodes=in&limit=5&q=<encodedQuery>`
- Reverse geocode: `https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=<lat>&lon=<lng>`
- Rules:
  - Debounce keystrokes `>= 500 ms`.
  - Rate-limit outgoing requests to `>= 1,100 ms` apart.
  - Set `User-Agent: GaadiChahiye/1.0 (https://gaadichahiye-pushp.web.app)` (on Android `HttpURLConnection`; browsers send default referrer).
  - Timeout `5,000 ms`; cache query results in memory for session (max 50 entries).

### 7.2 Embedded Indian Logistics Hubs Fallback (Minimum 20 Hubs)
Static JSON / Kotlin list bundled in both Web (`hosting/geo.js`) and Android assets/code so search works offline or during Nominatim 429:
Mumbai (`19.0760, 72.8777`), Navi Mumbai/Vashi (`19.0330, 73.0297`), Pune (`18.5204, 73.8567`), Nashik (`19.9975, 73.7898`), Nagpur (`21.1458, 79.0882`), Delhi (`28.6139, 77.2090`), Gurugram (`28.4595, 77.0266`), Noida (`28.5355, 77.3910`), Jaipur (`26.9124, 75.7873`), Ahmedabad (`23.0225, 72.5714`), Surat (`21.1702, 72.8311`), Vadodara (`22.3072, 73.1812`), Indore (`22.7196, 75.8577`), Bhopal (`23.2599, 77.4126`), Bengaluru (`12.9716, 77.5946`), Chennai (`13.0827, 80.2707`), Hyderabad (`17.3850, 78.4867`), Kolkata (`22.5726, 88.3639`), Lucknow (`26.8467, 80.9462`), Chandigarh (`30.7333, 76.7794`), Coimbatore (`11.0168, 76.9558`), Kochi (`9.9312, 76.2673`).

---

## 8. Haversine Matching Reference

```ts
function haversineKm(lat1: number, lng1: number, lat2: number, lng2: number): number {
  const R = 6371.0;
  const toRad = (deg: number) => (deg * Math.PI) / 180;
  const dLat = toRad(lat2 - lat1);
  const dLng = toRad(lng2 - lng1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) *
    Math.sin(dLng / 2) * Math.sin(dLng / 2);
  return R * (2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)));
}
```

Unit test vectors (mandatory in `WP-04`/`WP-05`/`WP-07`):
- Same coordinate `(18.5204, 73.8567)` -> `0.00 km`
- Mumbai `(19.0760, 72.8777)` to Pune `(18.5204, 73.8567)` -> `~120.1 km` (tolerance `±1.0 km`)
- Delhi `(28.6139, 77.2090)` to Gurugram `(28.4595, 77.0266)` -> `~24.8 km` (tolerance `±0.5 km`)
- Boundary check: distance `5.00 km` matches `fromRadiusKm = 5`; `5.01 km` does NOT match.

---

## 9. Android `JobScheduler` & Leaflet `WebView` Bridge

### 9.1 `LocationPingJobService`
- `JOB_ID = 41501`
- `setPeriodic(15 * 60 * 1000L)` (OS minimum enforced at 15 min)
- `setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)`
- `setPersisted(true)` (requires `RECEIVE_BOOT_COMPLETED`)
- Schedule when: user signed in, `role == ROLE_OWNER`, `autoShareLocation == true`, at least 1 vehicle has `isAvailable == true`, and location permission granted.
- Cancel when: user signs out, toggles `autoShareLocation` OFF, or sets all vehicles `isAvailable == false`.
- Execution: get fresh last-known / single-fix location via Android `LocationManager` (no paid Google Play FusedLocation dependency required; fallback to coarse/network provider if GPS cold), refresh `idToken` if needed, PATCH each available vehicle (`source = "BACKGROUND_15M"`), POST `location_pings/{pingId}`, then `jobFinished(params, needsReschedule)`.
- Never crash on `SecurityException` or offline state; return `jobFinished(params, false)` on permanent auth error and notify status in UI.

### 9.2 Leaflet `WebView` JS Bridge Contract
Android loads `file:///android_asset/map.html` (bundling Leaflet CSS/JS reference or cached local leaflet bundle) with JavaScript enabled (`setAllowFileAccess(false)`, `setAllowContentAccess(false)`).
- Android -> JS:
  - `window.GaadiMap.setView(lat, lng, zoom)`
  - `window.GaadiMap.setSearchCircles(fromObjOrNull, toObjOrNull)` (renders translucent From/To radius rings)
  - `window.GaadiMap.setVehicles(vehiclesJsonArray)` (minimal fields: `vehicleId`, `title`, `vehicleType`, `lat`, `lng`, `pricePerKm`, `fromDistanceKm`, `matchType`)
- JS -> Android (`@JavascriptInterface` object `AndroidBridge`):
  - `onVehicleClick(vehicleId: String)`
  - `onMapPick(lat: Double, lng: Double)` (used in From/To picker or Vehicle Editor)
  - `onReady()` (triggers initial payload sync)

All text rendered in Leaflet popups must be HTML-escaped.

---

## 10. Direct Contact & External Links

- Dialer: `tel:<ownerPhone>`
- WhatsApp: `https://wa.me/91<ownerPhone>?text=<urlEncoded>`
  - Default message template: `Hi ${ownerName}, I found your ${vehicleLabel} (${vehicleNumber}) on GaadiChahiye near ${currentCity}. Is it available?`
- External Google Maps: `https://www.google.com/maps/search/?api=1&query=${currentLat},${currentLng}`

---

## 11. Verification & QA Matrix

| Suite | Scope | Pass Criteria |
| --- | --- | --- |
| Static Exclusion Audit | Whole repo | Zero hits for iOS SwiftUI build, Cloud Functions/Storage, Stripe/Razorpay, SMS OTP, paid Maps JS key |
| Unit Tests | Haversine, phone/PIN regex, radius validation, base64 size guard, open-route match/sort | 100% pass against vectors in Section 8 and AC-02/05/07/08/09/10 |
| Firestore Rules Tests | Emulator or live negative checks | Unauth reads public vehicles only; `ROLE_CUSTOMER` denied vehicle write; cross-owner write denied; role escalation denied; >4 photos / >10 destinations / >550KB image denied |
| Web E2E Smoke | `https://gaadichahiye-pushp.web.app` | Guest discovery, From/To radius matching, open-route toggle, auth, vehicle CRUD, image upload compression, contact URIs, `#/status` panel, screenshots |
| Android Build & Smoke | `com.gaadichahiye.app` release/debug APK | Clean Gradle build, Auth REST sign-in/refresh, Discover map+list, Editor + compression, `JobScheduler` scheduling, `tel:`/`wa.me`/Maps intents, SHA-256 recorded in `system/status` |
| Spark Quota Check | Firebase Console | Billing plan = Spark; zero unexpected high read/write loops |
