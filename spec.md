# Canonical System Specification — GaadiChahiye

- **Spec ID:** `001-gaadichahiye-firebase-mvp`
- **Display Name:** `GaadiChahiye`
- **Slug:** `gaadichahiye`
- **Version:** `1.0.0`
- **Author:** Business Analyst (`gaadichahiye-ba`)
- **Status:** Frozen Canonical Contract (Stage A)

---

## 1. Canonical Contract & Platform Matrix

| Key | Value |
| --- | --- |
| Display Name | `GaadiChahiye` |
| Slug | `gaadichahiye` |
| Firebase Project ID | `gaadichahiye-pushp` |
| Firebase Hosting URL | `https://gaadichahiye-pushp.web.app` |
| GitHub Repository | `https://github.com/pushpendrarait/gaadichahiye` |
| Android Package | `com.gaadichahiye.app` |
| Web Client | Firebase Hosting SPA — Firebase Web SDK `v11.6.0` + Leaflet / OpenStreetMap + Nominatim + Indian hubs fallback |
| Android Client | Native Jetpack Compose — pure `HttpURLConnection` Firestore REST v1, `JobScheduler` 15-min periodic location sync, Leaflet `WebView` map + native list view |
| iOS Client | **None (strictly excluded)** |

### 1.1 Absolute Exclusions
Zero tolerance for introducing any of the following in code, rules, UI, or docs:
- Payments, wallets, escrow, billing, booking checkout, invoices
- Ratings, reviews, bidding, quotes auction
- SMS OTP, phone-verification flows, email verification gates
- Firebase Cloud Storage or Firebase Cloud Functions (Blaze-only)
- Paid Google Maps Platform API keys / SDKs
- iOS app / SwiftUI / Xcode project

---

## 2. Authentication & Role Contract

- **Provider:** Firebase Authentication — Email/Password ONLY.
- **Mobile Format:** 10-digit Indian mobile number matching `^[6-9][0-9]{9}$` (strip spaces, hyphens, and optional `+91` / `91` prefix during UI normalization before validating).
- **Synthetic Email:** `<phone>@gaadichahiye.app` (lowercase, exact; e.g. `9876543210@gaadichahiye.app`).
- **PIN / Password:** Minimum length `6` characters (`pin.length >= 6`).
- **Roles (exact enum):**
  - `ROLE_OWNER` — Vehicle Owner (may CRUD own vehicles, own images, own pings, and own profile).
  - `ROLE_CUSTOMER` — Customer / Lease Seeker (may edit own profile; read-only on vehicles/images/status).
- **Immutability:** `users/{uid}.role`, `uid`, `phone`, `email`, and `createdAtMs` cannot be altered after document creation by clients.

---

## 3. Canonical Cloud Firestore Data Model

All timestamps are Unix epoch milliseconds (`integer`). All numeric coordinates are WGS-84 (`double`). Unknown/extra fields should be disallowed by security rules where practical.

### 3.1 `users/{uid}`
| Field | Type | Required | Constraints |
| --- | --- | --- | --- |
| `uid` | `string` | Yes | Equals document ID and `request.auth.uid` |
| `phone` | `string` | Yes | Regex `^[6-9][0-9]{9}$` |
| `email` | `string` | Yes | Equals `<phone>@gaadichahiye.app` |
| `fullName` | `string` | Yes | Trimmed length `2..80` |
| `role` | `string` | Yes | `"ROLE_OWNER"` \| `"ROLE_CUSTOMER"` (immutable) |
| `city` | `string` | Yes | Trimmed length `2..60` |
| `companyName` | `string` | No (default `""`) | Length `0..100` |
| `autoShareLocation` | `boolean` | Yes | Default `true` for owners, `false` for customers |
| `createdAtMs` | `integer` | Yes | Immutable epoch ms |
| `updatedAtMs` | `integer` | Yes | Epoch ms `>= createdAtMs` |

