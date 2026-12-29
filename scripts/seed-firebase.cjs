#!/usr/bin/env node
"use strict";

/**
 * Idempotent seed script for GaadiChahiye (Firebase Spark: Auth + Cloud Firestore).
 * Uses local firebase-tools OAuth credentials (no serviceAccountKey.json required).
 *
 * Usage:
 *   node scripts/seed-firebase.cjs                     # Safe upsert (preserves non-seed docs & users)
 *   node scripts/seed-firebase.cjs --preserve-non-seed # Explicit safe upsert (same as default)
 *   node scripts/seed-firebase.cjs --reset             # Wipe collections & non-seed Auth users first
 */

const fs = require("fs");
const os = require("os");
const path = require("path");

const PROJECT_ID = "gaadichahiye-pushp";
const FB_TOOLS_CONFIG = path.join(os.homedir(), ".config", "configstore", "firebase-tools.json");
const FB_TOOLS_AUTH = path.join(
  process.env.APPDATA || path.join(os.homedir(), "AppData", "Roaming"),
  "npm",
  "node_modules",
  "firebase-tools",
  "lib",
  "auth"
);

const IDENTITY_BASE = `https://identitytoolkit.googleapis.com/v1/projects/${PROJECT_ID}`;
const FIRESTORE_DOC_ROOT = `projects/${PROJECT_ID}/databases/(default)/documents`;
const FIRESTORE_URL = `https://firestore.googleapis.com/v1/${FIRESTORE_DOC_ROOT}`;

const DEFAULT_SEED_PASSWORD = process.env.GAADICHAHIYE_SEED_PASSWORD || "123456";

const CITY_COORDS = {
  Mumbai: { label: "Mumbai, Maharashtra", city: "Mumbai", lat: 19.076, lng: 72.8777 },
  Thane: { label: "Thane, Maharashtra", city: "Thane", lat: 19.2183, lng: 72.9781 },
  Pune: { label: "Pune, Maharashtra", city: "Pune", lat: 18.5204, lng: 73.8567 },
  Nashik: { label: "Nashik, Maharashtra", city: "Nashik", lat: 19.9975, lng: 73.7898 },
  Surat: { label: "Surat, Gujarat", city: "Surat", lat: 21.1702, lng: 72.8311 },
  Ahmedabad: { label: "Ahmedabad, Gujarat", city: "Ahmedabad", lat: 23.0225, lng: 72.5714 },
  Delhi: { label: "Delhi NCR", city: "Delhi", lat: 28.6139, lng: 77.209 },
  Noida: { label: "Noida, Uttar Pradesh", city: "Noida", lat: 28.5355, lng: 77.391 },
  Gurugram: { label: "Gurugram, Haryana", city: "Gurugram", lat: 28.4595, lng: 77.0266 },
  Jaipur: { label: "Jaipur, Rajasthan", city: "Jaipur", lat: 26.9124, lng: 75.7873 },
  Chandigarh: { label: "Chandigarh", city: "Chandigarh", lat: 30.7333, lng: 76.7794 },
  Agra: { label: "Agra, Uttar Pradesh", city: "Agra", lat: 27.1767, lng: 78.0081 },
  Lucknow: { label: "Lucknow, Uttar Pradesh", city: "Lucknow", lat: 26.8467, lng: 80.9462 },
  Bengaluru: { label: "Bengaluru, Karnataka", city: "Bengaluru", lat: 12.9716, lng: 77.5946 },
  Hyderabad: { label: "Hyderabad, Telangana", city: "Hyderabad", lat: 17.385, lng: 78.4867 },
  Chennai: { label: "Chennai, Tamil Nadu", city: "Chennai", lat: 13.0827, lng: 80.2707 },
  Hosur: { label: "Hosur, Tamil Nadu", city: "Hosur", lat: 12.7409, lng: 77.8253 },
  Vijayawada: { label: "Vijayawada, Andhra Pradesh", city: "Vijayawada", lat: 16.5062, lng: 80.648 },
};

function expandDestinations(cityNames) {
  return (cityNames || []).map((name) => {
    const entry = CITY_COORDS[name];
    if (!entry) {
      throw new Error(`Missing coordinates for destination city '${name}' in CITY_COORDS.`);
    }
    return {
      label: entry.label,
      city: entry.city,
      lat: entry.lat,
      lng: entry.lng,
    };
  });
}

