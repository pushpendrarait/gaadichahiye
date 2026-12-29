#!/usr/bin/env node
"use strict";

/**
 * Live Firebase Spark E2E & Security Rules verification for GaadiChahiye.
 * Runs directly against live Firebase Auth, Cloud Firestore REST, and Hosting (zero mocks).
 *
 * Usage:
 *   node tests/verify-firebase-e2e.cjs
 */

const PROJECT_ID = "gaadichahiye-pushp";
const API_KEY = "AIzaSyDPLnmVqdpwFgvXRfvv_mHf11eD_xCp_gs";
const HOSTING_URL = "https://gaadichahiye-pushp.web.app";

const OWNER_EMAIL = process.env.GC_OWNER_EMAIL || "9820011001@gaadichahiye.app";
const OWNER_PASSWORD = process.env.GC_OWNER_PASSWORD || "123456";
const CUSTOMER_EMAIL = process.env.GC_CUSTOMER_EMAIL || "9810099001@gaadichahiye.app";
const CUSTOMER_PASSWORD = process.env.GC_CUSTOMER_PASSWORD || "123456";

const FIRESTORE_BASE = `https://firestore.googleapis.com/v1/projects/${PROJECT_ID}/databases/(default)/documents`;
const IDENTITY_SIGN_IN = `https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=${API_KEY}`;
const TOKEN_REFRESH_URL = `https://securetoken.googleapis.com/v1/token?key=${API_KEY}`;

const TEMP_VEHICLE_ID = "veh_qa_e2e_temp";
const TEMP_BAD_CAP_ID = "veh_qa_e2e_bad_cap";
const TEMP_BAD_PRICE_ID = "veh_qa_e2e_bad_price";
const TEMP_IMAGE_ID = "veh_qa_e2e_temp__0";
const TEMP_BAD_IMAGE_ID = "veh_qa_e2e_temp__bad";
const TEMP_PING_ID = "ping_qa_e2e_temp";

// Minimal valid 1x1 white JPEG binary (base64).
const MINIMAL_JPEG_BASE64 =
  "/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAP//////////////////////////////////////////////////////////////////////////////////////wgALCAABAAEBAREA/8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQABPxA=";

function encodeFsValue(val) {
  if (val === null || val === undefined) return { nullValue: null };
  if (typeof val === "boolean") return { booleanValue: val };
  if (typeof val === "number") {
    return Number.isInteger(val) ? { integerValue: String(val) } : { doubleValue: val };
  }
  if (typeof val === "string") return { stringValue: val };
  if (Array.isArray(val)) return { arrayValue: { values: val.map(encodeFsValue) } };
  if (typeof val === "object") return { mapValue: { fields: encodeFsFields(val) } };
  return { stringValue: String(val) };
}

function encodeFsFields(obj) {
  const fields = {};
  for (const [k, v] of Object.entries(obj)) {
    if (v !== undefined) fields[k] = encodeFsValue(v);
  }
  return fields;
}

function decodeFsValue(val) {
  if (!val || typeof val !== "object") return undefined;
  if ("nullValue" in val) return null;
  if ("booleanValue" in val) return Boolean(val.booleanValue);
  if ("integerValue" in val) return Number(val.integerValue);
  if ("doubleValue" in val) return Number(val.doubleValue);
  if ("stringValue" in val) return String(val.stringValue);
  if ("arrayValue" in val) return (val.arrayValue?.values || []).map(decodeFsValue);
  if ("mapValue" in val) return decodeFsFields(val.mapValue?.fields || {});
  return undefined;
}

function decodeFsFields(fields) {
  const out = {};
  for (const [k, v] of Object.entries(fields || {})) {
    out[k] = decodeFsValue(v);
  }
  return out;
}

function haversineKm(lat1, lng1, lat2, lng2) {
  const R = 6371;
  const toRad = (deg) => (deg * Math.PI) / 180;
  const dLat = toRad(lat2 - lat1);
  const dLng = toRad(lng2 - lng1);
  const a =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLng / 2) ** 2;
  return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

