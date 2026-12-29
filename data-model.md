# GaadiChahiye — Firebase Spark Data Model

- **Project ID:** `gaadichahiye-pushp`
- **Plan:** Firebase Spark (Free Tier ONLY) — Firebase Auth + Cloud Firestore + Firebase Hosting
- **Explicit Exclusions:** No Cloud Storage, no Cloud Functions, no Blaze-only APIs, no service account key JSON committed to repo.

---

## 1. Authentication Contract

- **Provider:** Firebase Authentication — Email/Password.
- **Synthetic Email Format:** `<10-digit-mobile>@gaadichahiye.app`
  - Mobile regex: `^[6-9][0-9]{9}$` (Indian 10-digit mobile numbers).
- **Roles:** Stored on `users/{uid}.role` and immutable after account creation:
  - `ROLE_OWNER`: Fleet/vehicle owner. Can create/update/delete own vehicles, upload/update/delete own vehicle images, and emit/view/delete own location pings.
  - `ROLE_CUSTOMER`: Shipper/customer. Can read available/listed vehicles and images, and maintain their own profile (`fullName`, etc.). Cannot create vehicles or vehicle images.

---

## 2. Entity Relationship Diagram

```mermaid
erDiagram
    USERS ||--o{ VEHICLES : owns
    USERS ||--o{ VEHICLE_IMAGES : uploads
    USERS ||--o{ LOCATION_PINGS : records
    VEHICLES ||--o{ VEHICLE_IMAGES : "has up to 4 slots"
    VEHICLES ||--o{ LOCATION_PINGS : emits

    USERS {
        string uid PK
        string phone
        string email
        string fullName
        string role
        string city
        string companyName
        bool autoShareLocation
        bool active
        number createdAtMs
        number updatedAtMs
    }

    VEHICLES {
        string vehicleId PK
        string ownerUid FK
        string ownerPhone
        string ownerName
        string title
        string vehicleNumber
        string vehicleType
        string bodyType
        number capacityKg
        number pricePerKm
        bool isAvailable
        number currentLat
        number currentLng
        string currentCity
        string currentAddress
        string locationSource
        number locationUpdatedAtMs
        list desiredDestinations
        list photoIds
        string coverImageId
        string notes
        number createdAtMs
        number updatedAtMs
    }

    VEHICLE_IMAGES {
        string imageId PK
        string vehicleId FK
        string ownerUid FK
        int slot
        string mimeType
        int sizeBytes
        string imageBase64
        number createdAtMs
        number updatedAtMs
    }

    LOCATION_PINGS {
        string pingId PK
        string vehicleId FK
        string ownerUid FK
        number lat
        number lng
        string city
        string address
        string source
        number accuracyMeters
        number createdAtMs
    }

    SYSTEM {
        string docId PK
        string status
        string appName
        int totalVehicles
        int availableVehicles
        int activeCities
        list activeCityNames
        int totalOwners
        number lastPingAtMs
        number updatedAtMs
        string apkVersion
        int apkSizeBytes
        string apkSha256
    }
```

---

## 3. Collections & Field Schemas

### 3.1 `users/{uid}`

Document ID must equal Firebase Auth `uid`.

| Field | Type | Required | Constraints / Rules | Notes |
| --- | --- | --- | --- | --- |
| `uid` | string | Yes | Must equal `{uid}` and immutable on update | Auth UID |
| `phone` | string | Yes | Matches `^[6-9][0-9]{9}$`; immutable on update | 10-digit Indian mobile |
| `email` | string | Yes | Case-insensitive match to `request.auth.token.email`; immutable on update | `<phone>@gaadichahiye.app` |
| `fullName` | string | Yes | Length `2..100` | Display name |
| `role` | string | Yes | `'ROLE_OWNER'` or `'ROLE_CUSTOMER'`; immutable on update | Authorization role |
| `city` | string | No | City name | Home/base city |
| `companyName` | string | No | Fleet name (empty string for customers) | Owner company label |
| `autoShareLocation` | bool | No | `true` for owners, `false` for customers | 15-min heartbeat toggle |
| `active` | bool | No | Default `true` | Soft flag |
| `isSeed` | bool | No | `true` only for seed docs | Used by seed tooling |
| `createdAtMs` | int | No | Epoch ms | Creation timestamp |
| `updatedAtMs` | int | No | Epoch ms | Last update timestamp |

### 3.2 `vehicles/{vehicleId}`

Commercial vehicle catalog. Separate from `vehicle_images` so browse queries stay lightweight and minimize Spark bandwidth.

