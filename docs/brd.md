# Business Requirements Document (BRD) — GaadiChahiye

- **Project Display Name:** GaadiChahiye
- **Slug:** `gaadichahiye`
- **Mission ID:** `001-gaadichahiye-firebase-mvp`
- **Version:** 1.0.0
- **Status:** Baseline Specification (Stage A)
- **Owner:** Business Analyst (`gaadichahiye-ba`)
- **Last Updated:** 2026-12-29

---

## 1. Executive Summary

GaadiChahiye is a minimalist freight transporter discovery portal and Android mobile application built for the Indian road-logistics market. It connects goods vehicle owners (`ROLE_OWNER`) with customers and lease seekers (`ROLE_CUSTOMER`) based on real-time pickup proximity (**From**) and intended return/destination routes (**To**), using great-circle Haversine radius matching.

The platform intentionally eliminates transactional marketplace friction and recurring cloud cost. Every capability runs strictly within the **Firebase Spark Free Tier** (Firebase Authentication, Cloud Firestore, and Firebase Hosting), paired with free OpenStreetMap/Nominatim mapping and an offline Indian logistics hubs fallback. All commercial negotiations, pricing confirmations, and trip bookings occur directly between parties over phone (`tel:`) or WhatsApp (`https://wa.me/91<phone>`).

---

## 2. Canonical Project Identifiers

| Attribute | Canonical Value |
| --- | --- |
| Display Name | `GaadiChahiye` |
| Slug | `gaadichahiye` |
| Firebase Project ID | `gaadichahiye-pushp` |
| Hosting URL | `https://gaadichahiye-pushp.web.app` |
| GitHub Repository | `https://github.com/pushpendrarait/gaadichahiye` |
| Android Package Name | `com.gaadichahiye.app` |
| Hosting Tier | Firebase Spark Free Plan (zero billing card required) |
| Web Stack | Firebase Hosting SPA, Firebase Web SDK `v11.6.0`, Leaflet/OpenStreetMap, Nominatim + Indian hubs fallback |
| Mobile Stack | Native Android Jetpack Compose, pure `HttpURLConnection` Firestore REST v1, `JobScheduler` (15-min periodic sync), Leaflet `WebView` + native list |

---

## 3. Business Problem & Objectives

### 3.1 Problem Statement
Empty return trips and unindexed local commercial vehicles cost Indian transporters utilization and force shippers to call intermediaries. Existing logistics apps impose heavy onboarding, OTP costs, commission fees, booking locks, and complex payment workflows that deter small fleet operators.

### 3.2 Business Objectives
1. **BO-01 — Instant Transporter Discovery:** Let customers find nearby available commercial vehicles within a configurable **From** radius (default 5 km) and optional **To** destination radius (default 5 km) in under 3 interactions, without forced login.
2. **BO-02 — Zero Recurring Infrastructure Cost:** Run 100% on Firebase Spark Free Tier, OpenStreetMap tiles, Nominatim geocoding, and embedded Indian hub coordinates—zero SMS OTP bills, zero Maps API keys, zero Cloud Storage, zero Cloud Functions.
3. **BO-03 — Lightweight Owner Onboarding & Fresh Location Data:** Allow vehicle owners to register with a 10-digit Indian mobile number + 6+ char PIN, list vehicles with up to 4 compressed inline photos and 10 desired destinations, and keep coordinates fresh via a 15-minute heartbeat.
4. **BO-04 — Frictionless Direct Contact:** Route all trip negotiation directly to native phone calls, WhatsApp chats, and external Google Maps navigation with zero platform commission or escrow.

---

## 4. Stakeholders & Actors

| Stakeholder / Role | System Role Enum | Description & Business Need |
| --- | --- | --- |
| Public Visitor (Unauthenticated) | None (Guest) | Browses available vehicles on map/list, runs From/To radius matching, inspects photos and specs, clicks Call/WhatsApp/Directions without signup. |
| Customer / Lease Seeker | `ROLE_CUSTOMER` | Registers with phone + PIN to save profile preferences, search vehicles by route and vehicle/body filters, and contact owners directly. |
| Vehicle Owner / Fleet Operator | `ROLE_OWNER` | Registers with phone + PIN, manages own vehicles, availability toggles, desired return destinations, compressed photos, and 15-minute location pings. |
| Platform Operator / Release Engineer | Seed / CLI Admin | Deploys Hosting & Firestore rules, runs idempotent seed scripts, refreshes `system/status` metrics and APK release checksums. |

---

## 5. Scope & Strict Exclusions