function matchVehicles(vehicles, { from, fromRadiusKm, to = null, toRadiusKm = 10, includeOpenRoute = false }) {
  return vehicles.filter((v) => {
    if (from) {
      const dFrom = haversineKm(from.lat, from.lng, v.currentLat, v.currentLng);
      if (!Number.isFinite(dFrom) || dFrom > fromRadiusKm) return false;
    }
    if (to) {
      const dests = Array.isArray(v.desiredDestinations) ? v.desiredDestinations : [];
      if (dests.length === 0) {
        return Boolean(includeOpenRoute);
      }
      return dests.some((d) => {
        if (typeof d?.lat !== "number" || typeof d?.lng !== "number") return false;
        return haversineKm(to.lat, to.lng, d.lat, d.lng) <= toRadiusKm;
      });
    }
    return true;
  });
}

async function req(url, { method = "GET", headers = {}, body = undefined, redirect = "follow" } = {}) {
  const start = Date.now();
  const res = await fetch(url, { method, headers, body, redirect });
  const rttMs = Date.now() - start;
  const text = await res.text();
  let json = null;
  try {
    json = text ? JSON.parse(text) : {};
  } catch {
    json = null;
  }
  return { status: res.status, ok: res.ok, rttMs, headers: res.headers, text, json };
}

function authHeader(token) {
  return token ? { Authorization: `Bearer ${token}` } : {};
}

async function fsListAll(collection, token) {
  const docs = [];
  let pageToken = "";
  while (true) {
    const qs = new URLSearchParams({ pageSize: "300" });
    if (pageToken) qs.set("pageToken", pageToken);
    const r = await req(`${FIRESTORE_BASE}/${collection}?${qs.toString()}`, {
      headers: authHeader(token),
    });
    if (!r.ok) return { status: r.status, ok: false, docs: [], raw: r.json || r.text };
    for (const d of r.json?.documents || []) {
      const id = String(d.name || "").split("/").pop();
      docs.push({ id, ...decodeFsFields(d.fields || {}) });
    }
    if (!r.json?.nextPageToken) break;
    pageToken = r.json.nextPageToken;
  }
  return { status: 200, ok: true, docs };
}

const results = [];

function record(id, name, passed, detail) {
  results.push({ id, name, passed, detail });
  const icon = passed ? "PASS" : "FAIL";
  console.log(`[${icon}] ${id}: ${name} — ${detail}`);
}

async function runCheck(id, name, fn) {
  try {
    const detail = await fn();
    record(id, name, true, detail);
    return true;
  } catch (err) {
    record(id, name, false, err?.message || String(err));
    return false;
  }
}

function assert(cond, msg) {
  if (!cond) throw new Error(msg);
}

function buildTempVehiclePayload(ownerUid, overrides = {}) {
  const now = Date.now();
  return {
    vehicleId: TEMP_VEHICLE_ID,
    ownerUid,
    ownerName: "Rajesh Sharma",
    ownerPhone: "9820011001",
    title: "QA E2E Temp Truck",
    vehicleNumber: "MH-01-QA-9999",
    vehicleType: "MINI_TRUCK",
    bodyType: "OPEN",
    capacityKg: 1200,
    pricePerKm: 25,
    isAvailable: true,
    currentLat: 19.08,
    currentLng: 72.88,
    currentCity: "Mumbai",
    currentAddress: "Kurla QA Yard",
    locationSource: "MANUAL",
    locationUpdatedAtMs: now,
    desiredDestinations: [
      { label: "Pune, Maharashtra", city: "Pune", lat: 18.5204, lng: 73.8567 },
    ],
    photoIds: [TEMP_IMAGE_ID],
    coverImageId: TEMP_IMAGE_ID,
    notes: "Temporary record created by verify-firebase-e2e.cjs",
    createdAtMs: now,
    updatedAtMs: now,
    ...overrides,
  };
}