### 3.2 `vehicles/{vehicleId}`
| Field | Type | Required | Constraints |
| --- | --- | --- | --- |
| `vehicleId` | `string` | Yes | Equals document ID (`[A-Za-z0-9_-]{6,64}`) |
| `ownerUid` | `string` | Yes | Equals creator `request.auth.uid` (`ROLE_OWNER`), immutable |
| `ownerName` | `string` | Yes | Trimmed length `2..80` |
| `ownerPhone` | `string` | Yes | Regex `^[6-9][0-9]{9}$` |
| `title` | `string` | Yes | Trimmed length `3..100` |
| `vehicleNumber` | `string` | Yes | Uppercase normalized, length `4..20` (e.g., `MH12AB1234`) |
| `vehicleType` | `string` | Yes | Enum: `THREE_WHEELER` \| `MINI_TRUCK` \| `PICKUP` \| `TEMPO` \| `LCV_14FT` \| `TRUCK_19FT` \| `CONTAINER_20FT` \| `FLATBED` |
| `bodyType` | `string` | Yes | Enum: `OPEN` \| `CLOSED` \| `CONTAINER` \| `REFRIGERATED` \| `FLATBED` |
| `capacityKg` | `number` | Yes | `> 0` and `<= 100000` |
| `pricePerKm` | `number` | Yes | `>= 0` and `<= 10000` (INR per km; `0` means "Call for rate") |
| `isAvailable` | `boolean` | Yes | Controls discovery visibility and background heartbeat eligibility |
| `notes` | `string` | No (default `""`) | Length `0..500` |
| `currentLat` | `number` | Yes | `-90.0 <= lat <= 90.0` |
| `currentLng` | `number` | Yes | `-180.0 <= lng <= 180.0` |
| `currentAddress` | `string` | Yes | Length `0..240` |
| `currentCity` | `string` | Yes | Length `0..80` |
| `locationSource` | `string` | Yes | Enum: `GPS` \| `MANUAL` \| `BACKGROUND_15M` \| `SEED` |
| `locationUpdatedAtMs` | `integer` | Yes | Epoch ms of last location update |
| `desiredDestinations` | `array<map>` | Yes | Max length `10`; each element `{label: string, city: string, lat: number, lng: number}` with valid WGS-84 bounds |
| `photoIds` | `array<string>` | Yes | Max length `4`; values formatted `{vehicleId}__{slot}` where `slot` in `0..3` |
| `coverImageId` | `string \| null` | No | `""`, `null`, or one entry present in `photoIds` |
| `createdAtMs` | `integer` | Yes | Immutable epoch ms |
| `updatedAtMs` | `integer` | Yes | Epoch ms `>= createdAtMs` |

### 3.3 `vehicle_images/{vehicleId}__{slot}`
| Field | Type | Required | Constraints |
| --- | --- | --- | --- |
| `imageId` | `string` | Yes | Equals document ID `{vehicleId}__{slot}` |
| `vehicleId` | `string` | Yes | Existing vehicle owned by `ownerUid` |
| `ownerUid` | `string` | Yes | Equals `request.auth.uid` (`ROLE_OWNER`) |
| `slot` | `integer` | Yes | Integer `0`, `1`, `2`, or `3` |
| `mimeType` | `string` | Yes | Exact literal `"image/jpeg"` |
| `sizeBytes` | `integer` | Yes | `> 0` and `<= 550000` (client target `<= 350000`) |
| `imageBase64` | `string` | Yes | Raw Base64 string, NO `data:` prefix, length `1..750000` |
| `updatedAtMs` | `integer` | Yes | Epoch ms |

### 3.4 `location_pings/{pingId}`
| Field | Type | Required | Constraints |
| --- | --- | --- | --- |
| `pingId` | `string` | Yes | Equals document ID |
| `vehicleId` | `string` | Yes | References `vehicles/{vehicleId}` |
| `ownerUid` | `string` | Yes | Equals `request.auth.uid` (`ROLE_OWNER`) |
| `lat` | `number` | Yes | `-90.0 <= lat <= 90.0` |
| `lng` | `number` | Yes | `-180.0 <= lng <= 180.0` |
| `address` | `string` | Yes | Length `0..240` |
| `city` | `string` | Yes | Length `0..80` |
| `source` | `string` | Yes | Enum: `GPS` \| `MANUAL` \| `BACKGROUND_15M` \| `SEED` |
| `createdAtMs` | `integer` | Yes | Immutable epoch ms |

Note: `location_pings` records are append-only by clients (updates disallowed). Owner may read own pings; delete restricted or admin-only to preserve audit integrity.

