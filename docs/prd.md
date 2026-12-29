# Product Requirements Document (PRD) — GaadiChahiye

- **Product:** GaadiChahiye (`gaadichahiye`)
- **Mission:** `001-gaadichahiye-firebase-mvp`
- **Platforms:** Firebase Hosting Web SPA + Native Android Jetpack Compose (NO iOS)
- **Version:** 1.0.0
- **Owner:** Business Analyst (`gaadichahiye-ba`)
- **Last Updated:** 2026-12-29

---

## 1. Product Vision & Principles

GaadiChahiye is a fast, clutter-free freight vehicle directory: **pick where you need a truck (From), optionally pick where it must go (To), adjust the radius, and call or WhatsApp the owner.**

Design principles:
1. **Zero-Friction Discovery:** Open the app/site and immediately view available vehicles on map and list—no login wall.
2. **Low-Bandwidth First:** Optimized for Indian 3G/4G networks with compact JPEG base64 thumbnails, lazy photo loading, and static city hub fallbacks.
3. **Radical Minimalism:** Zero checkout screens, zero payment wallets, zero rating popups, zero ad clutter.
4. **Web & Android Parity:** Identical data contract, matching logic, auth semantics, and contact links across `https://gaadichahiye-pushp.web.app` and `com.gaadichahiye.app`.

---

## 2. User Personas

| Persona | Role | Context & Goals | Pain Points |
| --- | --- | --- | --- |
| **Ramesh Yadav** (Owner-Driver) | `ROLE_OWNER` | Operates a 14ft LCV between Pune, Nashik, and Mumbai. Wants return loads with zero broker cut. | Hates OTP failures, commission apps, and complex booking screens. Wants a 1-tap "Available" toggle and automatic 15-min location sharing. |
| **Ananya Verma** (Dispatch Coordinator) | `ROLE_CUSTOMER` | Books ad-hoc pickups for an SME warehouse in Indore. Needs to verify truck size, body type, capacity, and rate/km fast. | Wastes time calling unavailable trucks or brokers. Needs exact radius filters and direct owner contact on WhatsApp. |
| **Walk-in Shipper** | Guest (Unauthenticated) | Urgent one-off shifting or commercial freight requirement. | Abandons apps that force account creation before showing vehicles. |

---

## 3. Core User Journeys

### 3.1 Guest / Customer Discovery Journey
1. Open Web SPA or Android app → land directly on **Discover** (Map + List split/toggle).
2. Enter **From** location (current GPS, Nominatim autocomplete, Indian hub quick-pick, or tap map pin). Default radius: `5 km`.
3. Optionally enter **To** destination. Default radius: `5 km`.
4. Optionally pick radius preset (`5 km`, `10 km`, `25 km`, `Custom 1..500 km`), toggle **"Include open-route vehicles"** (vehicles with 0 `desiredDestinations`), and filter by `vehicleType` / `bodyType`.
5. Review matched results sorted by From distance → To distance → freshest ping.
6. Open vehicle detail sheet to inspect photos (up to 4), capacity, rate/km, desired routes, notes, last ping time/source, and location on map.
7. Tap **Call** (`tel:`), **WhatsApp** (`https://wa.me/91<phone>`), or **Directions** (external Google Maps URL).

### 3.2 Owner Registration & Listing Journey
1. Open **Auth** → select **Register** → choose **Vehicle Owner (`ROLE_OWNER`)**.
2. Enter 10-digit mobile (`[6-9]XXXXXXXXX`), 6+ char PIN/Password, Full Name, City, optional Company Name.
3. App registers `<phone>@gaadichahiye.app` on Firebase Auth and creates `users/{uid}` with `autoShareLocation = true`.
4. Open **My Fleet** → **Add Vehicle** → enter title, vehicle number, vehicle type, body type, capacity (kg), price/km, notes, availability (`true`).
5. Set current location via **Use GPS**, Nominatim search, Indian hub picker, or map pin drag/tap.
6. Add up to 10 **Desired Destinations** (`label`, `city`, `lat`, `lng`). Leave empty for open-route.
7. Upload up to 4 photos (client auto-compresses JPEG to `<= 350 KB`, max `550 KB`); choose cover photo.
8. Save → vehicle becomes immediately discoverable and eligible for 15-minute heartbeats.

### 3.3 Continuous 15-Minute Location Heartbeat Journey
- **Android:** When owner is signed in, `autoShareLocation == true`, and at least one vehicle has `isAvailable == true`, `JobScheduler` fires every 15 minutes (`BACKGROUND_15M`), updating active vehicle coordinates + appending `location_pings/{pingId}`. Owner can also tap **Ping Location Now** in foreground (`GPS`).
- **Web SPA:** While owner's tab remains open and visible with `autoShareLocation == true`, a `setInterval` fires every 15 minutes (`GPS`) plus manual **Ping Now** (`GPS` or `MANUAL`).