### 5.1 In Scope (v1.0 MVP)
- Public web discovery SPA (`https://gaadichahiye-pushp.web.app`) and Native Android app (`com.gaadichahiye.app`).
- Mobile number (`[6-9]XXXXXXXXX`) + 6+ char PIN/Password auth via Firebase Email/Password synthetic email.
- Dual-role account creation (`ROLE_OWNER`, `ROLE_CUSTOMER`).
- Owner vehicle CRUD, availability toggle, up to 10 desired destinations, up to 4 JPEG inline base64 photos.
- From/To Haversine radius matching (`5 / 10 / 25 / Custom 1..500 km`, default `5 km`) + open-route toggle + vehicle/body type filters.
- 15-minute periodic location heartbeat (Android `JobScheduler`; Web `setInterval` while tab open) plus foreground manual ping.
- Leaflet/OpenStreetMap interactive map + native list view + Nominatim geocoding with Indian hubs fallback.
- Direct `tel:`, `https://wa.me/91<phone>`, and keyless Google Maps external links.
- Operational health & APK metadata document (`system/status`).

### 5.2 Strictly Out of Scope (Hard Exclusions)
The following capabilities are prohibited in v1.0 to preserve simplicity and the zero-cost Spark contract:
- **No iOS application** (zero SwiftUI/Xcode deliverables).
- **No payments, wallets, escrow, invoicing, or GST billing.**
- **No booking checkout, trip lifecycle management, dispatch orders, or proof-of-delivery.**
- **No ratings, reviews, bidding, or reverse-auction quotes.**
- **No SMS OTP, phone-auth verification, or third-party messaging gateways.**
- **No Firebase Cloud Storage** (images live inline as base64 in Firestore).
- **No Firebase Cloud Functions** (no Blaze plan dependency).
- **No paid Google Maps Platform API keys** (Tiles via OSM; geocoding via Nominatim + static hubs; turn-by-turn via external Google Maps URL).
- **No in-app real-time chat or push notification servers (FCM backend).**

---

## 6. Numbered Business Rules (BR-01..BR-15)

| Rule ID | Title | Normative Statement |
| --- | --- | --- |
| **BR-01** | Zero-Cost Spark Boundary & Scope Freeze | The system must operate strictly on the Firebase Spark Free Tier (Auth, Cloud Firestore, Hosting). It must exclude payments, wallets, escrow, booking checkout, ratings/bidding, SMS OTP, Cloud Storage, Cloud Functions, paid Google Maps API keys, and any iOS client. |
| **BR-02** | Phone + PIN Auth via Synthetic Email | Users must authenticate using a 10-digit Indian mobile number matching `^[6-9][0-9]{9}$` and a PIN/Password of at least 6 characters. Clients map the number deterministically to `<phone>@gaadichahiye.app` on Firebase Email/Password Auth. SMS OTP and email confirmation are prohibited. |
| **BR-03** | Dual Role Governance & Immutability | Every account in `users/{uid}` must carry exactly one role: `ROLE_OWNER` or `ROLE_CUSTOMER`. Role is selected at signup and must remain immutable against client self-modification afterward. |
| **BR-04** | Public Discovery & Owner-Scoped Writes | Available vehicles, vehicle images, and `system/status` must be readable without authentication to maximize discovery reach. Creating, updating, or deleting `vehicles`, `vehicle_images`, or writing `location_pings` must be restricted to authenticated `ROLE_OWNER` users where `auth.uid == ownerUid`. |
| **BR-05** | Vehicle Enumeration & Required Fields | Every vehicle must declare a valid `vehicleType` (`THREE_WHEELER`, `MINI_TRUCK`, `PICKUP`, `TEMPO`, `LCV_14FT`, `TRUCK_19FT`, `CONTAINER_20FT`, `FLATBED`), `bodyType` (`OPEN`, `CLOSED`, `CONTAINER`, `REFRIGERATED`, `FLATBED`), positive `capacityKg`, non-negative `pricePerKm`, `title`, `vehicleNumber`, owner identifiers (`ownerUid`, `ownerName`, `ownerPhone`), and boolean `isAvailable`. |
| **BR-06** | Inline JPEG Photo Constraints | Cloud Storage is forbidden. A vehicle may store at most 4 photos (`slot` `0..3`) in `vehicle_images/{vehicleId}__{slot}` with `mimeType = "image/jpeg"`, raw base64 payload (no `data:` prefix), `sizeBytes <= 550000` (client target `<= 350000`), and `imageBase64.length <= 750000`. `vehicles.photoIds` holds at most 4 IDs; `coverImageId` references one active photo or empty/null. |
| **BR-07** | Desired Destinations Cap & Open-Route Definition | Each vehicle may list 0 to 10 `desiredDestinations` objects `{label, city, lat, lng}` with valid WGS-84 coordinates (`lat` in `[-90, 90]`, `lng` in `[-180, 180]`). A vehicle with 0 desired destinations is classified as an **open-route** vehicle. |
| **BR-08** | Search Radius Defaults & Bounds | Discovery search requires a **From** coordinate and accepts an optional **To** coordinate. Both `fromRadiusKm` and `toRadiusKm` default to `5` km, offer presets `5`, `10`, `25` km plus `Custom`, and enforce range `1 <= radiusKm <= 500`. |
| **BR-09** | Haversine Matching & Open-Route Toggle | Only vehicles with `isAvailable == true` and valid `currentLat`/`currentLng` are eligible. Distance uses the Haversine formula (`R = 6371.0 km`). A vehicle matches when `dist(from, current) <= fromRadiusKm` AND—if **To** is specified—either at least one `desiredDestination` has `dist(to, dest) <= toRadiusKm`, or the "Include open-route vehicles" toggle is ON and `desiredDestinations.length == 0`. |
| **BR-10** | Deterministic Match Sorting | Results sort ascending by `fromDistanceKm`, then ascending by best `toDistanceKm` (explicit destination matches ranked ahead of open-route matches when **To** is set), then descending by `locationUpdatedAtMs` (freshest ping first). |
| **BR-11** | 15-Minute Heartbeat & Source Attribution | Owners with `autoShareLocation == true` emit location updates every 15 minutes (`BACKGROUND_15M` via Android `JobScheduler`; `GPS` via Web `setInterval` while tab is open and visible). Manual foreground updates record `GPS` or `MANUAL`; seeded records use `SEED`. Every update refreshes `vehicles/{vehicleId}` location fields and appends a `location_pings/{pingId}` record. |
| **BR-12** | Availability Toggle & Profile Privacy | Setting `isAvailable = false` immediately excludes the vehicle from discovery results and suppresses automated background pings for it. `users/{uid}` documents are readable and writable only by the authenticated owner (`auth.uid == uid`). |
| **BR-13** | Zero-Key Geocoding & Hub Fallback | Address autocomplete and reverse geocoding use OpenStreetMap Nominatim with client throttling (`>= 1` request/sec), input debouncing, and caching. When Nominatim is unavailable or rate-limited, clients must fall back seamlessly to an embedded Indian logistics hubs list. |
| **BR-14** | Direct Peer-to-Peer Contact | Contact actions must invoke zero backend services and use standard client links: `tel:<ownerPhone>`, `https://wa.me/91<ownerPhone>?text=<urlEncoded>`, and keyless Google Maps `https://www.google.com/maps/search/?api=1&query=<lat>,<lng>`. |
| **BR-15** | Health Telemetry & APK Distribution | `system/status` must publish platform health (`status = "UP"`, `appName`, `totalVehicles`, `availableVehicles`, `activeCities`, `totalOwners`, `lastPingAtMs`, `updatedAtMs`) and Android release metadata (`apkVersion`, `apkSizeBytes`, `apkSha256`) for verifiable APK distribution without Cloud Functions. |