### 3.5 `system/status`
| Field | Type | Required | Constraints |
| --- | --- | --- | --- |
| `status` | `string` | Yes | `"UP"` (public health flag) |
| `appName` | `string` | Yes | `"GaadiChahiye"` |
| `totalVehicles` | `integer` | Yes | `>= 0` |
| `availableVehicles` | `integer` | Yes | `>= 0` and `<= totalVehicles` |
| `activeCities` | `integer` | Yes | `>= 0` |
| `totalOwners` | `integer` | Yes | `>= 0` |
| `lastPingAtMs` | `integer` | Yes | Epoch ms (`0` if none yet) |
| `updatedAtMs` | `integer` | Yes | Epoch ms |
| `apkVersion` | `string` | Yes | SemVer string (e.g., `"1.0.0"`) |
| `apkSizeBytes` | `integer` | Yes | `>= 0` |
| `apkSha256` | `string` | Yes | 64-char lowercase hex SHA-256 (or `""` before first release) |

---

## 4. Core Matching Specification

### 4.1 Search Inputs
- `fromPoint`: `{ lat, lng, label? }` (required for distance matching; before user selects a point, show all available vehicles ordered by `locationUpdatedAtMs` desc).
- `fromRadiusKm`: numeric, default `5`, presets `[5, 10, 25]` + `Custom`, valid range `1..500`.
- `toPoint`: `{ lat, lng, label? } | null` (optional).
- `toRadiusKm`: numeric, default `5`, presets `[5, 10, 25]` + `Custom`, valid range `1..500`.
- `includeOpenRoute`: boolean (default `true` optional toggle; clearly labeled "Include open-route vehicles (no fixed destination)").
- `vehicleTypeFilter`: optional enum value or `ALL`.
- `bodyTypeFilter`: optional enum value or `ALL`.

### 4.2 Haversine Great-Circle Formula
Using mean Earth radius `R = 6371.0` km:
```text
toRad(deg) = deg * pi / 180
dLat = toRad(lat2 - lat1)
dLng = toRad(lng2 - lng1)
a = sin(dLat / 2)^2 + cos(toRad(lat1)) * cos(toRad(lat2)) * sin(dLng / 2)^2
c = 2 * atan2(sqrt(a), sqrt(1 - a))
distanceKm = R * c
```

### 4.3 Eligibility & Sorting Predicate
1. Must have `vehicle.isAvailable === true` and finite `currentLat`/`currentLng`.
2. Apply optional `vehicleTypeFilter` and `bodyTypeFilter` exact matches.
3. Compute `fromDistanceKm = haversine(fromPoint, vehicle.current)`. Keep iff `fromDistanceKm <= fromRadiusKm`.
4. If `toPoint !== null`:
   - If `vehicle.desiredDestinations.length > 0`: compute `bestDest` = destination minimizing `haversine(toPoint, dest)`. Keep iff `bestDest.distanceKm <= toRadiusKm`. Set `matchType = "ROUTE_MATCH"`, `toDistanceKm = bestDest.distanceKm`.
   - Else (`length === 0`): keep iff `includeOpenRoute === true`. Set `matchType = "OPEN_ROUTE"`, `toDistanceKm = null`.
5. Else (`toPoint === null`): set `matchType = "PICKUP_MATCH"`, `toDistanceKm = null`.
6. Sort:
   1. `matchType`: `"ROUTE_MATCH"` before `"OPEN_ROUTE"` (when `toPoint !== null`).
   2. `fromDistanceKm` ascending.
   3. `toDistanceKm` ascending (nulls last).
   4. `locationUpdatedAtMs` descending.

---

## 5. 15-Minute Location Heartbeat Contract

- **Interval:** `15 minutes` (`900,000 ms`).
- **Preconditions:** Signed in as `ROLE_OWNER`, `users/{uid}.autoShareLocation === true`, and at least one owned vehicle has `isAvailable === true`.
- **Android:** `JobScheduler` periodic job (`setPeriodic(15 * 60 * 1000L)`, `setRequiredNetworkType(NETWORK_TYPE_ANY)`, `setPersisted(true)`). Writes `locationSource = "BACKGROUND_15M"`. Requires valid `idToken` (auto-refreshed via `refreshToken` before Firestore REST call). Skips safely if permission revoked or token refresh fails.
- **Web SPA:** `window.setInterval(..., 900000)` active ONLY while authenticated owner's tab is open and `document.visibilityState === "visible"`. Requests `navigator.geolocation.getCurrentPosition`, writes `locationSource = "GPS"`. Cleaned up on logout/unmount.
- **Manual Ping (Both):** Owner action button updates selected or all available vehicles immediately (`GPS` when from geolocation sensor, `MANUAL` when picked from map/search/hub).
- **Atomicity / Dual Write:** Update `vehicles/{vehicleId}` (`currentLat`, `currentLng`, `currentAddress`, `currentCity`, `locationSource`, `locationUpdatedAtMs`, `updatedAtMs`) AND create `location_pings/{pingId}`.