---

## 4. Functional Requirements (FR-01..FR-20)

| FR ID | Requirement | Traceability | Priority | Platforms |
| --- | --- | --- | --- | --- |
| **FR-01** | Register/Sign in using 10-digit Indian mobile (`^[6-9][0-9]{9}$`) + 6+ char PIN via `<phone>@gaadichahiye.app`. No OTP. | BR-02 | P0 | Web, Android |
| **FR-02** | Select `ROLE_OWNER` or `ROLE_CUSTOMER` on registration; persist immutable role in `users/{uid}`. | BR-03 | P0 | Web, Android |
| **FR-03** | Persist auth session across reloads/restarts and support explicit Sign Out + token refresh on Android REST. | BR-02 | P0 | Web, Android |
| **FR-04** | Profile screen allowing edits to `fullName`, `city`, `companyName`, and `autoShareLocation` toggle (never `role`, `phone`, or `email`). | BR-03, BR-11, BR-12 | P1 | Web, Android |
| **FR-05** | Create, edit, and delete `vehicles/{vehicleId}` restricted to owning `ROLE_OWNER`, validating enums and numeric bounds. | BR-04, BR-05 | P0 | Web, Android |
| **FR-06** | Toggle `isAvailable` directly from owner fleet card in 1 tap; immediately updates Firestore and search visibility. | BR-12 | P0 | Web, Android |
| **FR-07** | Add/remove/reorder up to 10 `desiredDestinations` (`{label, city, lat, lng}`) via Nominatim search, Indian hubs, or map tap. | BR-07, BR-13 | P0 | Web, Android |
| **FR-08** | Upload, replace, delete, and designate cover for up to 4 JPEG photos (`slot 0..3`) compressed client-side (`<=350 KB` target, `<=550 KB` hard cap, raw base64 `<=750,000` chars). | BR-06 | P0 | Web, Android |
| **FR-09** | Public Discover view loads available vehicles (`isAvailable == true`) without authentication; lazy-loads photo docs to protect Spark read quota. | BR-01, BR-04 | P0 | Web, Android |
| **FR-10** | From / To search selectors with radius controls: default `5 km`, presets `5 / 10 / 25 km`, and `Custom` input (`1..500 km`). | BR-08 | P0 | Web, Android |
| **FR-11** | Client-side Haversine matching for **From** radius and optional **To** destination radius across all `desiredDestinations`. | BR-09 | P0 | Web, Android |
| **FR-12** | Toggle **"Include open-route vehicles"** (enabled optionally when **To** is specified) to include available vehicles with `desiredDestinations.length == 0`. | BR-09 | P0 | Web, Android |
| **FR-13** | Optional filters for `vehicleType` and `bodyType` plus deterministic sorting (From km asc, To km asc, `locationUpdatedAtMs` desc). | BR-05, BR-10 | P1 | Web, Android |
| **FR-14** | Interactive Leaflet + OpenStreetMap map with pickup/destination radius circles, vehicle markers, and synchronized list view. | BR-01, BR-13 | P0 | Web, Android (`WebView`) |
| **FR-15** | Nominatim forward/reverse geocoding with `>= 1s` throttle, debounce, and fallback to embedded Indian logistics hubs dataset. | BR-13 | P0 | Web, Android |
| **FR-16** | Vehicle detail sheet showing gallery (up to 4 photos), specs, rate/km, notes, desired routes, last location age + source badge, and static safety notice. | BR-05, BR-06, BR-11 | P0 | Web, Android |
| **FR-17** | Direct action buttons: `tel:<ownerPhone>`, `https://wa.me/91<ownerPhone>?text=<msg>`, and external Google Maps link (no API key). | BR-14 | P0 | Web, Android |
| **FR-18** | Manual foreground location ping (`GPS` or `MANUAL`) updating vehicle coordinates and writing immutable `location_pings/{pingId}`. | BR-11 | P0 | Web, Android |
| **FR-19** | Periodic 15-minute background/foreground heartbeat: Android `JobScheduler` (`BACKGROUND_15M`) + Web `setInterval` (`GPS`) while tab open & visible. | BR-11, BR-12 | P0 | Web, Android |
| **FR-20** | System Status & Android APK download panel rendering `system/status` metrics (`totalVehicles`, `availableVehicles`, `activeCities`, `apkVersion`, `apkSizeBytes`, `apkSha256`). | BR-15 | P1 | Web (primary), Android (about) |

---

## 5. Screen Inventory