| Field | Type | Required | Constraints / Rules | Notes |
| --- | --- | --- | --- | --- |
| `vehicleId` | string | No | Matches doc ID | Convenience copy |
| `ownerUid` | string | Yes | Must equal `request.auth.uid` on create; immutable on update | Owner Auth UID |
| `ownerPhone` | string | Yes | Matches `^[6-9][0-9]{9}$` | Direct call/WhatsApp contact |
| `ownerName` | string | No | Display name | Denormalized for fast cards |
| `title` | string | Yes | Length `2..100` | Make/model label |
| `vehicleNumber` | string | Yes | Length `4..20` | Indian registration plate |
| `vehicleType` | string | Yes | See `VEHICLE_TYPE` enum | Body/chassis class |
| `bodyType` | string | Yes | See `BODY_TYPE` enum | Cargo enclosure type |
| `capacityKg` | number | Yes | `int` or `float`, `> 0` | Max payload in kg |
| `pricePerKm` | number | Yes | `int` or `float`, `> 0` | Rate in INR per km |
| `isAvailable` | bool | Yes | Boolean | Listed availability |
| `currentLat` | number | Yes | `int` or `float`, `-90..90` | Latest latitude |
| `currentLng` | number | Yes | `int` or `float`, `-180..180` | Latest longitude |
| `currentCity` | string | No | City name | Used by browse filter index |
| `currentAddress` | string | No | Locality / industrial hub | Shown in detail cards |
| `locationSource` | string | Yes | See `LOCATION_SOURCE` enum | Source of latest fix |
| `locationUpdatedAtMs` | int | No | Epoch ms | Drives live green badge & sorting |
| `desiredDestinations` | list | Yes | `size() <= 10` of `{label, city, lat, lng}` maps | Empty `[]` means open to any route |
| `photoIds` | list | Yes | `size() <= 4` | Document IDs in `vehicle_images`; `[]` renders vector card |
| `coverImageId` | string | No | First photo ID or `""` | Cover thumbnail ID |
| `notes` | string | No | Short description | Optional loading notes |
| `isSeed` | bool | No | `true` only for seed docs | Preserved safely by default |
| `createdAtMs` | int | No | Epoch ms | Creation timestamp |
| `updatedAtMs` | int | No | Epoch ms | Last edit timestamp |

### 3.3 `vehicle_images/{imageId}`

Base64-encoded JPEG photos stored directly in Firestore to avoid Cloud Storage billing.

- **Client Target:** Compress every uploaded JPEG to **<= 400 KB raw** (~533 KB base64) and max ~1280 px longest edge.
- **Rules Ceiling:** `sizeBytes <= 550000` and `imageBase64.size() <= 750000` so documents always remain well below Firestore's 1 MiB document cap while avoiding boundary rejections across compression libraries.

| Field | Type | Required | Constraints / Rules | Notes |
| --- | --- | --- | --- | --- |
| `imageId` | string | No | Matches doc ID | Convenience copy |
| `vehicleId` | string | Yes | Non-empty string | Parent vehicle ID |
| `ownerUid` | string | Yes | Must equal `request.auth.uid` on create; immutable on update | Uploader UID |
| `slot` | int | Yes | Integer `0..3` | Display order slot (max 4 photos) |
| `mimeType` | string | Yes | Must equal `'image/jpeg'` | Strict JPEG format |
| `sizeBytes` | int | Yes | Integer `1..550000` | Raw JPEG byte length (client targets `<= 400000`) |
| `imageBase64` | string | Yes | Length `1..750000` | Raw base64 payload (no data URL prefix recommended) |
| `createdAtMs` | int | No | Epoch ms | Upload timestamp |
| `updatedAtMs` | int | No | Epoch ms | Replacement timestamp |

### 3.4 `location_pings/{pingId}`

Append-only telemetry log for vehicle location updates (GPS, manual pin, 15-minute background worker, or seed).

| Field | Type | Required | Constraints / Rules | Notes |
| --- | --- | --- | --- | --- |
| `pingId` | string | No | Matches doc ID | Convenience copy |
| `vehicleId` | string | Yes | Non-empty string | Vehicle being updated |
| `ownerUid` | string | Yes | Must equal `request.auth.uid` on create | Owner Auth UID |
| `lat` | number | Yes | `int` or `float`, `-90..90` | Ping latitude |
| `lng` | number | Yes | `int` or `float`, `-180..180` | Ping longitude |
| `city` | string | No | City name | Reverse-geocoded or manual city |
| `address` | string | No | Area / hub | Optional locality |
| `source` | string | Yes | See `LOCATION_SOURCE` enum | Fix origin |
| `accuracyMeters` | number | No | Positive meters | Optional GPS accuracy |
| `isSeed` | bool | No | `true` only for seed docs | Seed marker |
| `createdAtMs` | int | No | Epoch ms | Timestamp of ping |

