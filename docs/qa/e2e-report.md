# GaadiChahiye Live Firebase Spark E2E & Security Rules QA Report

- **Project ID:** `gaadichahiye-pushp`
- **Hosting URL:** `https://gaadichahiye-pushp.web.app`
- **Test Script:** [`tests/verify-firebase-e2e.cjs`](../../tests/verify-firebase-e2e.cjs)
- **Run Timestamp:** `2026-12-29T06:32:35.477Z` (duration: ~24s)
- **Backend Mode:** Live Firebase Spark (Auth + Cloud Firestore REST + Hosting, zero mocks)
- **Result:** **28 / 28 PASS (0 FAIL)**

## Test Matrix

| ID | Category | Verification | Result | Live Evidence |
| --- | --- | --- | --- | --- |
| 1.1 | Public Health | `GET /documents/system/status` | PASS | HTTP 200 (1865ms), `status=UP`, `totalVehicles=10`, `availableVehicles=9`, `activeCities=10` |
| 2.1 | Unauth Privacy | `GET /documents/vehicles` unauthenticated | PASS | HTTP 403 (331ms) |
| 2.2 | Unauth Privacy | `GET /documents/users` unauthenticated | PASS | HTTP 403 (1364ms) |
| 3.1 | Auth Sign-In | Owner Demo (`9820011001@gaadichahiye.app`) | PASS | HTTP 200 (508ms), `uid=3yGBga5wRkPmfazczpUMTfXTFDv2`, `expiresIn=3600s` |
| 3.2 | Auth Sign-In | Customer Demo (`9810099001@gaadichahiye.app`) | PASS | HTTP 200 (322ms), `uid=w1cHT2CudPUhZ6b1TSbyzbrTxtF3`, `expiresIn=3600s` |
| 4.1 | Token Refresh | `securetoken.googleapis.com/v1/token` | PASS | HTTP 200 (403ms), `user_id=3yGBga5wRkPmfazczpUMTfXTFDv2`, `expires_in=3600s` |
| 5.1 | Customer RBAC | List `vehicles` (>= 10 docs) | PASS | HTTP 200, `count=10` |
| 5.2 | Customer RBAC | Read own `users/<customerUid>` | PASS | HTTP 200 (1214ms), `role=ROLE_CUSTOMER` |
| 5.3 | Customer RBAC | Read other `users/<ownerUid>` denied | PASS | HTTP 403 (385ms) |
| 5.4 | Customer RBAC | Create vehicle denied (`isOwnerRole()` enforced) | PASS | HTTP 403 (1268ms) |
| 5.5 | Customer RBAC | Update owner vehicle `veh_seed_01` denied | PASS | HTTP 403 (440ms) |
| 5.6 | Customer RBAC | Delete owner vehicle `veh_seed_01` denied | PASS | HTTP 403 (1191ms) |
| 6.1 | Owner CRUD | Create valid `vehicles/veh_qa_e2e_temp` | PASS | HTTP 200 (502ms) |
| 6.2 | Rules Validation | Create vehicle with `capacityKg: -5` denied | PASS | HTTP 403 (1125ms) |
| 6.3 | Rules Validation | Create vehicle with `pricePerKm: 0` denied | PASS | HTTP 403 (475ms) |
| 6.4 | Owner Image CRUD | Create valid `vehicle_images/veh_qa_e2e_temp__0` | PASS | HTTP 200 (1236ms), `sizeBytes=134` |
| 6.5 | Rules Validation | Create image with `sizeBytes: 600000` denied | PASS | HTTP 403 (1047ms) |
| 6.6 | Telemetry CRUD | Create `location_pings/ping_qa_e2e_temp` (`BACKGROUND_15M`) | PASS | HTTP 200 (612ms) |
| 6.7 | Append-Only Rule | Update `location_pings/ping_qa_e2e_temp` denied | PASS | HTTP 403 (1021ms) |
| 6.8 | Cross-Role Read | Customer read `vehicles/veh_qa_e2e_temp` | PASS | HTTP 200 (559ms) |
| 6.9 | Cross-Role Read | Customer read `vehicle_images/veh_qa_e2e_temp__0` | PASS | HTTP 200 (1074ms) |
| 6.10 | Telemetry Privacy | Customer read `location_pings/ping_qa_e2e_temp` denied | PASS | HTTP 403 (511ms) |
| 6.11 | Role Immutability | Owner update `users/<ownerUid>` `role` to `ROLE_CUSTOMER` denied | PASS | HTTP 403 (1122ms) |
| 6.12 | Haversine Match | Mumbai `(19.076, 72.8777)` 5 km vs 15 km | PASS | `veh_seed_01` dist=`4.26km`; 5 km: 1 match, 15 km: 1 match |
| 6.13 | Haversine Match | Pune/Chakan `(18.7606, 73.8636)` open-route OFF vs ON | PASS | OFF=`none`, ON=`veh_seed_03` |
| 6.14 | Haversine Match | Mumbai -> Pune `(18.5204, 73.8567)` 10 km radius | PASS | Matched `[veh_seed_01]` |
| 7.1 | Hosting Check | `GET https://gaadichahiye-pushp.web.app` | PASS | HTTP 200 (507ms), `45256` bytes, contains `GaadiChahiye` and `id="apk-sha256"` |
| CLEANUP | Data Hygiene | Delete temporary QA records in `finally` | PASS | `location_pings/ping_qa_e2e_temp`: del=200; `vehicle_images/veh_qa_e2e_temp__0`: del=200 (404 verified); `vehicles/veh_qa_e2e_temp`: del=200 (404 verified) |

## Cleanup Verification

- Executed unconditionally inside `finally` using Owner credentials.
- Deleted `location_pings/ping_qa_e2e_temp`, `vehicle_images/veh_qa_e2e_temp__0`, and `vehicles/veh_qa_e2e_temp`.
- Defensive deletes confirmed no invalid-rule test docs (`veh_qa_e2e_bad_cap`, `veh_qa_e2e_bad_price`, `veh_qa_e2e_temp__bad`) were created.
- Live Firestore retains only the clean seed baseline (10 vehicles, 9 available, 10 active cities).

## Pending Sections (Follow-Up)

- APK download 302 redirect & SHA-256 checksum verification (`#apk-sha256` currently placeholder until release artifact is wired).
- Android emulator install, runtime logs, and visual QA screenshots in `docs/qa/screenshots/`.