| Screen / View | Access | Web Route / Tab | Android Composable Screen | Primary Actions |
| --- | --- | --- | --- | --- |
| Discover (Map + List) | Public | `#/discover` (default `/`) | `DiscoverScreen` | Set From/To, adjust radii, filter type/body, toggle open-route, switch Map/List |
| Vehicle Detail | Public | `#/vehicle/:vehicleId` (drawer/modal) | `VehicleDetailSheet` / `VehicleDetailScreen` | Swipe photos, inspect routes/freshness, Call, WhatsApp, Directions |
| Auth (Login / Register) | Public | `#/auth` | `AuthScreen` | Mobile + PIN sign in/up, select role (`ROLE_OWNER`/`ROLE_CUSTOMER`) |
| My Fleet | `ROLE_OWNER` | `#/fleet` | `OwnerFleetScreen` | Toggle availability, Ping Now, edit/delete vehicles, add new vehicle |
| Vehicle Editor | `ROLE_OWNER` | `#/fleet/new` & `#/fleet/:id/edit` | `VehicleEditorScreen` | Edit fields, set location pin, manage <=10 destinations, upload <=4 photos |
| Profile & Heartbeat | Authenticated | `#/profile` | `ProfileScreen` | Edit name/city/company, toggle `autoShareLocation`, inspect last ping, Sign Out |
| Status & APK Download | Public | `#/status` (or footer modal) | `AboutStatusDialog` | View `system/status`, download APK + verify SHA-256 checksum |

---

## 6. Acceptance Criteria (Given-When-Then)

- **AC-01 (BR-02, FR-01) — Valid Phone + PIN Registration:**
  - **Given** an unauthenticated user on the Register form,
  - **When** they submit mobile `9876543210`, PIN `123456`, role `ROLE_OWNER`, name `Ramesh Yadav`, and city `Pune`,
  - **Then** Firebase Auth creates `9876543210@gaadichahiye.app`, `users/{uid}` is saved with `role: "ROLE_OWNER"`, and the user lands on `My Fleet` without any SMS OTP prompt.

- **AC-02 (BR-02, FR-01) — Invalid Mobile or Short PIN Rejection:**
  - **Given** an unauthenticated user on Auth,
  - **When** they submit mobile `5123456789` (does not start with `6-9`), 9 digits, or PIN `12345` (< 6 chars),
  - **Then** submission is blocked client-side with an explicit validation message and zero Auth network calls occur.

- **AC-03 (BR-03, FR-02, FR-04) — Immutable Role Enforcement:**
  - **Given** a signed-in `ROLE_CUSTOMER`,
  - **When** a tampered client request attempts to update `users/{uid}.role` to `ROLE_OWNER` or create a `vehicles/{id}` document,
  - **Then** Firestore security rules reject the write with HTTP 403 / `permission-denied`.

- **AC-04 (BR-04, FR-09) — Guest Discovery Access:**
  - **Given** an unauthenticated visitor opens `https://gaadichahiye-pushp.web.app` or launches the Android app,
  - **When** available vehicles exist in Firestore,
  - **Then** the Discover view displays those vehicles on the map and list with no login redirect.

- **AC-05 (BR-06, FR-08) — Inline JPEG Compression & Slot Cap:**
  - **Given** an owner uploads a 3.2 MB PNG/JPEG photo into slot `0`,
  - **When** the client compresses and saves it,
  - **Then** the stored `vehicle_images/{vehicleId}__0` document has `mimeType: "image/jpeg"`, `sizeBytes <= 550000` (targeted `<= 350000`), `imageBase64` with NO `data:` prefix and length `<= 750000`; attempting to add a 5th photo is rejected.

- **AC-06 (BR-07, FR-07) — Desired Destinations Cap:**
  - **Given** an owner edits a vehicle that already has 10 `desiredDestinations`,
  - **When** they attempt to add an 11th destination,
  - **Then** the UI disables/blocks addition with a clear "Maximum 10 destinations" message, and Firestore rules reject arrays longer than 10.

- **AC-07 (BR-08, FR-10) — Radius Defaults & Bounds:**
  - **Given** a user opens Discover fresh,
  - **When** inspecting the From and To radius controls,
  - **Then** both default to `5 km` with quick presets `5`, `10`, `25` km and `Custom`; entering `0` or `501` in Custom shows a validation error enforcing `1..500 km`.

- **AC-08 (BR-09, FR-11) — From + To Haversine Matching:**
  - **Given** Vehicle A is `3.2 km` from **From** with a destination `4.1 km` from **To**, Vehicle B is `3.0 km` from **From** with a destination `18.0 km` from **To**, and Vehicle C is `9.0 km` from **From** with a destination `1.0 km` from **To**,
  - **When** user searches with `fromRadiusKm = 5`, `toRadiusKm = 5`, and "Include open-route" OFF,
  - **Then** only Vehicle A appears in results.