### 3.5 `system/status`

Single public read-only health and release metadata document.

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| `status` | string | Yes | `"UP"` when operational |
| `appName` | string | Yes | `"GaadiChahiye"` |
| `totalVehicles` | int | Yes | Total vehicles currently stored |
| `availableVehicles` | int | Yes | Vehicles with `isAvailable == true` |
| `activeCities` | int | Yes | Count of distinct cities across vehicles |
| `activeCityNames` | list | No | Sorted distinct city names across vehicles |
| `totalOwners` | int | Yes | Count of `users` with `role == 'ROLE_OWNER'` |
| `lastPingAtMs` | int | Yes | Latest `locationUpdatedAtMs` / ping timestamp |
| `updatedAtMs` | int | Yes | Last status update timestamp |
| `apkVersion` | string | Yes | Current Android APK version (initial `"1.0.0"`) |
| `apkSizeBytes` | int | Yes | APK byte size (`0` before first release) |
| `apkSha256` | string | Yes | SHA-256 checksum (`""` before first release) |

---

## 4. Enum Definitions

| Enum | Allowed Values |
| --- | --- |
| `ROLE` | `ROLE_OWNER`, `ROLE_CUSTOMER` |
| `VEHICLE_TYPE` | `THREE_WHEELER`, `MINI_TRUCK`, `PICKUP`, `TEMPO`, `LCV_14FT`, `TRUCK_19FT`, `CONTAINER_20FT`, `FLATBED` |
| `BODY_TYPE` | `OPEN`, `CLOSED`, `CONTAINER`, `REFRIGERATED`, `FLATBED` |
| `LOCATION_SOURCE` | `GPS`, `MANUAL`, `BACKGROUND_15M`, `SEED` |

---

## 5. Firestore Security Rules Matrix

All unspecified paths are explicitly denied (`allow read, write: if false`).

| Collection | Read | Create | Update | Delete |
| --- | --- | --- | --- | --- |
| `users/{uid}` | `signedIn()` & self | `signedIn()` & self & valid role/phone/email/fullName | `signedIn()` & self & `uid`/`phone`/`email`/`role` immutable & valid `fullName` | Denied |
| `vehicles/{vehicleId}` | `signedIn()` | `signedIn()` & `isOwnerRole()` & `ownerUid == auth.uid` & `validVehicleData()` | `signedIn()` & `resource.ownerUid == auth.uid` & `ownerUid` immutable & `validVehicleData()` | `signedIn()` & `resource.ownerUid == auth.uid` |
| `vehicle_images/{imageId}` | `signedIn()` | `signedIn()` & `isOwnerRole()` & `ownerUid == auth.uid` & `validImage()` | `signedIn()` & `resource.ownerUid == auth.uid` & `ownerUid` immutable & `validImage()` | `signedIn()` & `resource.ownerUid == auth.uid` |
| `location_pings/{pingId}` | `signedIn()` & `resource.ownerUid == auth.uid` | `signedIn()` & `ownerUid == auth.uid` & valid `lat`/`lng`/`vehicleId`/`source` | Denied (append-only) | `signedIn()` & `resource.ownerUid == auth.uid` |
| `system/status` | Public (`docId == 'status'`) | `signedIn()` & `docId == 'status'` | `signedIn()` & `docId == 'status'` | Denied |

**Spark Quota Notes:**
- `isOwnerRole()` performs one `exists()`/`get()` lookup only on vehicle/image creation (`vehicles`, `vehicle_images`).
- `location_pings` intentionally omits `isOwnerRole()` so 15-minute background telemetry writes do not burn extra Firestore reads.
- Numeric rule checks use `(val is int || val is float)` so both whole numbers and decimals pass validation cleanly.

---

## 6. Composite Indexes (`firestore.indexes.json`)

| Collection | Fields & Order | Primary Query |
| --- | --- | --- |
| `vehicles` | `isAvailable` ASC, `locationUpdatedAtMs` DESC | Customer browse feed sorted by freshest ping |
| `vehicles` | `ownerUid` ASC, `updatedAtMs` DESC | Owner fleet dashboard |
| `vehicles` | `isAvailable` ASC, `vehicleType` ASC, `locationUpdatedAtMs` DESC | Browse filtered by vehicle type |
| `vehicles` | `isAvailable` ASC, `currentCity` ASC, `locationUpdatedAtMs` DESC | Browse filtered by current city |
| `vehicles` | `isAvailable` ASC, `desiredDestinations` CONTAINS, `locationUpdatedAtMs` DESC | Browse filtered by desired destination |
| `vehicle_images` | `vehicleId` ASC, `slot` ASC | Load vehicle gallery photos in order |
| `location_pings` | `vehicleId` ASC, `createdAtMs` DESC | Per-vehicle ping history |
| `location_pings` | `ownerUid` ASC, `createdAtMs` DESC | Owner telemetry history |