const SEED_USERS = [
  {
    key: "rajesh",
    phone: "9820011001",
    email: "9820011001@gaadichahiye.app",
    password: DEFAULT_SEED_PASSWORD,
    fullName: "Rajesh Sharma",
    role: "ROLE_OWNER",
    city: "Mumbai",
    companyName: "Sharma Freight Lines",
  },
  {
    key: "vikram",
    phone: "9820011002",
    email: "9820011002@gaadichahiye.app",
    password: DEFAULT_SEED_PASSWORD,
    fullName: "Vikram Patil",
    role: "ROLE_OWNER",
    city: "Delhi",
    companyName: "Patil NCR Logistics",
  },
  {
    key: "suresh",
    phone: "9820011003",
    email: "9820011003@gaadichahiye.app",
    password: DEFAULT_SEED_PASSWORD,
    fullName: "Suresh Reddy",
    role: "ROLE_OWNER",
    city: "Bengaluru",
    companyName: "Deccan Cargo Movers",
  },
  {
    key: "priya",
    phone: "9810099001",
    email: "9810099001@gaadichahiye.app",
    password: DEFAULT_SEED_PASSWORD,
    fullName: "Priya Nair",
    role: "ROLE_CUSTOMER",
    city: "Mumbai",
    companyName: "",
  },
];