- **AC-09 (BR-09, FR-12) — Open-Route Inclusion Toggle:**
  - **Given** Vehicle D is `2.5 km` from **From**, `isAvailable = true`, and `desiredDestinations = []`,
  - **When** user searches with **To** specified, `fromRadiusKm = 5`, `toRadiusKm = 5`:
    - with "Include open-route" **OFF**, Vehicle D is excluded;
    - with "Include open-route" **ON**, Vehicle D is included and labeled **Open Route**, ranked after explicit **To** matches.

- **AC-10 (BR-10, FR-13) — Deterministic Sorting:**
  - **Given** Vehicle X (`fromDistanceKm = 2.0`, `updatedAt = T1`) and Vehicle Y (`fromDistanceKm = 2.0`, `updatedAt = T2 > T1`), both matching From (and To if set with equal To distance),
  - **When** results render,
  - **Then** Vehicle Y renders before Vehicle X.

- **AC-11 (BR-11, FR-18, FR-19) — 15-Minute Heartbeat & Ping Audit:**
  - **Given** an owner has `autoShareLocation = true` and one available vehicle,
  - **When** the 15-minute `JobScheduler` job fires on Android (or `setInterval` fires on an open Web tab),
  - **Then** `vehicles/{vehicleId}` updates `currentLat`, `currentLng`, `locationUpdatedAtMs`, and `locationSource` (`BACKGROUND_15M` on Android job; `GPS` on Web) AND appends a matching `location_pings/{pingId}` document.

- **AC-12 (BR-12, FR-06) — Unavailable Exclusion & Heartbeat Pause:**
  - **Given** an owner toggles `isAvailable` from `true` to `false`,
  - **When** a customer refreshes Discover or the next 15-minute Android job executes,
  - **Then** the vehicle does not appear in discovery results and the background job skips pinging that vehicle.

- **AC-13 (BR-13, FR-15) — Nominatim Offline/Rate-Limit Fallback:**
  - **Given** Nominatim returns HTTP 429 or times out,
  - **When** a user searches "Pune" or "Nagpur" in From/To or Vehicle Editor,
  - **Then** the client seamlessly suggests matching coordinates from the embedded Indian logistics hubs list without crashing or blocking search.

- **AC-14 (BR-14, FR-17) — Direct Contact URIs:**
  - **Given** a vehicle owned by phone `9876543210` at `(18.5204, 73.8567)`,
  - **When** a visitor taps Call, WhatsApp, and Directions,
  - **Then** the client opens `tel:9876543210`, `https://wa.me/919876543210?text=<encoded-vehicle-summary>`, and `https://www.google.com/maps/search/?api=1&query=18.5204,73.8567`, respectively.

- **AC-15 (BR-15, FR-20) — System Status & Zero-Feature Leak Verification:**
  - **Given** the production Web SPA and Android APK are inspected,
  - **When** visiting `#/status` and auditing all screens/bundles,
  - **Then** `system/status` displays live counts plus `apkVersion`, `apkSizeBytes`, and `apkSha256`, and zero payment, escrow, booking checkout, OTP, rating, bidding, or paid Google Maps UI/SDK references exist.

---

## 7. Non-Functional Requirements

| Category | Requirement |
| --- | --- |
| Performance | First meaningful load `< 2.5 s` on 4G; Haversine matching of 500 vehicles `< 25 ms` on client. |
| Accessibility | Minimum 48dp touch targets on Android; WCAG AA color contrast; descriptive `aria-label` / `contentDescription` on icon controls. |
| Resilience | Graceful offline banner, cached hub list, clear retry actions, no uncaught crashes on missing GPS permissions or null optional fields. |
| Security & Privacy | TLS everywhere; Firestore rules deny all unmatched paths; no hardcoded admin/service-account keys in client builds; owner phone visible only on intentionally public active listings. |
| Compatibility | Web: Chrome/Edge/Safari/Firefox last 2 versions (desktop & mobile). Android: `minSdk 26` (Android 8.0) through latest stable SDK; zero iOS. |
| Spark Quota Safety | Zero background polling loops on Discover; photos fetched on demand; owner heartbeat interval strictly `>= 15` minutes. |

---

## 8. Out-of-Scope Confirmation
Per `BR-01`, the following will NOT be designed, built, or shipped: iOS app, payments/wallets/escrow, booking checkout, trip status tracking, ratings/reviews, bidding, SMS OTP, Cloud Storage, Cloud Functions, paid Google Maps keys, or in-app messaging servers.