---

## 7. Success Metrics (KPIs)

| KPI | Target (First 30 Days Post-Launch) | Measurement Method |
| --- | --- | --- |
| Monthly Cloud Spend | `INR 0 / USD 0` | Firebase Console Spark quota monitor |
| Daily Firestore Reads | `< 40,000 / day` (80% ceiling buffer vs 50k Spark limit) | Firebase Console Usage tab |
| Daily Firestore Writes | `< 16,000 / day` (80% ceiling buffer vs 20k Spark limit) | Firebase Console Usage tab |
| Discovery Load Latency | `< 2.5 s` P95 on 4G mobile (first paint + available vehicles) | Lighthouse / QA verification |
| Valid Location Freshness | `>= 80%` of active auto-sharing vehicles pinged within 20 min while online | `locationUpdatedAtMs` audit |
| Direct Contact Conversion | Tracked client-side event count (optional local telemetry; zero paid analytics) | QA smoke confirmation of `tel:` / `wa.me` / Maps links |

---

## 8. Key Assumptions, Dependencies & Business Risks

| ID | Category | Description | Mitigation |
| --- | --- | --- | --- |
| **A-01** | Assumption | Target users carry Android smartphones (`minSdk 26+`) with active WhatsApp and mobile dialer apps. | Provide full responsive Web SPA parity for desktop and non-Android users. |
| **A-02** | Assumption | Because phone numbers are not SMS-verified, users understand listings are self-declared directory entries. | Display clear disclaimer on listing details: verify RC/DL/terms before handing over goods or money. |
| **R-01** | Risk | Firebase Spark free quota exhaustion from aggressive polling or unindexed photo reads. | Load `vehicles` metadata first; lazy-fetch `vehicle_images` only for visible cards/detail view; throttle heartbeat to 15 min; enforce read caps. |
| **R-02** | Risk | Nominatim public API rate-limits (`1 req/sec`) or temporary downtime. | Debounce search inputs (`>= 500 ms`), cache geocoding hits, allow direct map-pin click, and provide static Indian logistics hubs fallback (`BR-13`). |
| **R-03** | Risk | Phone-number spoofing without OTP verification. | Require 6+ char PIN; Firestore rules enforce `auth.uid == ownerUid`; show last ping timestamp and vehicle number for user due diligence. |
| **R-04** | Risk | Android OEM battery savers kill 15-min `JobScheduler` jobs. | Use `JobScheduler` with `setPersisted(true)` + clear owner UI showing last ping age, battery-optimization guidance, and one-tap manual "Ping Now". |