const SEED_VEHICLES = [
  {
    vehicleId: "veh_seed_01",
    ownerKey: "rajesh",
    title: "Tata Ace Gold Diesel",
    vehicleNumber: "MH-01-CV-4410",
    vehicleType: "MINI_TRUCK",
    bodyType: "OPEN",
    capacityKg: 750,
    pricePerKm: 18,
    isAvailable: true,
    currentCity: "Mumbai",
    currentArea: "Andheri East MIDC",
    currentLat: 19.1136,
    currentLng: 72.8697,
    desiredDestinations: ["Pune", "Nashik", "Surat"],
    notes: "Ideal for intra-city & expressway FMCG dispatch.",
  },
  {
    vehicleId: "veh_seed_02",
    ownerKey: "rajesh",
    title: "Ashok Leyland Dost+ LS",
    vehicleNumber: "MH-04-DK-8821",
    vehicleType: "PICKUP",
    bodyType: "CLOSED",
    capacityKg: 1500,
    pricePerKm: 22,
    isAvailable: true,
    currentCity: "Thane",
    currentArea: "Bhiwandi Logistics Hub",
    currentLat: 19.2968,
    currentLng: 73.0631,
    desiredDestinations: ["Mumbai", "Pune", "Ahmedabad"],
    notes: "Weatherproof closed body ready near Bhiwandi warehouses.",
  },
  {
    vehicleId: "veh_seed_03",
    ownerKey: "rajesh",
    title: "Eicher Pro 2049 14ft",
    vehicleNumber: "MH-12-PQ-3109",
    vehicleType: "LCV_14FT",
    bodyType: "CONTAINER",
    capacityKg: 4500,
    pricePerKm: 34,
    isAvailable: true,
    currentCity: "Pune",
    currentArea: "Chakan Industrial Phase II",
    currentLat: 18.7606,
    currentLng: 73.8636,
    desiredDestinations: [],
    notes: "Open route — available for return or long-haul loads anywhere.",
  },
  {
    vehicleId: "veh_seed_04",
    ownerKey: "rajesh",
    title: "BharatBenz 1923C 20ft Container",
    vehicleNumber: "GJ-01-HT-7204",
    vehicleType: "CONTAINER_20FT",
    bodyType: "CONTAINER",
    capacityKg: 15000,
    pricePerKm: 75,
    isAvailable: true,
    currentCity: "Ahmedabad",
    currentArea: "Sanand Auto Hub",
    currentLat: 22.9901,
    currentLng: 72.3818,
    desiredDestinations: ["Mumbai", "Pune", "Surat"],
    notes: "Heavy-duty locked container with GPS tracking.",
  },
  {
    vehicleId: "veh_seed_05",
    ownerKey: "vikram",
    title: "Mahindra Treo Zor Cargo",
    vehicleNumber: "DL-1L-AA-5912",
    vehicleType: "THREE_WHEELER",
    bodyType: "CLOSED",
    capacityKg: 500,
    pricePerKm: 14,
    isAvailable: true,
    currentCity: "Delhi",
    currentArea: "Okhla Industrial Estate Ph-3",
    currentLat: 28.5355,
    currentLng: 77.271,
    desiredDestinations: ["Noida", "Gurugram"],
    notes: "EV last-mile cargo van suited for Delhi NCR narrow lanes.",
  },
  {
    vehicleId: "veh_seed_06",
    ownerKey: "vikram",
    title: "Tata Intra V30 Pickup",
    vehicleNumber: "HR-26-ET-6634",
    vehicleType: "PICKUP",
    bodyType: "REFRIGERATED",
    capacityKg: 1300,
    pricePerKm: 28,
    isAvailable: true,
    currentCity: "Gurugram",
    currentArea: "Udyog Vihar Phase IV",
    currentLat: 28.5015,
    currentLng: 77.0818,
    desiredDestinations: ["Delhi", "Jaipur", "Chandigarh"],
    notes: "Insulated cold-chain pickup for dairy, pharma & perishables.",
  },
  {
    vehicleId: "veh_seed_07",
    ownerKey: "vikram",
    title: "Force Traveller Tempo 4020",
    vehicleNumber: "UP-16-CT-9045",
    vehicleType: "TEMPO",
    bodyType: "CLOSED",
    capacityKg: 2500,
    pricePerKm: 26,
    isAvailable: false,
    currentCity: "Noida",
    currentArea: "Sector 63 Freight Park",
    currentLat: 28.6279,
    currentLng: 77.3812,
    desiredDestinations: ["Delhi", "Agra", "Lucknow"],
    notes: "Currently unloading — toggle test vehicle for unavailable state.",
  },
  {
    vehicleId: "veh_seed_08",
    ownerKey: "vikram",
    title: "Tata 1512 LPT 19ft Truck",
    vehicleNumber: "RJ-14-GL-2278",
    vehicleType: "TRUCK_19FT",
    bodyType: "OPEN",
    capacityKg: 9500,
    pricePerKm: 52,
    isAvailable: true,
    currentCity: "Jaipur",
    currentArea: "Vishwakarma Industrial Area",
    currentLat: 26.9855,
    currentLng: 75.7764,
    desiredDestinations: ["Delhi", "Gurugram", "Ahmedabad"],
    notes: "Tarpaulin-equipped open truck for industrial & textile cargo.",
  },
  {
    vehicleId: "veh_seed_09",
    ownerKey: "suresh",
    title: "Eicher Pro 2095XP Flatbed",
    vehicleNumber: "KA-01-AJ-5580",
    vehicleType: "FLATBED",
    bodyType: "FLATBED",
    capacityKg: 7200,
    pricePerKm: 46,
    isAvailable: true,
    currentCity: "Bengaluru",
    currentArea: "Peenya Industrial Area",
    currentLat: 13.0285,
    currentLng: 77.5197,
    desiredDestinations: ["Hyderabad", "Chennai", "Hosur"],
    notes: "Steel flatbed with tie-down hooks for machinery & pallets.",
  },
  {
    vehicleId: "veh_seed_10",
    ownerKey: "suresh",
    title: "Ashok Leyland Partner 14ft",
    vehicleNumber: "TS-07-UB-1142",
    vehicleType: "LCV_14FT",
    bodyType: "OPEN",
    capacityKg: 3500,
    pricePerKm: 31,
    isAvailable: true,
    currentCity: "Hyderabad",
    currentArea: "LB Nagar Transport Yard",
    currentLat: 17.3457,
    currentLng: 78.5522,
    desiredDestinations: ["Bengaluru", "Vijayawada", "Pune"],
    notes: "Ready for inter-state dispatch with experienced driver.",
  },
];

function parseArgs(argv) {
  const flags = new Set(argv.slice(2));
  const reset = flags.has("--reset");
  const preserveNonSeed = flags.has("--preserve-non-seed");
  if (reset && preserveNonSeed) {
    throw new Error("Cannot combine --reset and --preserve-non-seed flags.");
  }
  return { reset };
}

function randomFreshOffsetMs() {
  // 2 to 12 minutes ago so clients show live green freshness badges.
  const minMs = 2 * 60 * 1000;
  const maxMs = 12 * 60 * 1000;
  return minMs + Math.floor(Math.random() * (maxMs - minMs + 1));
}