---

## 7. Seed Dataset (`scripts/seed-firebase.cjs`)

- Authenticates using local `firebase-tools` OAuth credentials (`~/.config/configstore/firebase-tools.json` + `%APPDATA%\npm\node_modules\firebase-tools\lib\auth`). No `serviceAccountKey.json` required.
- Default mode is **safe idempotent upsert (`--preserve-non-seed`)**: user-added Auth users, vehicles, images, and pings are never wiped.
- Pass `--reset` only when a full clean slate reset is explicitly intended.

### Seed Auth Users (password: `123456`)

| Email | Phone | Full Name | Role | Operating Hub |
| --- | --- | --- | --- | --- |
| `9820011001@gaadichahiye.app` | `9820011001` | Rajesh Sharma | `ROLE_OWNER` | Mumbai / Pune / Ahmedabad |
| `9820011002@gaadichahiye.app` | `9820011002` | Vikram Patil | `ROLE_OWNER` | Delhi / NCR / Jaipur |
| `9820011003@gaadichahiye.app` | `9820011003` | Suresh Reddy | `ROLE_OWNER` | Bengaluru / Hyderabad |
| `9810099001@gaadichahiye.app` | `9810099001` | Priya Nair | `ROLE_CUSTOMER` | Mumbai |

### Seed Commercial Vehicles (10 vehicles across 10 cities)

| Doc ID | Vehicle | Plate | Type / Body | Capacity | Price/km | City / Area | Available | Desired Destinations |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `veh_seed_01` | Tata Ace Gold Diesel | `MH-01-CV-4410` | `MINI_TRUCK` / `OPEN` | 750 kg | INR 18 | Mumbai / Andheri East MIDC | Yes | Pune, Nashik, Surat |
| `veh_seed_02` | Ashok Leyland Dost+ LS | `MH-04-DK-8821` | `PICKUP` / `CLOSED` | 1500 kg | INR 22 | Thane / Bhiwandi Logistics Hub | Yes | Mumbai, Pune, Ahmedabad |
| `veh_seed_03` | Eicher Pro 2049 14ft | `MH-12-PQ-3109` | `LCV_14FT` / `CONTAINER` | 4500 kg | INR 34 | Pune / Chakan Industrial Phase II | Yes | `[]` *(open-route test)* |
| `veh_seed_04` | BharatBenz 1923C 20ft Container | `GJ-01-HT-7204` | `CONTAINER_20FT` / `CONTAINER` | 15000 kg | INR 75 | Ahmedabad / Sanand Auto Hub | Yes | Mumbai, Pune, Surat |
| `veh_seed_05` | Mahindra Treo Zor Cargo | `DL-1L-AA-5912` | `THREE_WHEELER` / `CLOSED` | 500 kg | INR 14 | Delhi / Okhla Industrial Estate Ph-3 | Yes | Noida, Gurugram |
| `veh_seed_06` | Tata Intra V30 Pickup | `HR-26-ET-6634` | `PICKUP` / `REFRIGERATED` | 1300 kg | INR 28 | Gurugram / Udyog Vihar Phase IV | Yes | Delhi, Jaipur, Chandigarh |
| `veh_seed_07` | Force Traveller Tempo 4020 | `UP-16-CT-9045` | `TEMPO` / `CLOSED` | 2500 kg | INR 26 | Noida / Sector 63 Freight Park | No | Delhi, Agra, Lucknow |
| `veh_seed_08` | Tata 1512 LPT 19ft Truck | `RJ-14-GL-2278` | `TRUCK_19FT` / `OPEN` | 9500 kg | INR 52 | Jaipur / Vishwakarma Industrial Area | Yes | Delhi, Gurugram, Ahmedabad |
| `veh_seed_09` | Eicher Pro 2095XP Flatbed | `KA-01-AJ-5580` | `FLATBED` / `FLATBED` | 7200 kg | INR 46 | Bengaluru / Peenya Industrial Area | Yes | Hyderabad, Chennai, Hosur |
| `veh_seed_10` | Ashok Leyland Partner 14ft | `TS-07-UB-1142` | `LCV_14FT` / `OPEN` | 3500 kg | INR 31 | Hyderabad / LB Nagar Transport Yard | Yes | Bengaluru, Vijayawada, Pune |

- All seeded vehicles start with `photoIds: []` so clients render crisp vector truck cards until owners upload real JPEGs via the app.
- Every vehicle receives a corresponding `location_pings/ping_seed_XX` doc with a fresh timestamp (`Date.now() - random 2..12 min`) so live green badges appear immediately after seeding.