---

## 6. Direct Contact & External Navigation URIs

| Action | URI Template | Notes |
| --- | --- | --- |
| Phone Call | `tel:<ownerPhone>` | 10-digit Indian mobile |
| WhatsApp | `https://wa.me/91<ownerPhone>?text=<encodeURIComponent(msg)>` | Pre-filled message includes vehicle title, number, and From/To hint |
| External Directions | `https://www.google.com/maps/search/?api=1&query=<lat>,<lng>` | Zero API key required; opens browser or native Maps app |

---

## 7. Security Rule Invariants (Specification Only)

*(Implementation belongs strictly to `gaadichahiye-db` in `firestore.rules`.)*

1. Default deny all unmatched paths.
2. `users/{uid}`: read/write ONLY by `request.auth.uid == uid`; `create` validates phone/email/role; `update` forbids changing `uid`, `phone`, `email`, `role`, `createdAtMs`.
3. `vehicles/{vehicleId}`: `read` allowed for all (including unauth) when reading public directory (or filtered by `isAvailable == true` plus owner reading own unavailable vehicles); `create` requires authenticated `ROLE_OWNER` with `ownerUid == auth.uid` and strict enum/bounds validation; `update`/`delete` requires `resource.data.ownerUid == auth.uid`.
4. `vehicle_images/{imageId}`: `read` allowed publicly; `create`/`update`/`delete` requires `auth.uid == ownerUid` AND `mimeType == "image/jpeg"`, `slot in [0,1,2,3]`, `sizeBytes <= 550000`, `imageBase64.size() <= 750000`, no `^data:` prefix, and owning vehicle exists.
5. `location_pings/{pingId}`: `read` allowed only where `resource.data.ownerUid == auth.uid`; `create` allowed for `ROLE_OWNER` where `ownerUid == auth.uid`, matching valid coordinate bounds and `source` enum; `update` and `delete` denied.
6. `system/status`: `read` allowed publicly; client `write` denied (`allow write: if false;` — updated solely by Firebase Admin / seed / CI release scripts).

---

## 8. Traceability Matrix (BR -> AC)

| Business Rules | Verified By Acceptance Criteria (in `docs/prd.md`) |
| --- | --- |
| BR-01 | AC-15 (Spark-only audit, zero banned features) |
| BR-02 | AC-01, AC-02 |
| BR-03 | AC-01, AC-03 |
| BR-04 | AC-03, AC-04 |
| BR-05 | AC-04, AC-15 |
| BR-06 | AC-05 |
| BR-07 | AC-06 |
| BR-08 | AC-07 |
| BR-09 | AC-08, AC-09 |
| BR-10 | AC-10 |
| BR-11 | AC-11 |
| BR-12 | AC-12 |
| BR-13 | AC-13 |
| BR-14 | AC-14 |
| BR-15 | AC-15 |

---

## 9. Validation & Error Catalog

| Code | Trigger | User-Facing Message |
| --- | --- | --- |
| `ERR_INVALID_PHONE` | Phone fails `^[6-9][0-9]{9}$` | "Enter a valid 10-digit Indian mobile number starting with 6-9." |
| `ERR_SHORT_PIN` | PIN length `< 6` | "PIN/Password must be at least 6 characters." |
| `ERR_RADIUS_RANGE` | Radius `< 1` or `> 500` | "Radius must be between 1 and 500 km." |
| `ERR_MAX_DESTINATIONS` | Attempting > 10 destinations | "Maximum 10 desired destinations allowed per vehicle." |
| `ERR_MAX_PHOTOS` | Attempting > 4 photos | "Maximum 4 photos allowed per vehicle." |
| `ERR_IMAGE_TOO_LARGE` | Compressed JPEG `> 550000` bytes or base64 `> 750000` chars | "Photo exceeds 550 KB limit even after compression. Choose a smaller image." |
| `ERR_NOMINATIM_FALLBACK` | Nominatim timeout / HTTP 429 | "Live address search busy; showing major Indian hubs." |
| `ERR_LOCATION_DENIED` | OS/Browser location denied | "Location permission denied. Pick a hub or tap the map manually." |
| `ERR_AUTH_FAILED` | Wrong PIN or existing phone | "Invalid mobile/PIN or account already exists." |
| `ERR_OFFLINE` | Network unreachable | "You appear offline. Showing cached data where available." |