function encodeFsValue(val) {
  if (val === null || val === undefined) {
    return { nullValue: null };
  }
  if (typeof val === "boolean") {
    return { booleanValue: val };
  }
  if (typeof val === "number") {
    if (Number.isInteger(val)) {
      return { integerValue: String(val) };
    }
    return { doubleValue: val };
  }
  if (typeof val === "string") {
    return { stringValue: val };
  }
  if (Array.isArray(val)) {
    return { arrayValue: { values: val.map((item) => encodeFsValue(item)) } };
  }
  if (typeof val === "object") {
    return { mapValue: { fields: encodeFsFields(val) } };
  }
  return { stringValue: String(val) };
}

function encodeFsFields(obj) {
  const fields = {};
  for (const [k, v] of Object.entries(obj)) {
    if (v !== undefined) {
      fields[k] = encodeFsValue(v);
    }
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
  if ("arrayValue" in val) {
    return (val.arrayValue?.values || []).map((item) => decodeFsValue(item));
  }
  if ("mapValue" in val) {
    return decodeFsFields(val.mapValue?.fields || {});
  }
  return undefined;
}

function decodeFsFields(fields) {
  const out = {};
  for (const [k, v] of Object.entries(fields || {})) {
    out[k] = decodeFsValue(v);
  }
  return out;
}

function buildUpdateWrite(relativePath, dataObj) {
  return {
    update: {
      name: `${FIRESTORE_DOC_ROOT}/${relativePath}`,
      fields: encodeFsFields(dataObj),
    },
  };
}

async function httpJson(url, options = {}) {
  const res = await fetch(url, options);
  const text = await res.text();
  let json = null;
  try {
    json = text ? JSON.parse(text) : {};
  } catch {
    json = { raw: text };
  }
  if (!res.ok) {
    const err = new Error(
      `HTTP ${res.status} on ${options.method || "GET"} ${url}: ${JSON.stringify(json)}`
    );
    err.status = res.status;
    throw err;
  }
  return json;
}

async function getOAuthToken() {
  if (!fs.existsSync(FB_TOOLS_CONFIG)) {
    throw new Error(`Missing Firebase CLI config at ${FB_TOOLS_CONFIG}. Run 'firebase login' first.`);
  }
  const cfg = JSON.parse(fs.readFileSync(FB_TOOLS_CONFIG, "utf8"));
  const refreshToken = cfg?.tokens?.refresh_token;
  const scopes = cfg?.tokens?.scopes || [];
  if (!refreshToken) {
    throw new Error("Missing Firebase CLI refresh_token. Run 'firebase login'.");
  }
  // eslint-disable-next-line global-require, import/no-dynamic-require
  const auth = require(FB_TOOLS_AUTH);
  const tok = await auth.getAccessToken(refreshToken, scopes);
  if (!tok?.access_token) {
    throw new Error("Failed to acquire Google OAuth access_token from firebase-tools.");
  }
  return tok.access_token;
}

async function listAllAuthUsers(token) {
  const users = [];
  let nextPageToken = null;
  while (true) {
    const qs = nextPageToken
      ? `?maxResults=500&nextPageToken=${encodeURIComponent(nextPageToken)}`
      : "?maxResults=500";
    const resp = await httpJson(`${IDENTITY_BASE}/accounts:batchGet${qs}`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    if (Array.isArray(resp.users)) {
      users.push(...resp.users);
    }
    if (!resp.nextPageToken) break;
    nextPageToken = resp.nextPageToken;
  }
  return users;
}

async function syncAuthUsers(token, reset) {
  const existing = await listAllAuthUsers(token);
  const keepEmails = new Set(SEED_USERS.map((u) => u.email.toLowerCase()));
  const byEmail = new Map();

  for (const u of existing) {
    const email = String(u.email || "").toLowerCase();
    if (keepEmails.has(email)) {
      byEmail.set(email, u);
    } else if (reset) {
      console.log(`Deleting non-seed Firebase Auth user: ${u.email} (${u.localId})`);
      await httpJson(`${IDENTITY_BASE}/accounts:delete`, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${token}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ localId: u.localId }),
      });
    } else {
      console.log(`Preserving non-seed Firebase Auth user: ${u.email} (${u.localId})`);
    }
  }

  const resolvedUsers = [];
  for (const spec of SEED_USERS) {
    const found = byEmail.get(spec.email.toLowerCase());
    if (found) {
      console.log(`Updating Firebase Auth user: ${spec.email} (${found.localId})`);
      await httpJson(`${IDENTITY_BASE}/accounts:update`, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${token}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          localId: found.localId,
          email: spec.email,
          password: spec.password,
          displayName: spec.fullName,
          emailVerified: true,
        }),
      });
      resolvedUsers.push({ ...spec, uid: found.localId });
    } else {
      console.log(`Creating Firebase Auth user: ${spec.email}`);
      const created = await httpJson(`${IDENTITY_BASE}/accounts`, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${token}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          email: spec.email,
          password: spec.password,
          displayName: spec.fullName,
          emailVerified: true,
        }),
      });
      resolvedUsers.push({ ...spec, uid: created.localId });
    }
  }

  return resolvedUsers;
}