function buildTempImagePayload(ownerUid, overrides = {}) {
  const buf = Buffer.from(MINIMAL_JPEG_BASE64, "base64");
  return {
    imageId: TEMP_IMAGE_ID,
    vehicleId: TEMP_VEHICLE_ID,
    ownerUid,
    slot: 0,
    mimeType: "image/jpeg",
    sizeBytes: buf.length,
    imageBase64: MINIMAL_JPEG_BASE64,
    createdAtMs: Date.now(),
    ...overrides,
  };
}

function buildTempPingPayload(ownerUid, overrides = {}) {
  return {
    pingId: TEMP_PING_ID,
    vehicleId: TEMP_VEHICLE_ID,
    ownerUid,
    lat: 19.081,
    lng: 72.881,
    city: "Mumbai",
    address: "Kurla QA Yard",
    source: "BACKGROUND_15M",
    accuracyMeters: 12,
    createdAtMs: Date.now(),
    ...overrides,
  };
}

async function main() {
  const startedAt = new Date().toISOString();
  console.log(`GaadiChahiye Live Firebase E2E Verification (${PROJECT_ID})`);
  console.log(`Started: ${startedAt}\n`);

  let ownerToken = "";
  let ownerRefresh = "";
  let ownerUid = "";
  let customerToken = "";
  let customerUid = "";
  let createdArtifacts = [];

  try {
    // 1. Public system/status health check
    await runCheck("1.1", "Public GET system/status", async () => {
      const r = await req(`${FIRESTORE_BASE}/system/status`);
      assert(r.status === 200, `Expected HTTP 200, got ${r.status}`);
      const d = decodeFsFields(r.json?.fields || {});
      assert(d.status === "UP", `Expected status=="UP", got ${JSON.stringify(d.status)}`);
      assert(d.totalVehicles >= 10, `Expected totalVehicles>=10, got ${d.totalVehicles}`);
      assert(d.availableVehicles >= 9, `Expected availableVehicles>=9, got ${d.availableVehicles}`);
      assert(d.activeCities >= 10, `Expected activeCities>=10, got ${d.activeCities}`);
      return `HTTP 200 (${r.rttMs}ms), status=${d.status}, totalVehicles=${d.totalVehicles}, availableVehicles=${d.availableVehicles}, activeCities=${d.activeCities}`;
    });

    // 2. Unauthenticated access denied
    await runCheck("2.1", "Unauthenticated GET vehicles returns 403", async () => {
      const r = await req(`${FIRESTORE_BASE}/vehicles`);
      assert(r.status === 403, `Expected HTTP 403, got ${r.status}`);
      return `HTTP ${r.status} (${r.rttMs}ms)`;
    });

    await runCheck("2.2", "Unauthenticated GET users returns 403", async () => {
      const r = await req(`${FIRESTORE_BASE}/users`);
      assert(r.status === 403, `Expected HTTP 403, got ${r.status}`);
      return `HTTP ${r.status} (${r.rttMs}ms)`;
    });

    // 3. Auth sign-in via Identity Toolkit REST
    await runCheck("3.1", "Owner Demo signInWithPassword", async () => {
      const r = await req(IDENTITY_SIGN_IN, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email: OWNER_EMAIL, password: OWNER_PASSWORD, returnSecureToken: true }),
      });
      assert(r.status === 200, `Expected HTTP 200, got ${r.status}: ${r.text}`);
      assert(r.json?.idToken && r.json?.refreshToken && r.json?.localId, "Missing idToken/refreshToken/localId");
      ownerToken = r.json.idToken;
      ownerRefresh = r.json.refreshToken;
      ownerUid = r.json.localId;
      return `HTTP 200 (${r.rttMs}ms), uid=${ownerUid}, expiresIn=${r.json.expiresIn}s`;
    });

    await runCheck("3.2", "Customer Demo signInWithPassword", async () => {
      const r = await req(IDENTITY_SIGN_IN, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email: CUSTOMER_EMAIL, password: CUSTOMER_PASSWORD, returnSecureToken: true }),
      });
      assert(r.status === 200, `Expected HTTP 200, got ${r.status}: ${r.text}`);
      assert(r.json?.idToken && r.json?.refreshToken && r.json?.localId, "Missing idToken/refreshToken/localId");
      customerToken = r.json.idToken;
      customerUid = r.json.localId;
      return `HTTP 200 (${r.rttMs}ms), uid=${customerUid}, expiresIn=${r.json.expiresIn}s`;
    });

    // 4. Token refresh via securetoken.googleapis.com
    await runCheck("4.1", "Owner refresh token returns fresh id_token", async () => {
      assert(ownerRefresh, "Skipped: owner sign-in failed");
      const form = new URLSearchParams({ grant_type: "refresh_token", refresh_token: ownerRefresh });
      const r = await req(TOKEN_REFRESH_URL, {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: form.toString(),
      });
      assert(r.status === 200, `Expected HTTP 200, got ${r.status}: ${r.text}`);
      assert(r.json?.id_token && typeof r.json.id_token === "string", "Missing id_token");
      assert(r.json.user_id === ownerUid, `Expected user_id=${ownerUid}, got ${r.json.user_id}`);
      ownerToken = r.json.id_token;
      return `HTTP 200 (${r.rttMs}ms), user_id=${r.json.user_id}, expires_in=${r.json.expires_in}s`;
    });

    // 5. Customer RBAC checks
    let liveVehicles = [];
    await runCheck("5.1", "Customer CAN list vehicles (>= 10 docs)", async () => {
      assert(customerToken, "Skipped: customer sign-in failed");
      const res = await fsListAll("vehicles", customerToken);
      assert(res.status === 200, `Expected HTTP 200, got ${res.status}`);
      assert(res.docs.length >= 10, `Expected >=10 vehicles, got ${res.docs.length}`);
      liveVehicles = res.docs;
      return `HTTP 200, count=${res.docs.length}`;
    });

    await runCheck("5.2", "Customer CAN read own profile users/<customerUid>", async () => {
      assert(customerToken && customerUid, "Skipped: customer sign-in failed");
      const r = await req(`${FIRESTORE_BASE}/users/${customerUid}`, { headers: authHeader(customerToken) });
      assert(r.status === 200, `Expected HTTP 200, got ${r.status}`);
      const d = decodeFsFields(r.json?.fields || {});
      assert(d.role === "ROLE_CUSTOMER", `Expected ROLE_CUSTOMER, got ${d.role}`);
      return `HTTP 200 (${r.rttMs}ms), role=${d.role}`;
    });

    await runCheck("5.3", "Customer CANNOT read owner profile users/<ownerUid>", async () => {
      assert(customerToken && ownerUid, "Skipped: missing auth");
      const r = await req(`${FIRESTORE_BASE}/users/${ownerUid}`, { headers: authHeader(customerToken) });
      assert(r.status === 403, `Expected HTTP 403, got ${r.status}`);
      return `HTTP ${r.status} (${r.rttMs}ms)`;
    });

    await runCheck("5.4", "Customer CANNOT create vehicle (isOwnerRole enforced)", async () => {
      assert(customerToken && customerUid, "Skipped: missing auth");
      const payload = buildTempVehiclePayload(customerUid, {
        vehicleId: "veh_qa_e2e_cust_attempt",
        ownerPhone: "9810099001",
      });
      const r = await req(`${FIRESTORE_BASE}/vehicles?documentId=veh_qa_e2e_cust_attempt`, {
        method: "POST",
        headers: { ...authHeader(customerToken), "Content-Type": "application/json" },
        body: JSON.stringify({ fields: encodeFsFields(payload) }),
      });
      assert(r.status === 403, `Expected HTTP 403, got ${r.status}: ${r.text}`);
      return `HTTP ${r.status} (${r.rttMs}ms)`;
    });

    await runCheck("5.5", "Customer CANNOT update owner's vehicle (veh_seed_01)", async () => {
      assert(customerToken, "Skipped: missing auth");
      const r = await req(
        `${FIRESTORE_BASE}/vehicles/veh_seed_01?updateMask.fieldPaths=notes`,
        {
          method: "PATCH",
          headers: { ...authHeader(customerToken), "Content-Type": "application/json" },
          body: JSON.stringify({ fields: encodeFsFields({ notes: "unauthorized tamper test" }) }),
        }
      );
      assert(r.status === 403, `Expected HTTP 403, got ${r.status}: ${r.text}`);
      return `HTTP ${r.status} (${r.rttMs}ms)`;
    });

    await runCheck("5.6", "Customer CANNOT delete owner's vehicle (veh_seed_01)", async () => {
      assert(customerToken, "Skipped: missing auth");
      const r = await req(`${FIRESTORE_BASE}/vehicles/veh_seed_01`, {
        method: "DELETE",
        headers: authHeader(customerToken),
      });
      assert(r.status === 403, `Expected HTTP 403, got ${r.status}: ${r.text}`);
      return `HTTP ${r.status} (${r.rttMs}ms)`;
    });

    // 6. Owner CRUD lifecycle & security rule invariants
    await runCheck("6.1", "Owner CREATE valid vehicle (veh_qa_e2e_temp)", async () => {
      assert(ownerToken && ownerUid, "Skipped: missing owner auth");
      const payload = buildTempVehiclePayload(ownerUid);
      const r = await req(`${FIRESTORE_BASE}/vehicles?documentId=${TEMP_VEHICLE_ID}`, {
        method: "POST",
        headers: { ...authHeader(ownerToken), "Content-Type": "application/json" },
        body: JSON.stringify({ fields: encodeFsFields(payload) }),
      });
      assert(r.status === 200, `Expected HTTP 200, got ${r.status}: ${r.text}`);
      createdArtifacts.push({ col: "vehicles", id: TEMP_VEHICLE_ID });
      return `HTTP 200 (${r.rttMs}ms), doc=vehicles/${TEMP_VEHICLE_ID}`;
    });

    await runCheck("6.2", "Owner CREATE invalid vehicle (capacityKg: -5) denied", async () => {
      assert(ownerToken && ownerUid, "Skipped: missing owner auth");
      const payload = buildTempVehiclePayload(ownerUid, { vehicleId: TEMP_BAD_CAP_ID, capacityKg: -5 });
      const r = await req(`${FIRESTORE_BASE}/vehicles?documentId=${TEMP_BAD_CAP_ID}`, {
        method: "POST",
        headers: { ...authHeader(ownerToken), "Content-Type": "application/json" },
        body: JSON.stringify({ fields: encodeFsFields(payload) }),
      });
      assert(r.status === 403, `Expected HTTP 403, got ${r.status}: ${r.text}`);
      return `HTTP ${r.status} (${r.rttMs}ms)`;
    });

    await runCheck("6.3", "Owner CREATE invalid vehicle (pricePerKm: 0) denied", async () => {
      assert(ownerToken && ownerUid, "Skipped: missing owner auth");
      const payload = buildTempVehiclePayload(ownerUid, { vehicleId: TEMP_BAD_PRICE_ID, pricePerKm: 0 });
      const r = await req(`${FIRESTORE_BASE}/vehicles?documentId=${TEMP_BAD_PRICE_ID}`, {
        method: "POST",
        headers: { ...authHeader(ownerToken), "Content-Type": "application/json" },
        body: JSON.stringify({ fields: encodeFsFields(payload) }),
      });
      assert(r.status === 403, `Expected HTTP 403, got ${r.status}: ${r.text}`);
      return `HTTP ${r.status} (${r.rttMs}ms)`;
    });

    await runCheck("6.4", "Owner CREATE valid vehicle_image (veh_qa_e2e_temp__0)", async () => {
      assert(ownerToken && ownerUid, "Skipped: missing owner auth");
      const payload = buildTempImagePayload(ownerUid);
      const r = await req(`${FIRESTORE_BASE}/vehicle_images?documentId=${TEMP_IMAGE_ID}`, {
        method: "POST",
        headers: { ...authHeader(ownerToken), "Content-Type": "application/json" },
        body: JSON.stringify({ fields: encodeFsFields(payload) }),
      });
      assert(r.status === 200, `Expected HTTP 200, got ${r.status}: ${r.text}`);
      createdArtifacts.push({ col: "vehicle_images", id: TEMP_IMAGE_ID });
      return `HTTP 200 (${r.rttMs}ms), sizeBytes=${payload.sizeBytes}`;
    });

    await runCheck("6.5", "Owner CREATE invalid vehicle_image (sizeBytes: 600000) denied", async () => {
      assert(ownerToken && ownerUid, "Skipped: missing owner auth");
      const payload = buildTempImagePayload(ownerUid, { imageId: TEMP_BAD_IMAGE_ID, sizeBytes: 600000 });
      const r = await req(`${FIRESTORE_BASE}/vehicle_images?documentId=${TEMP_BAD_IMAGE_ID}`, {
        method: "POST",
        headers: { ...authHeader(ownerToken), "Content-Type": "application/json" },
        body: JSON.stringify({ fields: encodeFsFields(payload) }),
      });
      assert(r.status === 403, `Expected HTTP 403, got ${r.status}: ${r.text}`);
      return `HTTP ${r.status} (${r.rttMs}ms)`;
    });

    await runCheck("6.6", "Owner CREATE location_ping (ping_qa_e2e_temp, BACKGROUND_15M)", async () => {
      assert(ownerToken && ownerUid, "Skipped: missing owner auth");
      const payload = buildTempPingPayload(ownerUid);
      const r = await req(`${FIRESTORE_BASE}/location_pings?documentId=${TEMP_PING_ID}`, {
        method: "POST",
        headers: { ...authHeader(ownerToken), "Content-Type": "application/json" },
        body: JSON.stringify({ fields: encodeFsFields(payload) }),
      });
      assert(r.status === 200, `Expected HTTP 200, got ${r.status}: ${r.text}`);
      createdArtifacts.push({ col: "location_pings", id: TEMP_PING_ID });
      return `HTTP 200 (${r.rttMs}ms), source=${payload.source}`;
    });

    await runCheck("6.7", "Owner UPDATE location_ping denied (append-only invariant)", async () => {
      assert(ownerToken, "Skipped: missing owner auth");
      const r = await req(
        `${FIRESTORE_BASE}/location_pings/${TEMP_PING_ID}?updateMask.fieldPaths=lat`,
        {
          method: "PATCH",
          headers: { ...authHeader(ownerToken), "Content-Type": "application/json" },
          body: JSON.stringify({ fields: encodeFsFields({ lat: 19.09 }) }),
        }
      );
      assert(r.status === 403, `Expected HTTP 403, got ${r.status}: ${r.text}`);
      return `HTTP ${r.status} (${r.rttMs}ms)`;
    });

    await runCheck("6.8", "Customer CAN read veh_qa_e2e_temp", async () => {
      assert(customerToken, "Skipped: missing customer auth");
      const r = await req(`${FIRESTORE_BASE}/vehicles/${TEMP_VEHICLE_ID}`, { headers: authHeader(customerToken) });
      assert(r.status === 200, `Expected HTTP 200, got ${r.status}`);
      return `HTTP 200 (${r.rttMs}ms)`;
    });

    await runCheck("6.9", "Customer CAN read veh_qa_e2e_temp__0", async () => {
      assert(customerToken, "Skipped: missing customer auth");
      const r = await req(`${FIRESTORE_BASE}/vehicle_images/${TEMP_IMAGE_ID}`, { headers: authHeader(customerToken) });
      assert(r.status === 200, `Expected HTTP 200, got ${r.status}`);
      return `HTTP 200 (${r.rttMs}ms)`;
    });

    await runCheck("6.10", "Customer CANNOT read owner location_ping (ping_qa_e2e_temp)", async () => {
      assert(customerToken, "Skipped: missing customer auth");
      const r = await req(`${FIRESTORE_BASE}/location_pings/${TEMP_PING_ID}`, { headers: authHeader(customerToken) });
      assert(r.status === 403, `Expected HTTP 403, got ${r.status}`);
      return `HTTP ${r.status} (${r.rttMs}ms)`;
    });

    await runCheck("6.11", "Owner UPDATE users/<ownerUid> role change denied (role immutable)", async () => {
      assert(ownerToken && ownerUid, "Skipped: missing owner auth");
      const r = await req(
        `${FIRESTORE_BASE}/users/${ownerUid}?updateMask.fieldPaths=role`,
        {
          method: "PATCH",
          headers: { ...authHeader(ownerToken), "Content-Type": "application/json" },
          body: JSON.stringify({ fields: encodeFsFields({ role: "ROLE_CUSTOMER" }) }),
        }
      );
      assert(r.status === 403, `Expected HTTP 403, got ${r.status}: ${r.text}`);
      return `HTTP ${r.status} (${r.rttMs}ms)`;
    });

    // 6.12 - 6.14 Haversine matching verification on live fetched vehicles
    await runCheck("6.12", "Haversine Mumbai (5 km vs 15 km) matches veh_seed_01", async () => {
      assert(liveVehicles.length > 0, "No live vehicles fetched");
      const mumbai = { lat: 19.076, lng: 72.8777 };
      const v1 = liveVehicles.find((v) => v.id === "veh_seed_01");
      assert(v1, "veh_seed_01 not found in live vehicles");
      const dist = haversineKm(mumbai.lat, mumbai.lng, v1.currentLat, v1.currentLng);
      const m5 = matchVehicles(liveVehicles, { from: mumbai, fromRadiusKm: 5 });
      const m15 = matchVehicles(liveVehicles, { from: mumbai, fromRadiusKm: 15 });
      assert(m5.some((v) => v.id === "veh_seed_01"), `veh_seed_01 (${dist.toFixed(2)} km) missing from 5 km match`);
      assert(m15.some((v) => v.id === "veh_seed_01"), `veh_seed_01 (${dist.toFixed(2)} km) missing from 15 km match`);
      return `veh_seed_01 dist=${dist.toFixed(2)}km; 5km=${m5.length} match(es), 15km=${m15.length} match(es)`;
    });

    await runCheck("6.13", "Haversine Pune/Chakan open-route toggle OFF vs ON (veh_seed_03)", async () => {
      assert(liveVehicles.length > 0, "No live vehicles fetched");
      const chakan = { lat: 18.7606, lng: 73.8636 };
      const destDelhi = { lat: 28.6139, lng: 77.209 };
      const off = matchVehicles(liveVehicles, {
        from: chakan,
        fromRadiusKm: 5,
        to: destDelhi,
        toRadiusKm: 10,
        includeOpenRoute: false,
      });
      const on = matchVehicles(liveVehicles, {
        from: chakan,
        fromRadiusKm: 5,
        to: destDelhi,
        toRadiusKm: 10,
        includeOpenRoute: true,
      });
      assert(!off.some((v) => v.id === "veh_seed_03"), "veh_seed_03 should NOT match when open-route is OFF");
      assert(on.some((v) => v.id === "veh_seed_03"), "veh_seed_03 SHOULD match when open-route is ON");
      return `openRoute OFF=${off.map((v) => v.id).join(",") || "none"}, ON=${on.map((v) => v.id).join(",")}`;
    });

    await runCheck("6.14", "Haversine Mumbai -> Pune (10 km radius) matches veh_seed_01", async () => {
      assert(liveVehicles.length > 0, "No live vehicles fetched");
      const mumbai = { lat: 19.076, lng: 72.8777 };
      const pune = { lat: 18.5204, lng: 73.8567 };
      const matches = matchVehicles(liveVehicles, {
        from: mumbai,
        fromRadiusKm: 10,
        to: pune,
        toRadiusKm: 10,
        includeOpenRoute: false,
      });
      assert(matches.some((v) => v.id === "veh_seed_01"), "veh_seed_01 did not match Mumbai -> Pune (10 km)");
      return `matched=[${matches.map((v) => v.id).join(", ")}]`;
    });

    // 7. Hosting verification
    await runCheck("7.1", "Hosting URL HTTP 200 & contains GaadiChahiye + #apk-sha256", async () => {
      const r = await req(HOSTING_URL);
      assert(r.status === 200, `Expected HTTP 200, got ${r.status}`);
      assert(r.text.includes("GaadiChahiye"), "Response missing 'GaadiChahiye'");
      assert(r.text.includes('id="apk-sha256"'), "Response missing element id=\"apk-sha256\"");
      return `HTTP 200 (${r.rttMs}ms), bytes=${Buffer.byteLength(r.text, "utf8")}, found GaadiChahiye & id="apk-sha256"`;
    });
  } finally {
    // Cleanup temporary QA records (ping -> image -> vehicle order) plus defensive invalid-doc cleanup
    await runCheck("CLEANUP", "Delete temporary QA records from live Firestore", async () => {
      if (!ownerToken) return "No ownerToken acquired; nothing to clean up";
      const targets = [
        { col: "location_pings", id: TEMP_PING_ID, verifyGone: false },
        { col: "vehicle_images", id: TEMP_IMAGE_ID, verifyGone: true },
        { col: "vehicles", id: TEMP_VEHICLE_ID, verifyGone: true },
        // Defensive cleanup in case an invalid-rule write ever leaked
        { col: "vehicles", id: TEMP_BAD_CAP_ID, verifyGone: false, optional: true },
        { col: "vehicles", id: TEMP_BAD_PRICE_ID, verifyGone: false, optional: true },
        { col: "vehicle_images", id: TEMP_BAD_IMAGE_ID, verifyGone: false, optional: true },
      ];
      const summary = [];
      for (const t of targets) {
        const del = await req(`${FIRESTORE_BASE}/${t.col}/${t.id}`, {
          method: "DELETE",
          headers: authHeader(ownerToken),
        });
        if (t.optional) {
          if (del.status === 200) summary.push(`${t.col}/${t.id}:deleted(unexpected)`);
          continue;
        }
        assert(del.status === 200 || del.status === 404, `Failed deleting ${t.col}/${t.id}: HTTP ${del.status} ${del.text}`);
        summary.push(`${t.col}/${t.id}:del=${del.status}`);
        if (t.verifyGone) {
          const chk = await req(`${FIRESTORE_BASE}/${t.col}/${t.id}`, { headers: authHeader(ownerToken) });
          assert(chk.status === 404, `Expected ${t.col}/${t.id} to be 404 after delete, got ${chk.status}`);
          summary[summary.length - 1] += `(verified 404)`;
        }
      }
      return summary.join("; ");
    });
  }

  const passedCount = results.filter((r) => r.passed).length;
  const failedCount = results.length - passedCount;
  console.log("\n=== SUMMARY ===");
  console.log(`Total checks: ${results.length} | Passed: ${passedCount} | Failed: ${failedCount}`);
  if (failedCount > 0) {
    process.exitCode = 1;
  }
}

main().catch((err) => {
  console.error("FATAL:", err);
  process.exit(1);
});