async function listCollectionDocs(collectionName, token, fieldPaths = null) {
  const docs = [];
  let pageToken = null;
  while (true) {
    const params = new URLSearchParams({ pageSize: "300" });
    if (pageToken) params.set("pageToken", pageToken);
    if (Array.isArray(fieldPaths)) {
      for (const fp of fieldPaths) {
        params.append("mask.fieldPaths", fp);
      }
    }
    const resp = await httpJson(`${FIRESTORE_URL}/${collectionName}?${params.toString()}`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    for (const d of resp.documents || []) {
      docs.push(d);
    }
    if (!resp.nextPageToken) break;
    pageToken = resp.nextPageToken;
  }
  return docs;
}

async function getDocOrNull(relativePath, token) {
  try {
    const doc = await httpJson(`${FIRESTORE_URL}/${relativePath}`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    return decodeFsFields(doc.fields || {});
  } catch (err) {
    if (err.status === 404) return null;
    throw err;
  }
}

async function commitBatches(writes, token, batchSize = 150, label = "writes") {
  if (!writes.length) return;
  for (let i = 0; i < writes.length; i += batchSize) {
    const chunk = writes.slice(i, i + batchSize);
    await httpJson(`${FIRESTORE_URL}:commit`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ writes: chunk }),
    });
    console.log(`  Committed ${label}: ${Math.min(i + chunk.length, writes.length)}/${writes.length}`);
  }
}

async function clearAllCollections(token) {
  const collections = ["users", "vehicles", "vehicle_images", "location_pings", "system"];
  const deleteWrites = [];
  for (const col of collections) {
    const docs = await listCollectionDocs(col, token, ["__name__"]);
    if (docs.length > 0) {
      console.log(`Clearing ${docs.length} existing docs from '${col}'...`);
      for (const d of docs) {
        if (d.name) deleteWrites.push({ delete: d.name });
      }
    }
  }
  await commitBatches(deleteWrites, token, 400, "deletes");
}

async function buildSystemStatus(token, now, reset) {
  const existingStatus = reset ? null : await getDocOrNull("system/status", token);
  const allVehicles = await listCollectionDocs("vehicles", token, [
    "isAvailable",
    "currentCity",
    "locationUpdatedAtMs",
    "updatedAtMs",
  ]);
  const allUsers = await listCollectionDocs("users", token, ["role"]);

  const cities = new Set();
  let availableVehicles = 0;
  let lastPingAtMs = 0;

  for (const doc of allVehicles) {
    const data = decodeFsFields(doc.fields || {});
    if (data.isAvailable === true) availableVehicles += 1;
    if (typeof data.currentCity === "string" && data.currentCity.trim()) {
      cities.add(data.currentCity.trim());
    }
    const ts = Number(data.locationUpdatedAtMs || data.updatedAtMs || 0);
    if (Number.isFinite(ts) && ts > lastPingAtMs) {
      lastPingAtMs = ts;
    }
  }

  let totalOwners = 0;
  for (const doc of allUsers) {
    const data = decodeFsFields(doc.fields || {});
    if (data.role === "ROLE_OWNER") totalOwners += 1;
  }

  const activeCityNames = Array.from(cities).sort();

  return {
    status: "UP",
    appName: "GaadiChahiye",
    totalVehicles: allVehicles.length,
    availableVehicles,
    activeCities: activeCityNames.length,
    activeCityNames,
    totalOwners,
    lastPingAtMs: lastPingAtMs || now,
    updatedAtMs: now,
    apkVersion: existingStatus?.apkVersion || "1.0.0",
    apkSizeBytes: Number.isInteger(existingStatus?.apkSizeBytes) ? existingStatus.apkSizeBytes : 0,
    apkSha256: typeof existingStatus?.apkSha256 === "string" ? existingStatus.apkSha256 : "",
  };
}

async function main() {
  const { reset } = parseArgs(process.argv);
  const modeLabel = reset ? "RESET (wipe non-seed data)" : "PRESERVE-NON-SEED (safe upsert)";
  console.log(`GaadiChahiye seed starting for project '${PROJECT_ID}' in mode: ${modeLabel}`);

  const token = await getOAuthToken();

  console.log("1. Synchronizing Firebase Auth users...");
  const authUsers = await syncAuthUsers(token, reset);
  const byKey = new Map(authUsers.map((u) => [u.key, u]));

  if (reset) {
    console.log("2. Clearing existing Firestore collections (--reset)...");
    await clearAllCollections(token);
  } else {
    console.log("2. Preserving existing non-seed Firestore documents...");
  }

  const now = Date.now();
  const seedWrites = [];

  for (const u of authUsers) {
    seedWrites.push(
      buildUpdateWrite(`users/${u.uid}`, {
        uid: u.uid,
        phone: u.phone,
        email: u.email,
        fullName: u.fullName,
        role: u.role,
        city: u.city,
        companyName: u.companyName,
        autoShareLocation: u.role === "ROLE_OWNER",
        active: true,
        isSeed: true,
        createdAtMs: now,
        updatedAtMs: now,
      })
    );
  }

  for (let i = 0; i < SEED_VEHICLES.length; i += 1) {
    const v = SEED_VEHICLES[i];
    const owner = byKey.get(v.ownerKey);
    if (!owner) {
      throw new Error(`Missing resolved owner '${v.ownerKey}' for vehicle '${v.vehicleId}'.`);
    }
    const pingTs = now - randomFreshOffsetMs();
    const createdTs = now - (45 + i * 5) * 60 * 1000;
    const pingId = `ping_seed_${String(i + 1).padStart(2, "0")}`;

    seedWrites.push(
      buildUpdateWrite(`vehicles/${v.vehicleId}`, {
        vehicleId: v.vehicleId,
        ownerUid: owner.uid,
        ownerName: owner.fullName,
        ownerPhone: owner.phone,
        title: v.title,
        vehicleNumber: v.vehicleNumber,
        vehicleType: v.vehicleType,
        bodyType: v.bodyType,
        capacityKg: v.capacityKg,
        pricePerKm: v.pricePerKm,
        isAvailable: v.isAvailable,
        currentLat: v.currentLat,
        currentLng: v.currentLng,
        currentCity: v.currentCity,
        currentAddress: v.currentArea,
        locationSource: "SEED",
        locationUpdatedAtMs: pingTs,
        desiredDestinations: expandDestinations(v.desiredDestinations),
        photoIds: [],
        coverImageId: "",
        notes: v.notes,
        isSeed: true,
        createdAtMs: createdTs,
        updatedAtMs: pingTs,
      })
    );

    seedWrites.push(
      buildUpdateWrite(`location_pings/${pingId}`, {
        pingId,
        vehicleId: v.vehicleId,
        ownerUid: owner.uid,
        lat: v.currentLat,
        lng: v.currentLng,
        city: v.currentCity,
        address: v.currentArea,
        source: "SEED",
        accuracyMeters: 15,
        isSeed: true,
        createdAtMs: pingTs,
      })
    );
  }

  console.log(`3. Upserting ${seedWrites.length} seed docs (users, vehicles, location_pings)...`);
  await commitBatches(seedWrites, token, 150, "seed docs");

  console.log("4. Computing and updating system/status summary doc...");
  const statusDoc = await buildSystemStatus(token, now, reset);
  await commitBatches([buildUpdateWrite("system/status", statusDoc)], token, 10, "system/status");

  console.log("SEED COMPLETE!");
  console.log(
    "Auth Users:",
    authUsers.map((u) => `${u.phone} (${u.role}) -> ${u.uid}`).join("; ")
  );
  console.log("System Status:", JSON.stringify(statusDoc));
}

main().catch((err) => {
  console.error("SEED FAILED:", err);
  process.exit(1);
});
