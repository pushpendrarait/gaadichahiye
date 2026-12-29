import { initializeApp } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-app.js";
import {
  getAuth,
  onAuthStateChanged,
  signInWithEmailAndPassword,
  createUserWithEmailAndPassword,
  updateProfile,
  signOut
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  query,
  where,
  orderBy,
  limit
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-firestore.js";

import {
  INDIAN_HUBS,
  VEHICLE_TYPES,
  BODY_TYPES,
  vehicleTypeLabel,
  bodyTypeLabel,
  locationSourceLabel,
  haversineKm,
  normalizeIndianPhone,
  phoneToEmail,
  formatCapacity,
  formatPricePerKm,
  formatBytes,
  formatDistance,
  timeAgo,
  pingFreshness,
  searchLocalHubs,
  nearestHub,
  resolveDestination,
  vehicleSilhouetteSvg
} from "./cities.js";

// ==================== FIREBASE INITIALIZATION (SPARK FREE PLAN) ====================

const FIREBASE_CONFIG = {
  projectId: "gaadichahiye-pushp",
  appId: "1:1038774348805:web:b3eef412c471ef911ac06c",
  storageBucket: "gaadichahiye-pushp.firebasestorage.app",
  apiKey: "AIzaSyDPLnmVqdpwFgvXRfvv_mHf11eD_xCp_gs",
  authDomain: "gaadichahiye-pushp.firebaseapp.com",
  messagingSenderId: "1038774348805",
  projectNumber: "1038774348805"
};

const app = initializeApp(FIREBASE_CONFIG);
const auth = getAuth(app);
const db = getFirestore(app);

// ==================== GLOBAL STATE ====================

const AUTO_SHARE_INTERVAL_MS = 15 * 60 * 1000;
const PHOTO_TARGET_MAX_BYTES = 320 * 1024;
const PHOTO_HARD_MAX_BYTES = 550000;
const PHOTO_HARD_MAX_B64 = 750000;

const state = {
  authMode: "signin",
  user: null,
  profile: null,
  activeTab: "search",
  mobileSearchView: "list",

  // Public system status
  systemStatus: null,
  statusRttMs: null,

  // Search state
  allAvailableVehicles: [],
  filteredVehicles: [],
  highlightedVehicleId: null,
  fromLoc: null, // { name, city, address, lat, lng }
  toLoc: null,
  fromRadiusKm: 5,
  fromCustomMode: false,
  toRadiusKm: 5,
  toCustomMode: false,
  includeOpenRoute: false,
  filterType: "",
  filterMinCapacity: 0,
  filterMaxPrice: 0,
  sortBy: "nearest",
  mapPickTarget: null, // null | 'from' | 'to'

  // Leaflet instances
  searchMap: null,
  searchMapLayer: null,
  searchMapMarkers: new Map(),
  ownerMap: null,
  ownerMapLayer: null,
  ownerMapMode: "current", // 'current' | 'dest'

  // Image cache (imageId -> dataURL | null)
  imageCache: new Map(),
  imageInflight: new Map(),

  // Owner fleet state
  ownerVehicles: [],
  ownerPings: [],
  editingVehicleId: null,
  formLocation: null, // { lat, lng, city, address, source }
  formDestinations: [], // [{ name, city, address, lat, lng }]
  formPhotos: [null, null, null, null], // { slot, imageId, imageBase64, sizeBytes, dataUrl, isExisting, dirty }
  deletedImageIds: [],

  // 15-min auto location share
  autoShareEnabled: false,
  autoShareNextAtMs: 0,
  autoShareTimerId: null,
  autoShareTickId: null,
  lastPingSentAtMs: 0,

  // Confirm modal callback
  confirmCallback: null
};

// ==================== DOM & SAFETY HELPERS ====================

const $ = (id) => document.getElementById(id);

function escapeHtml(str) {
  return String(str ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function safePhoneDigits(raw) {
  const norm = normalizeIndianPhone(raw);
  return norm.valid ? norm.phone : "";
}

function showToast(message, type = "info") {
  const stack = $("toast-stack");
  if (!stack) return;
  const el = document.createElement("div");
  el.className = `toast ${type === "success" ? "toast-success" : type === "error" ? "toast-error" : ""}`;
  el.textContent = message;
  stack.appendChild(el);
  window.setTimeout(() => {
    el.style.opacity = "0";
    el.style.transition = "opacity 0.25s ease";
    window.setTimeout(() => el.remove(), 260);
  }, 3800);
}

function setBannerError(elId, msg) {
  const el = $(elId);
  if (!el) return;
  if (!msg) {
    el.classList.add("hidden");
    el.textContent = "";
  } else {
    el.textContent = msg;
    el.classList.remove("hidden");
  }
}

function friendlyFirebaseError(err) {
  const code = String(err?.code || "");
  if (code.includes("invalid-credential") || code.includes("wrong-password") || code.includes("user-not-found")) {
    return "Invalid mobile number or PIN. Please check and try again.";
  }
  if (code.includes("email-already-in-use")) {
    return "This mobile number is already registered. Switch to Sign In.";
  }
  if (code.includes("weak-password")) {
    return "PIN / Password must be at least 6 characters.";
  }
  if (code.includes("network-request-failed")) {
    return "Network error. Check your internet connection and retry.";
  }
  if (code.includes("permission-denied")) {
    return "Permission denied by Firestore rules. Verify your account role and fields.";
  }
  return err?.message || "Something went wrong. Please retry.";
}

// ==================== NOMINATIM RATE-LIMITED GEOCODER ====================

const nominatimCache = new Map();
let lastNominatimCallMs = 0;
let nominatimQueue = Promise.resolve();

function scheduleNominatim(fn) {
  const task = nominatimQueue.then(async () => {
    const elapsed = Date.now() - lastNominatimCallMs;
    const waitMs = Math.max(0, 1100 - elapsed);
    if (waitMs > 0) await new Promise((r) => setTimeout(r, waitMs));
    lastNominatimCallMs = Date.now();
    return fn();
  });
  nominatimQueue = task.catch(() => {});
  return task;
}

async function fetchJsonWithTimeout(url, timeoutMs = 5000) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const res = await fetch(url, {
      signal: controller.signal,
      headers: { Accept: "application/json" }
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    return await res.json();
  } finally {
    clearTimeout(timer);
  }
}

async function searchPlacesNominatim(rawQuery) {
  const q = String(rawQuery || "").trim();
  if (q.length < 3) return [];
  const key = `f:${q.toLowerCase()}`;
  if (nominatimCache.has(key)) return nominatimCache.get(key);

  const url = `https://nominatim.openstreetmap.org/search?format=json&countrycodes=in&limit=6&addressdetails=1&q=${encodeURIComponent(q)}`;
  try {
    const rows = await scheduleNominatim(() => fetchJsonWithTimeout(url, 5000));
    const parsed = (Array.isArray(rows) ? rows : []).map((row) => {
      const addr = row.address || {};
      const city = addr.city || addr.town || addr.village || addr.state_district || addr.county || row.name || "";
      const shortName = row.name || (row.display_name || "").split(",")[0] || city;
      return {
        name: String(shortName).trim(),
        city: String(city || shortName).trim(),
        state: String(addr.state || "India").trim(),
        address: String(row.display_name || shortName).trim(),
        lat: Number(row.lat),
        lng: Number(row.lon),
        source: "osm"
      };
    }).filter((p) => Number.isFinite(p.lat) && Number.isFinite(p.lng));

    if (nominatimCache.size >= 60) {
      const firstKey = nominatimCache.keys().next().value;
      nominatimCache.delete(firstKey);
    }
    nominatimCache.set(key, parsed);
    return parsed;
  } catch {
    return [];
  }
}

async function reverseGeocode(lat, lng) {
  const fallbackHub = nearestHub(lat, lng);
  const key = `r:${lat.toFixed(3)},${lng.toFixed(3)}`;
  if (nominatimCache.has(key)) return nominatimCache.get(key);

  const url = `https://nominatim.openstreetmap.org/reverse?format=json&zoom=14&lat=${encodeURIComponent(lat)}&lon=${encodeURIComponent(lng)}`;
  try {
    const data = await scheduleNominatim(() => fetchJsonWithTimeout(url, 4500));
    const addr = data?.address || {};
    const city = addr.city || addr.town || addr.village || addr.state_district || fallbackHub?.city || "India";
    const suburb = addr.suburb || addr.neighbourhood || addr.industrial || addr.road || "";
    const shortName = suburb ? `${suburb}, ${city}` : city;
    const out = {
      name: shortName,
      city,
      address: String(data?.display_name || shortName),
      lat,
      lng
    };
    if (nominatimCache.size >= 60) nominatimCache.delete(nominatimCache.keys().next().value);
    nominatimCache.set(key, out);
    return out;
  } catch {
    if (fallbackHub) {
      return {
        name: `${fallbackHub.name}${fallbackHub.distanceKm > 3 ? ` (~${Math.round(fallbackHub.distanceKm)} km)` : ""}`,
        city: fallbackHub.city,
        address: `${fallbackHub.name}, ${fallbackHub.state}`,
        lat,
        lng
      };
    }
    return { name: `${lat.toFixed(4)}, ${lng.toFixed(4)}`, city: "India", address: `${lat.toFixed(4)}, ${lng.toFixed(4)}`, lat, lng };
  }
}

function attachAutocomplete({ inputEl, listEl, onSelect }) {
  let debounceTimer = null;
  let activeReqId = 0;

  function renderItems(items, loadingNote = "") {
    if (!items.length && !loadingNote) {
      listEl.innerHTML = `<div class="ac-empty">No matches found. Try a nearby city or hub.</div>`;
      listEl.classList.remove("hidden");
      return;
    }
    const html = items.map((item, idx) => {
      const sub = item.address || [item.city, item.state].filter(Boolean).join(", ");
      const tag = item.source === "osm" ? "OSM" : "HUB";
      return `
        <button type="button" class="ac-item" data-idx="${idx}" role="option">
          <div class="ac-item-main">
            <div class="ac-item-title">${escapeHtml(item.name)}</div>
            <div class="ac-item-sub">${escapeHtml(sub)}</div>
          </div>
          <span class="ac-item-tag">${tag}</span>
        </button>
      `;
    }).join("") + (loadingNote ? `<div class="ac-empty">${escapeHtml(loadingNote)}</div>` : "");
    listEl.innerHTML = html;
    listEl.classList.remove("hidden");
    listEl.querySelectorAll(".ac-item").forEach((btn) => {
      btn.addEventListener("mousedown", (e) => {
        e.preventDefault();
        const picked = items[Number(btn.dataset.idx)];
        listEl.classList.add("hidden");
        if (picked) onSelect(picked);
      });
    });
  }

  function dedupePlaces(localItems, osmItems) {
    const out = [...localItems];
    for (const remote of osmItems) {
      const duplicate = out.some(
        (existing) =>
          existing.name.toLowerCase() === remote.name.toLowerCase() &&
          haversineKm(existing.lat, existing.lng, remote.lat, remote.lng) < 5
      );
      if (!duplicate) out.push(remote);
    }
    return out.slice(0, 8);
  }

  inputEl.addEventListener("focus", () => {
    const local = searchLocalHubs(inputEl.value, 6);
    renderItems(local);
  });

  inputEl.addEventListener("input", () => {
    const q = inputEl.value.trim();
    const local = searchLocalHubs(q, 6);
    renderItems(local, q.length >= 3 ? "Searching OpenStreetMap…" : "");

    clearTimeout(debounceTimer);
    if (q.length < 3) return;
    const reqId = ++activeReqId;
    debounceTimer = setTimeout(async () => {
      const remote = await searchPlacesNominatim(q);
      if (reqId !== activeReqId) return;
      if (document.activeElement !== inputEl) return;
      renderItems(dedupePlaces(local, remote));
    }, 600);
  });

  inputEl.addEventListener("blur", () => {
    setTimeout(() => listEl.classList.add("hidden"), 150);
  });
}

// ==================== LEAFLET SAFE HELPERS ====================

async function waitForLeaflet(maxWaitMs = 2500) {
  if (window.L) return window.L;
  const start = Date.now();
  while (Date.now() - start < maxWaitMs) {
    await new Promise((r) => setTimeout(r, 120));
    if (window.L) return window.L;
  }
  // Secondary CDN attempt if unpkg was blocked
  if (!document.querySelector("script[data-leaflet-fallback]")) {
    await new Promise((resolve) => {
      const s = document.createElement("script");
      s.src = "https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/leaflet.min.js";
      s.crossOrigin = "";
      s.dataset.leafletFallback = "1";
      s.onload = resolve;
      s.onerror = resolve;
      document.head.appendChild(s);
    });
  }
  return window.L || null;
}

function makeMarkerIcon(L, cls, glyph) {
  return L.divIcon({
    className: "",
    html: `<div class="gc-marker ${cls}"><span>${escapeHtml(glyph)}</span></div>`,
    iconSize: [30, 30],
    iconAnchor: [15, 30],
    popupAnchor: [0, -28]
  });
}

// ==================== SYSTEM STATUS TELEMETRY ====================

async function loadSystemStatus() {
  const startMs = performance.now();
  try {
    const snap = await getDoc(doc(db, "system", "status"));
    const rtt = Math.round(performance.now() - startMs);
    state.statusRttMs = rtt;
    if (snap.exists()) {
      state.systemStatus = snap.data();
    } else {
      state.systemStatus = {
        status: "UP",
        totalVehicles: 0,
        availableVehicles: 0,
        activeCities: [],
        totalOwners: 0,
        lastPingAtMs: 0,
        updatedAtMs: Date.now(),
        apkVersion: "1.0.0",
        apkSizeBytes: 0,
        apkSha256: ""
      };
    }
    renderSystemStatus();
  } catch (err) {
    console.warn("system/status read failed:", err);
    state.statusRttMs = null;
    if ($("hero-status-pill")) $("hero-status-pill").textContent = "Cloud Unavailable";
    if ($("tele-status")) $("tele-status").textContent = "ERR";
    if ($("tele-rtt")) $("tele-rtt").textContent = "Retry connection";
    if ($("status-health-pill")) $("status-health-pill").textContent = "Cloud Status: Offline";
  }
}

function renderSystemStatus() {
  const s = state.systemStatus || {};
  const statusStr = String(s.status || "UP").toUpperCase();
  const totalV = Number(s.totalVehicles ?? 0);
  const availV = Number(s.availableVehicles ?? 0);
  const cities = Array.isArray(s.activeCityNames)
    ? s.activeCityNames
    : Array.isArray(s.activeCities)
      ? s.activeCities
      : [];
  const cityCount = Array.isArray(s.activeCities)
    ? s.activeCities.length
    : Number.isFinite(Number(s.activeCities))
      ? Number(s.activeCities)
      : cities.length;
  const lastPing = Number(s.lastPingAtMs || 0);
  const apkVersion = String(s.apkVersion || "1.0.0");
  const apkSizeBytes = Number(s.apkSizeBytes || 0);
  const apkSha256 = String(s.apkSha256 || "");
  const rttLabel = state.statusRttMs != null ? `${state.statusRttMs} ms RTT` : "Connected";

  // Hero strip
  if ($("hero-status-pill")) $("hero-status-pill").textContent = `System ${statusStr} · ${rttLabel}`;
  if ($("tele-status")) $("tele-status").textContent = statusStr;
  if ($("tele-rtt")) $("tele-rtt").textContent = rttLabel;
  if ($("tele-total")) $("tele-total").textContent = String(totalV);
  if ($("tele-available")) $("tele-available").textContent = String(availV);
  if ($("tele-cities")) $("tele-cities").textContent = String(cityCount);
  if ($("tele-last-ping")) $("tele-last-ping").textContent = lastPing ? `Ping: ${timeAgo(lastPing)}` : "No pings yet";
  if ($("hero-apk-version")) $("hero-apk-version").textContent = apkVersion;

  // Status tab
  if ($("status-health-pill")) $("status-health-pill").textContent = `Cloud Status: ${statusStr} (${rttLabel})`;
  if ($("st-service")) $("st-service").textContent = statusStr;
  if ($("st-rtt")) $("st-rtt").textContent = `Firestore ${rttLabel}`;
  if ($("st-total")) $("st-total").textContent = String(totalV);
  if ($("st-owners")) $("st-owners").textContent = `Registered owners: ${Number(s.totalOwners ?? 0)}`;
  if ($("st-available")) $("st-available").textContent = String(availV);
  if ($("st-last-ping")) $("st-last-ping").textContent = lastPing ? timeAgo(lastPing) : "—";
  if ($("st-updated")) $("st-updated").textContent = s.updatedAtMs ? `Synced ${timeAgo(s.updatedAtMs)}` : "Updated: —";

  // APK metadata IDs (required DOM IDs)
  if ($("apk-version")) $("apk-version").textContent = apkVersion;
  if ($("apk-size")) $("apk-size").textContent = formatBytes(apkSizeBytes);
  if ($("apk-sha256")) $("apk-sha256").textContent = apkSha256 || "Pending release checksum";

  const cityWrap = $("st-cities-chips");
  if (cityWrap) {
    cityWrap.innerHTML = cities.length
      ? cities.map((c) => `<span class="dest-chip">${escapeHtml(c)}</span>`).join("")
      : `<span class="field-hint">No active hubs listed yet.</span>`;
  }
}

/**
 * Non-destructively updates system/status from current vehicles snapshot
 * while preserving apkVersion, apkSizeBytes, apkSha256, and totalOwners.
 */
async function refreshSystemStatusFromFleet() {
  if (!state.user) return;
  try {
    const snap = await getDocs(collection(db, "vehicles"));
    const cities = new Set();
    let available = 0;
    let lastPing = 0;
    snap.forEach((d) => {
      const v = d.data();
      if (v.isAvailable === true) available += 1;
      if (typeof v.currentCity === "string" && v.currentCity.trim()) cities.add(v.currentCity.trim());
      const ts = Number(v.locationUpdatedAtMs || v.updatedAtMs || 0);
      if (ts > lastPing) lastPing = ts;
    });
    const now = Date.now();
    const activeCityNames = Array.from(cities).sort();
    await setDoc(
      doc(db, "system", "status"),
      {
        status: "UP",
        appName: "GaadiChahiye",
        totalVehicles: snap.size,
        availableVehicles: available,
        activeCities: activeCityNames.length,
        activeCityNames,
        lastPingAtMs: lastPing || now,
        updatedAtMs: now
      },
      { merge: true }
    );
    await loadSystemStatus();
  } catch (err) {
    console.warn("Could not refresh system/status:", err);
  }
}

// ==================== INITIALIZE STATIC SELECTS ====================

function populateStaticSelects() {
  const uniqueCities = Array.from(new Set(INDIAN_HUBS.map((h) => h.city))).sort();
  const cityOptions = `<option value="">Select city</option>` +
    uniqueCities.map((c) => `<option value="${escapeHtml(c)}">${escapeHtml(c)}</option>`).join("");
  $("reg-city").innerHTML = cityOptions;
  $("pm-city").innerHTML = cityOptions;

  $("manual-ping-city").innerHTML = INDIAN_HUBS.map(
    (h, idx) => `<option value="${idx}">${escapeHtml(h.name)} (${escapeHtml(h.state)})</option>`
  ).join("");

  $("filter-vehicle-type").innerHTML =
    `<option value="">All Vehicle Types</option>` +
    VEHICLE_TYPES.map((t) => `<option value="${t.value}">${escapeHtml(t.label)}</option>`).join("");

  $("vf-type").innerHTML = VEHICLE_TYPES.map(
    (t) => `<option value="${t.value}">${escapeHtml(t.label)} (${escapeHtml(t.hint)})</option>`
  ).join("");

  $("vf-body").innerHTML = BODY_TYPES.map(
    (b) => `<option value="${b.value}">${escapeHtml(b.label)}</option>`
  ).join("");
}

// ==================== AUTH FLOW ====================

function setAuthMode(mode) {
  state.authMode = mode;
  document.querySelectorAll(".auth-tab").forEach((btn) => {
    const active = btn.dataset.authMode === mode;
    btn.classList.toggle("active", active);
    btn.setAttribute("aria-selected", String(active));
  });
  setBannerError("auth-error", "");

  if (mode === "signin") {
    $("signin-form").classList.remove("hidden");
    $("register-form").classList.add("hidden");
    $("auth-heading").textContent = "Sign in with Mobile & PIN";
    $("auth-subheading").textContent = "No SMS OTP wait. Use your 10-digit Indian mobile number and 6+ character PIN.";
  } else {
    $("signin-form").classList.add("hidden");
    $("register-form").classList.remove("hidden");
    const isOwner = mode === "register-owner";
    $("auth-heading").textContent = isOwner ? "Register Vehicle Owner" : "Register Customer Account";
    $("auth-subheading").textContent = isOwner
      ? "List your trucks, upload photos, and share 15-min location updates."
      : "Search nearby commercial vehicles and contact owners directly.";
    $("reg-company-wrap").classList.toggle("hidden", !isOwner);
    $("register-submit").textContent = isOwner ? "Create Owner Account" : "Create Customer Account";
  }
}

async function handleSignIn(rawPhone, pin) {
  setBannerError("auth-error", "");
  const norm = normalizeIndianPhone(rawPhone);
  if (!norm.valid) {
    setBannerError("auth-error", norm.error);
    return;
  }
  if (String(pin || "").length < 6) {
    setBannerError("auth-error", "PIN / Password must be at least 6 characters.");
    return;
  }
  const btn = $("signin-submit");
  btn.disabled = true;
  btn.textContent = "Signing in…";
  try {
    await signInWithEmailAndPassword(auth, phoneToEmail(norm.phone), pin);
    showToast("Signed in successfully.", "success");
  } catch (err) {
    setBannerError("auth-error", friendlyFirebaseError(err));
  } finally {
    btn.disabled = false;
    btn.textContent = "Sign In";
  }
}

async function handleRegister(e) {
  e.preventDefault();
  setBannerError("auth-error", "");
  const fullName = $("reg-name").value.trim();
  const norm = normalizeIndianPhone($("reg-phone").value);
  const pin = $("reg-pin").value;
  const city = $("reg-city").value;
  const isOwner = state.authMode === "register-owner";
  const role = isOwner ? "ROLE_OWNER" : "ROLE_CUSTOMER";
  const company = isOwner ? $("reg-company").value.trim() : "";

  if (fullName.length < 2 || fullName.length > 100) {
    setBannerError("auth-error", "Enter your full name (2–100 characters).");
    return;
  }
  if (!norm.valid) {
    setBannerError("auth-error", norm.error);
    return;
  }
  if (pin.length < 6) {
    setBannerError("auth-error", "Create a PIN / Password with at least 6 characters.");
    return;
  }

  const email = phoneToEmail(norm.phone).toLowerCase();
  const btn = $("register-submit");
  btn.disabled = true;
  btn.textContent = "Creating account…";
  try {
    const cred = await createUserWithEmailAndPassword(auth, email, pin);
    await updateProfile(cred.user, { displayName: fullName }).catch(() => {});
    const now = Date.now();
    const profileDoc = {
      uid: cred.user.uid,
      phone: norm.phone,
      email,
      fullName,
      role,
      city,
      companyName: company,
      businessName: company,
      autoShareLocation: false,
      active: true,
      createdAtMs: now,
      updatedAtMs: now
    };
    await setDoc(doc(db, "users", cred.user.uid), profileDoc);
    state.profile = profileDoc;
    showToast(`Welcome to GaadiChahiye, ${fullName}!`, "success");
    syncAuthenticatedUI();
  } catch (err) {
    setBannerError("auth-error", friendlyFirebaseError(err));
  } finally {
    btn.disabled = false;
    btn.textContent = isOwner ? "Create Owner Account" : "Create Customer Account";
  }
}

async function loadUserProfile(user) {
  const snap = await getDoc(doc(db, "users", user.uid));
  if (snap.exists()) {
    const d = snap.data();
    return {
      ...d,
      companyName: d.companyName || d.businessName || "",
      businessName: d.businessName || d.companyName || "",
      autoShareLocation: Boolean(d.autoShareLocation)
    };
  }
  // Safe recovery if Auth user exists without a Firestore users doc
  const email = String(user.email || "").toLowerCase();
  const phoneGuess = email.split("@")[0];
  const norm = normalizeIndianPhone(phoneGuess);
  const now = Date.now();
  const fallback = {
    uid: user.uid,
    phone: norm.valid ? norm.phone : "9999999999",
    email,
    fullName: (user.displayName && user.displayName.length >= 2) ? user.displayName : "GaadiChahiye User",
    role: "ROLE_CUSTOMER",
    city: "",
    companyName: "",
    businessName: "",
    autoShareLocation: false,
    active: true,
    createdAtMs: now,
    updatedAtMs: now
  };
  try {
    await setDoc(doc(db, "users", user.uid), fallback);
  } catch (err) {
    console.warn("Profile recovery write skipped:", err);
  }
  return fallback;
}

function syncAuthenticatedUI() {
  const p = state.profile;
  if (!p) return;
  const initials = (p.fullName || "U").trim().split(/\s+/).map((w) => w[0]).join("").slice(0, 2).toUpperCase();
  $("header-avatar").textContent = initials;
  $("header-user-name").textContent = p.fullName.split(" ")[0];
  $("header-role-chip").textContent = p.role === "ROLE_OWNER" ? "Owner" : "Customer";

  const isOwner = p.role === "ROLE_OWNER";
  $("fleet-customer-gate").classList.toggle("hidden", isOwner);
  $("fleet-owner-workspace").classList.toggle("hidden", !isOwner);

  // Restore auto-share preference
  const localPref = localStorage.getItem(`gc_autoshare_${p.uid}`);
  const enabled = isOwner && (p.autoShareLocation || localPref === "1");
  setAutoShareState(enabled, false);
}

// ==================== TAB NAVIGATION ====================

async function switchTab(tab) {
  state.activeTab = tab;
  document.querySelectorAll("[data-tab]").forEach((btn) => {
    btn.classList.toggle("active", btn.dataset.tab === tab);
  });
  $("tab-search").classList.toggle("hidden", tab !== "search");
  $("tab-fleet").classList.toggle("hidden", tab !== "fleet");
  $("tab-status").classList.toggle("hidden", tab !== "status");

  if (tab === "search") {
    await ensureSearchMap();
    if (state.searchMap) setTimeout(() => state.searchMap.invalidateSize(), 100);
    await loadAvailableVehicles();
  } else if (tab === "fleet" && state.profile?.role === "ROLE_OWNER") {
    await ensureOwnerMap();
    if (state.ownerMap) setTimeout(() => state.ownerMap.invalidateSize(), 100);
    await Promise.all([loadOwnerVehicles(), loadOwnerPings()]);
  } else if (tab === "status") {
    await loadSystemStatus();
  }
}

// ==================== IMAGE LAZY LOADER & CACHE ====================

async function loadVehicleImageUrl(imageId) {
  if (!imageId) return null;
  if (state.imageCache.has(imageId)) return state.imageCache.get(imageId);
  if (state.imageInflight.has(imageId)) return state.imageInflight.get(imageId);

  const p = (async () => {
    try {
      const snap = await getDoc(doc(db, "vehicle_images", imageId));
      if (!snap.exists()) {
        state.imageCache.set(imageId, null);
        return null;
      }
      const d = snap.data();
      const raw = String(d.imageBase64 || "").replace(/^data:image\/[a-z+]+;base64,/i, "");
      if (!raw) {
        state.imageCache.set(imageId, null);
        return null;
      }
      const dataUrl = `data:${d.mimeType || "image/jpeg"};base64,${raw}`;
      state.imageCache.set(imageId, dataUrl);
      return dataUrl;
    } catch {
      return null;
    } finally {
      state.imageInflight.delete(imageId);
    }
  })();

  state.imageInflight.set(imageId, p);
  return p;
}

async function fetchVehicleImageDoc(imageId) {
  const snap = await getDoc(doc(db, "vehicle_images", imageId));
  if (!snap.exists()) return null;
  const d = snap.data();
  const raw = String(d.imageBase64 || "").replace(/^data:image\/[a-z+]+;base64,/i, "");
  return {
    imageId: snap.id,
    slot: Number(d.slot ?? 0),
    sizeBytes: Number(d.sizeBytes ?? 0),
    mimeType: d.mimeType || "image/jpeg",
    imageBase64: raw,
    dataUrl: `data:${d.mimeType || "image/jpeg"};base64,${raw}`
  };
}

// ==================== SEARCH VEHICLES ENGINE ====================

async function loadAvailableVehicles() {
  try {
    let snap;
    try {
      snap = await getDocs(
        query(
          collection(db, "vehicles"),
          where("isAvailable", "==", true),
          orderBy("locationUpdatedAtMs", "desc"),
          limit(200)
        )
      );
    } catch {
      // Fallback if composite index is still building
      snap = await getDocs(
        query(collection(db, "vehicles"), where("isAvailable", "==", true), limit(200))
      );
    }
    const list = [];
    snap.forEach((docSnap) => {
      const v = docSnap.data();
      list.push({
        ...v,
        vehicleId: v.vehicleId || docSnap.id,
        currentAddress: v.currentAddress || v.currentArea || v.currentCity || "",
        desiredDestinations: Array.isArray(v.desiredDestinations) ? v.desiredDestinations : [],
        photoIds: Array.isArray(v.photoIds) ? v.photoIds : []
      });
    });
    list.sort((a, b) => Number(b.locationUpdatedAtMs || 0) - Number(a.locationUpdatedAtMs || 0));
    state.allAvailableVehicles = list;
    applySearchFiltersAndRender();
  } catch (err) {
    console.error("Failed loading vehicles:", err);
    showToast(`Failed loading vehicles: ${friendlyFirebaseError(err)}`, "error");
    $("results-count").textContent = "Unable to load vehicles";
  }
}

function getEffectiveFromRadius() {
  if (state.fromCustomMode) {
    const val = Number($("from-custom-km").value);
    return Number.isFinite(val) ? Math.min(500, Math.max(1, val)) : 5;
  }
  return state.fromRadiusKm;
}

function getEffectiveToRadius() {
  if (state.toCustomMode) {
    const val = Number($("to-custom-km").value);
    return Number.isFinite(val) ? Math.min(500, Math.max(1, val)) : 5;
  }
  return state.toRadiusKm;
}

function applySearchFiltersAndRender() {
  const fromR = getEffectiveFromRadius();
  const toR = getEffectiveToRadius();
  const from = state.fromLoc;
  const to = state.toLoc;
  const includeOpen = state.includeOpenRoute;
  const typeF = state.filterType;
  const minCap = Number(state.filterMinCapacity || 0);
  const maxPrice = Number(state.filterMaxPrice || 0);

  const enriched = [];
  for (const v of state.allAvailableVehicles) {
    if (typeF && v.vehicleType !== typeF) continue;
    if (minCap > 0 && Number(v.capacityKg || 0) < minCap) continue;
    if (maxPrice > 0 && Number(v.pricePerKm || 0) > maxPrice) continue;

    let pickupDistKm = null;
    if (from) {
      pickupDistKm = haversineKm(from.lat, from.lng, v.currentLat, v.currentLng);
      if (!Number.isFinite(pickupDistKm) || pickupDistKm > fromR) continue;
    }

    const resolvedDests = v.desiredDestinations.map(resolveDestination).filter(Boolean);
    let destDistKm = null;
    let matchedDestName = "";
    let matchedViaOpenRoute = false;

    if (to) {
      if (resolvedDests.length === 0) {
        if (!includeOpen) continue;
        matchedViaOpenRoute = true;
      } else {
        let bestD = Number.POSITIVE_INFINITY;
        let bestName = "";
        for (const d of resolvedDests) {
          if (d.hasCoords) {
            const dist = haversineKm(to.lat, to.lng, d.lat, d.lng);
            if (dist < bestD) {
              bestD = dist;
              bestName = d.name;
            }
          }
        }
        if (bestD <= toR) {
          destDistKm = bestD;
          matchedDestName = bestName;
        } else {
          continue;
        }
      }
    }

    enriched.push({
      ...v,
      resolvedDests,
      pickupDistKm,
      destDistKm,
      matchedDestName,
      matchedViaOpenRoute
    });
  }

  enriched.sort((a, b) => {
    if (state.sortBy === "price") {
      return Number(a.pricePerKm || 0) - Number(b.pricePerKm || 0);
    }
    if (state.sortBy === "capacity") {
      return Number(b.capacityKg || 0) - Number(a.capacityKg || 0);
    }
    if (state.sortBy === "recent") {
      return Number(b.locationUpdatedAtMs || 0) - Number(a.locationUpdatedAtMs || 0);
    }
    // nearest pickup (fallback to recent ping when no From location set)
    if (from) {
      return (a.pickupDistKm ?? 1e9) - (b.pickupDistKm ?? 1e9);
    }
    return Number(b.locationUpdatedAtMs || 0) - Number(a.locationUpdatedAtMs || 0);
  });

  state.filteredVehicles = enriched;
  renderSearchResults();
  renderSearchMap();
}

function buildDirectContactUrls(v) {
  const phone = safePhoneDigits(v.ownerPhone);
  const telUrl = phone ? `tel:+91${phone}` : "#";
  const fromHint = state.fromLoc ? ` from ${state.fromLoc.name}` : "";
  const toHint = state.toLoc ? ` to ${state.toLoc.name}` : "";
  const waMsg = `Hi ${v.ownerName || "Owner"}, I found your ${v.title} (${v.vehicleNumber}) on GaadiChahiye${fromHint}${toHint}. Is it available?`;
  const waUrl = phone ? `https://wa.me/91${phone}?text=${encodeURIComponent(waMsg)}` : "#";
  const mapsUrl = `https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(`${v.currentLat},${v.currentLng}`)}`;
  return { phone, telUrl, waUrl, mapsUrl };
}

function renderSearchResults() {
  const listEl = $("results-list");
  const emptyEl = $("results-empty");
  const items = state.filteredVehicles;
  const fromR = getEffectiveFromRadius();
  const toR = getEffectiveToRadius();

  $("results-count").textContent = `${items.length} Vehicle${items.length === 1 ? "" : "s"} Available`;
  const parts = [];
  if (state.fromLoc) parts.push(`within ${fromR} km of ${state.fromLoc.name}`);
  if (state.toLoc) parts.push(`heading near ${state.toLoc.name} (${toR} km)`);
  $("results-subtitle").textContent = parts.length ? `Matched ${parts.join(" · ")}` : "Showing all available vehicles across India";

  if (!items.length) {
    listEl.innerHTML = "";
    emptyEl.classList.remove("hidden");
    const canExpand = Boolean(state.fromLoc || state.toLoc);
    emptyEl.innerHTML = `
      <div class="empty-state">
        <h3>No matching vehicles found</h3>
        <p>${canExpand ? "Try widening the From/To radius, enabling open-route vehicles, or viewing all India." : "No available vehicles match your current filters right now."}</p>
        <div style="display:flex;flex-wrap:wrap;gap:8px;justify-content:center;margin-top:4px;">
          ${canExpand ? `<button type="button" class="btn btn-primary btn-sm" id="empty-widen-btn">Widen Radius to 25 km</button>` : ""}
          ${state.toLoc && !state.includeOpenRoute ? `<button type="button" class="btn btn-secondary btn-sm" id="empty-open-btn">Include Open-Route Vehicles</button>` : ""}
          <button type="button" class="btn btn-secondary btn-sm" id="empty-all-india-btn">Show All India</button>
        </div>
      </div>
    `;
    $("empty-widen-btn")?.addEventListener("click", () => {
      setRadius("from", "25");
      if (state.toLoc) setRadius("to", "25");
    });
    $("empty-open-btn")?.addEventListener("click", () => {
      state.includeOpenRoute = true;
      $("filter-open-route").checked = true;
      applySearchFiltersAndRender();
    });
    $("empty-all-india-btn")?.addEventListener("click", clearSearchFiltersToAllIndia);
    return;
  }

  emptyEl.classList.add("hidden");
  emptyEl.innerHTML = "";

  listEl.innerHTML = items.map((v) => {
    const fresh = pingFreshness(v.locationUpdatedAtMs);
    const { telUrl, waUrl } = buildDirectContactUrls(v);
    const coverId = v.coverImageId || v.photoIds[0] || "";
    const cachedUrl = coverId ? state.imageCache.get(coverId) : null;
    const thumbHtml = cachedUrl
      ? `<img src="${cachedUrl}" alt="${escapeHtml(v.title)}" />`
      : vehicleSilhouetteSvg(v.vehicleType, v.bodyType);
    const destChips = v.resolvedDests.length
      ? v.resolvedDests.slice(0, 4).map((d) => `<span class="dest-chip">${escapeHtml(d.name)}</span>`).join("")
      : `<span class="dest-chip dest-chip-open">Open Route · Any Destination</span>`;

    return `
      <article class="v-card ${state.highlightedVehicleId === v.vehicleId ? "highlighted" : ""}" data-vid="${escapeHtml(v.vehicleId)}">
        <div class="v-card-top">
          <div class="v-thumb" data-cover-id="${escapeHtml(coverId)}">
            ${thumbHtml}
            ${v.photoIds.length > 0 ? `<span class="v-thumb-count">${v.photoIds.length} photo${v.photoIds.length > 1 ? "s" : ""}</span>` : ""}
          </div>
          <div class="v-info">
            <div class="v-head-row">
              <div class="v-title">${escapeHtml(v.title)}</div>
              <div class="v-price">${escapeHtml(formatPricePerKm(v.pricePerKm))}</div>
            </div>
            <span class="v-plate">${escapeHtml(v.vehicleNumber)}</span>
            <div class="v-pills">
              <span class="badge badge-navy">${escapeHtml(vehicleTypeLabel(v.vehicleType, true))}</span>
              <span class="badge badge-slate">${escapeHtml(bodyTypeLabel(v.bodyType))}</span>
              <span class="badge badge-amber tabular">${escapeHtml(formatCapacity(v.capacityKg))}</span>
            </div>
          </div>
        </div>

        <div class="v-loc-row">
          <span style="min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">
            <strong>${escapeHtml(v.currentCity || "India")}</strong>${v.currentAddress && v.currentAddress !== v.currentCity ? ` · ${escapeHtml(v.currentAddress)}` : ""}
          </span>
          <span class="badge" style="background:${fresh.bg};color:${fresh.color};border:1px solid ${fresh.color}33;">
            <span class="dot dot-${fresh.level}"></span>
            ${escapeHtml(fresh.label)} · ${escapeHtml(locationSourceLabel(v.locationSource))}
          </span>
        </div>

        <div style="display:flex;flex-wrap:wrap;gap:6px;align-items:center;">
          ${v.pickupDistKm != null ? `<span class="badge badge-blue tabular">Pickup: ${escapeHtml(formatDistance(v.pickupDistKm))} away</span>` : ""}
          ${v.destDistKm != null ? `<span class="badge badge-amber tabular">To ${escapeHtml(v.matchedDestName)}: ${escapeHtml(formatDistance(v.destDistKm))}</span>` : ""}
          ${v.matchedViaOpenRoute ? `<span class="badge badge-emerald">Open-route match</span>` : ""}
        </div>

        <div class="v-dest-row">
          <span style="font-size:11px;font-weight:700;color:#64748B;">Routes:</span>
          ${destChips}
        </div>

        <div class="v-actions">
          <a href="${escapeHtml(telUrl)}" class="btn btn-primary btn-sm" data-stop-card="1">Call Owner</a>
          <a href="${escapeHtml(waUrl)}" target="_blank" rel="noopener" class="btn btn-whatsapp btn-sm" data-stop-card="1">WhatsApp</a>
          <button type="button" class="btn btn-secondary btn-sm" data-open-detail="${escapeHtml(v.vehicleId)}">Details</button>
        </div>
      </article>
    `;
  }).join("");

  // Bind card click & action handlers
  listEl.querySelectorAll(".v-card").forEach((card) => {
    const vid = card.dataset.vid;
    card.addEventListener("click", (e) => {
      if (e.target.closest("[data-stop-card]")) return;
      if (e.target.closest("[data-open-detail]")) {
        openVehicleDetailModal(vid);
        return;
      }
      highlightVehicle(vid, true);
      openVehicleDetailModal(vid);
    });
  });

  // Lazy-load thumbnails for visible cards
  lazyLoadCardThumbnails(listEl);
}

async function lazyLoadCardThumbnails(container) {
  const thumbNodes = Array.from(container.querySelectorAll(".v-thumb[data-cover-id]"))
    .filter((el) => el.dataset.coverId && !state.imageCache.has(el.dataset.coverId));

  // Fetch in batches of 4 to stay gentle on Spark reads
  for (let i = 0; i < thumbNodes.length; i += 4) {
    const batch = thumbNodes.slice(i, i + 4);
    await Promise.all(
      batch.map(async (node) => {
        const id = node.dataset.coverId;
        const url = await loadVehicleImageUrl(id);
        if (url && node.isConnected) {
          const countBadge = node.querySelector(".v-thumb-count");
          node.innerHTML = `<img src="${url}" alt="Vehicle photo" loading="lazy" />`;
          if (countBadge) node.appendChild(countBadge);
        }
      })
    );
  }
}

function highlightVehicle(vid, panMap = false) {
  state.highlightedVehicleId = vid;
  document.querySelectorAll(".v-card").forEach((el) => {
    el.classList.toggle("highlighted", el.dataset.vid === vid);
  });
  if (panMap && state.searchMap && state.searchMapMarkers.has(vid)) {
    const marker = state.searchMapMarkers.get(vid);
    state.searchMap.panTo(marker.getLatLng(), { animate: true });
    marker.openPopup();
  }
}

// ==================== SEARCH LEAFLET MAP ====================

async function ensureSearchMap() {
  if (state.searchMap) return state.searchMap;
  const L = await waitForLeaflet();
  if (!L) {
    $("search-map").classList.add("hidden");
    const fb = $("search-map-fallback");
    fb.classList.remove("hidden");
    fb.innerHTML = `
      <div class="map-fallback-card">
        <h3>Interactive Map Offline</h3>
        <p style="color:#64748B;font-size:13px;margin:6px 0 12px;">Leaflet tiles CDN could not be loaded right now. All distance calculations, radius matching, and vehicle cards remain fully functional.</p>
        <div id="fallback-pins-summary" style="font-size:12px;color:#0F2942;font-weight:600;"></div>
      </div>
    `;
    return null;
  }

  $("search-map").classList.remove("hidden");
  $("search-map-fallback").classList.add("hidden");

  const map = L.map("search-map", { zoomControl: true }).setView([20.5937, 78.9629], 5);
  L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
    maxZoom: 18,
    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
  }).addTo(map);

  map.on("click", async (ev) => {
    if (!state.mapPickTarget) return;
    const { lat, lng } = ev.latlng;
    const target = state.mapPickTarget;
    setMapPickTarget(null);
    const rev = await reverseGeocode(lat, lng);
    if (target === "from") {
      setFromLocation(rev);
    } else if (target === "to") {
      setToLocation(rev);
    }
    showToast(`${target === "from" ? "Pickup" : "Destination"} set to ${rev.name}`, "success");
  });

  state.searchMap = map;
  state.searchMapLayer = L.layerGroup().addTo(map);
  return map;
}

function setMapPickTarget(target) {
  state.mapPickTarget = target;
  $("from-map-pick-btn").classList.toggle("btn-navy", target === "from");
  $("from-map-pick-btn").classList.toggle("btn-secondary", target !== "from");
  $("to-map-pick-btn").classList.toggle("btn-primary", target === "to");
  $("to-map-pick-btn").classList.toggle("btn-secondary", target !== "to");
  const banner = $("map-pick-banner");
  if (target) {
    banner.classList.remove("hidden");
    $("map-pick-text").textContent =
      target === "from" ? "Click the map to set FROM pickup pin" : "Click the map to set TO destination pin";
    if (window.innerWidth <= 860) setMobileSearchView("map");
  } else {
    banner.classList.add("hidden");
  }
}

function renderSearchMap() {
  const map = state.searchMap;
  const L = window.L;
  if (!map || !L || !state.searchMapLayer) {
    const fbSum = $("fallback-pins-summary");
    if (fbSum) {
      fbSum.textContent = `${state.filteredVehicles.length} matching vehicle pin(s)` +
        (state.fromLoc ? ` · From ${state.fromLoc.name} (${getEffectiveFromRadius()} km)` : "") +
        (state.toLoc ? ` · To ${state.toLoc.name} (${getEffectiveToRadius()} km)` : "");
    }
    return;
  }

  state.searchMapLayer.clearLayers();
  state.searchMapMarkers.clear();

  const bounds = [];

  if (state.fromLoc) {
    const rMeters = getEffectiveFromRadius() * 1000;
    const circle = L.circle([state.fromLoc.lat, state.fromLoc.lng], {
      radius: rMeters,
      color: "#1D4ED8",
      weight: 2,
      fillColor: "#3B82F6",
      fillOpacity: 0.14
    }).addTo(state.searchMapLayer);
    L.marker([state.fromLoc.lat, state.fromLoc.lng], {
      icon: makeMarkerIcon(L, "gc-marker-from", "F")
    })
      .bindPopup(`<strong>FROM Pickup</strong><br>${escapeHtml(state.fromLoc.name)}<br>Radius: ${getEffectiveFromRadius()} km`)
      .addTo(state.searchMapLayer);
    bounds.push(circle.getBounds());
  }

  if (state.toLoc) {
    const rMeters = getEffectiveToRadius() * 1000;
    const circle = L.circle([state.toLoc.lat, state.toLoc.lng], {
      radius: rMeters,
      color: "#E86A00",
      weight: 2,
      fillColor: "#F59E0B",
      fillOpacity: 0.15
    }).addTo(state.searchMapLayer);
    L.marker([state.toLoc.lat, state.toLoc.lng], {
      icon: makeMarkerIcon(L, "gc-marker-to", "T")
    })
      .bindPopup(`<strong>TO Destination</strong><br>${escapeHtml(state.toLoc.name)}<br>Radius: ${getEffectiveToRadius()} km`)
      .addTo(state.searchMapLayer);
    bounds.push(circle.getBounds());
  }

  const pts = [];
  for (const v of state.filteredVehicles) {
    const lat = Number(v.currentLat);
    const lng = Number(v.currentLng);
    if (!Number.isFinite(lat) || !Number.isFinite(lng)) continue;
    const fresh = pingFreshness(v.locationUpdatedAtMs);
    const cls = fresh.level === "live" ? "gc-marker-live" : fresh.level === "warm" ? "gc-marker-warm" : "gc-marker-stale";
    const { telUrl, waUrl } = buildDirectContactUrls(v);

    const popupHtml = `
      <div style="min-width:190px;font-family:Inter,sans-serif;">
        <div style="font-weight:700;color:#0F2942;font-size:13.5px;">${escapeHtml(v.title)}</div>
        <div style="font-size:11.5px;color:#475569;margin:2px 0;">${escapeHtml(v.vehicleNumber)} · ${escapeHtml(formatCapacity(v.capacityKg))}</div>
        <div style="font-weight:800;color:#E86A00;margin-bottom:4px;">${escapeHtml(formatPricePerKm(v.pricePerKm))}</div>
        <div style="font-size:11px;color:${fresh.color};font-weight:600;margin-bottom:7px;">${escapeHtml(fresh.label)} · ${escapeHtml(locationSourceLabel(v.locationSource))}</div>
        <div style="display:flex;gap:5px;">
          <a href="${escapeHtml(telUrl)}" style="flex:1;text-align:center;background:#E86A00;color:#fff;padding:4px 6px;border-radius:6px;font-size:11px;font-weight:700;text-decoration:none;">Call</a>
          <a href="${escapeHtml(waUrl)}" target="_blank" rel="noopener" style="flex:1;text-align:center;background:#16A34A;color:#fff;padding:4px 6px;border-radius:6px;font-size:11px;font-weight:700;text-decoration:none;">WhatsApp</a>
          <button type="button" data-popup-detail="${escapeHtml(v.vehicleId)}" style="flex:1;background:#0F2942;color:#fff;border:0;padding:4px 6px;border-radius:6px;font-size:11px;font-weight:700;cursor:pointer;">View</button>
        </div>
      </div>
    `;

    const marker = L.marker([lat, lng], {
      icon: makeMarkerIcon(L, cls, "T")
    })
      .bindPopup(popupHtml)
      .addTo(state.searchMapLayer);

    marker.on("click", () => {
      highlightVehicle(v.vehicleId, false);
      const card = document.querySelector(`.v-card[data-vid="${CSS.escape(v.vehicleId)}"]`);
      if (card) card.scrollIntoView({ behavior: "smooth", block: "nearest" });
    });

    marker.on("popupopen", (pe) => {
      const btn = pe.popup.getElement()?.querySelector("[data-popup-detail]");
      if (btn) btn.addEventListener("click", () => openVehicleDetailModal(v.vehicleId));
    });

    state.searchMapMarkers.set(v.vehicleId, marker);
    pts.push([lat, lng]);
  }

  if (bounds.length) {
    let combined = bounds[0];
    for (let i = 1; i < bounds.length; i++) combined = combined.extend(bounds[i]);
    if (pts.length) pts.forEach((p) => combined.extend(p));
    map.fitBounds(combined.pad(0.18), { maxZoom: 14 });
  } else if (pts.length) {
    map.fitBounds(L.latLngBounds(pts).pad(0.22), { maxZoom: 12 });
  }
}

// ==================== SEARCH CONTROLS ====================

function setFromLocation(loc) {
  state.fromLoc = loc;
  $("search-from-input").value = loc ? loc.name : "";
  $("from-coords-label").textContent = loc ? `${loc.lat.toFixed(3)}, ${loc.lng.toFixed(3)}` : "Select city, hub, GPS, or map pin";
  $("from-clear-btn").classList.toggle("hidden", !loc);
  applySearchFiltersAndRender();
}

function setToLocation(loc) {
  state.toLoc = loc;
  $("search-to-input").value = loc ? loc.name : "";
  $("to-coords-label").textContent = loc ? `${loc.lat.toFixed(3)}, ${loc.lng.toFixed(3)}` : "Match vehicles heading near here";
  $("to-clear-btn").classList.toggle("hidden", !loc);
  applySearchFiltersAndRender();
}

function setRadius(target, value) {
  const isFrom = target === "from";
  const isCustom = value === "custom";
  if (isFrom) {
    state.fromCustomMode = isCustom;
    if (!isCustom) state.fromRadiusKm = Number(value);
    $("from-custom-km").classList.toggle("hidden", !isCustom);
    $("from-custom-suffix").classList.toggle("hidden", !isCustom);
  } else {
    state.toCustomMode = isCustom;
    if (!isCustom) state.toRadiusKm = Number(value);
    $("to-custom-km").classList.toggle("hidden", !isCustom);
    $("to-custom-suffix").classList.toggle("hidden", !isCustom);
  }

  document.querySelectorAll(`[data-radius-target="${target}"]`).forEach((btn) => {
    const active = btn.dataset.radius === String(value);
    btn.classList.toggle(isFrom ? "active-from" : "active-to", active);
  });
  applySearchFiltersAndRender();
}

function clearSearchFiltersToAllIndia() {
  state.fromLoc = null;
  state.toLoc = null;
  state.filterType = "";
  state.filterMinCapacity = 0;
  state.filterMaxPrice = 0;
  state.includeOpenRoute = false;
  $("search-from-input").value = "";
  $("search-to-input").value = "";
  $("from-coords-label").textContent = "Select city, hub, GPS, or map pin";
  $("to-coords-label").textContent = "Match vehicles heading near here";
  $("from-clear-btn").classList.add("hidden");
  $("to-clear-btn").classList.add("hidden");
  $("filter-vehicle-type").value = "";
  $("filter-min-capacity").value = "";
  $("filter-max-price").value = "";
  $("filter-open-route").checked = false;
  applySearchFiltersAndRender();
}

function setMobileSearchView(view) {
  state.mobileSearchView = view;
  $("search-split-view").dataset.mobileView = view;
  document.querySelectorAll("[data-mobile-view]").forEach((b) => {
    if (b.tagName === "BUTTON") b.classList.toggle("active", b.dataset.mobileView === view);
  });
  if (view === "map" && state.searchMap) {
    setTimeout(() => state.searchMap.invalidateSize(), 120);
  }
}

// ==================== VEHICLE DETAIL MODAL ====================

async function openVehicleDetailModal(vid) {
  const v =
    state.filteredVehicles.find((x) => x.vehicleId === vid) ||
    state.allAvailableVehicles.find((x) => x.vehicleId === vid) ||
    state.ownerVehicles.find((x) => x.vehicleId === vid);
  if (!v) return;

  const modal = $("vehicle-modal");
  const body = $("vm-body");
  const fresh = pingFreshness(v.locationUpdatedAtMs);
  const { phone, telUrl, waUrl, mapsUrl } = buildDirectContactUrls(v);
  const resolvedDests = (v.resolvedDests || v.desiredDestinations || []).map(resolveDestination).filter(Boolean);

  $("vm-title").textContent = v.title;
  $("vm-subtitle").textContent = `${v.vehicleNumber} · ${vehicleTypeLabel(v.vehicleType)} · ${bodyTypeLabel(v.bodyType)}`;

  const destChips = resolvedDests.length
    ? resolvedDests.map((d) => `<span class="dest-chip">${escapeHtml(d.name)}</span>`).join("")
    : `<span class="dest-chip dest-chip-open">Open Route — Accepts any destination</span>`;

  body.innerHTML = `
    <div>
      <div class="modal-gallery" id="vm-gallery-stage">
        ${vehicleSilhouetteSvg(v.vehicleType, v.bodyType)}
      </div>
      <div class="gallery-thumbs" id="vm-gallery-thumbs"></div>
    </div>

    <div style="display:flex;flex-wrap:wrap;gap:7px;align-items:center;">
      <span class="badge ${v.isAvailable ? "badge-emerald" : "badge-slate"}">${v.isAvailable ? "Available Now" : "Currently Offline"}</span>
      <span class="badge" style="background:${fresh.bg};color:${fresh.color};border:1px solid ${fresh.color}33;">
        <span class="dot dot-${fresh.level}"></span>
        ${escapeHtml(fresh.label)} · ${escapeHtml(locationSourceLabel(v.locationSource))}
      </span>
      ${v.pickupDistKm != null ? `<span class="badge badge-blue tabular">Pickup: ${escapeHtml(formatDistance(v.pickupDistKm))} away</span>` : ""}
      ${v.destDistKm != null ? `<span class="badge badge-amber tabular">To ${escapeHtml(v.matchedDestName)}: ${escapeHtml(formatDistance(v.destDistKm))}</span>` : ""}
    </div>

    <div class="specs-grid">
      <div class="spec-box">
        <small>Rate</small>
        <strong style="color:#E86A00;">${escapeHtml(formatPricePerKm(v.pricePerKm))}</strong>
      </div>
      <div class="spec-box">
        <small>Carrying Capacity</small>
        <strong>${escapeHtml(formatCapacity(v.capacityKg))}</strong>
      </div>
      <div class="spec-box">
        <small>Current Location</small>
        <strong>${escapeHtml(v.currentCity || "India")}</strong>
      </div>
    </div>

    <div>
      <div style="font-size:12px;font-weight:700;color:#64748B;text-transform:uppercase;margin-bottom:5px;">Pickup Address / Hub</div>
      <div style="font-size:13.5px;color:#0F172A;">${escapeHtml(v.currentAddress || v.currentArea || v.currentCity || "—")}</div>
    </div>

    <div>
      <div style="font-size:12px;font-weight:700;color:#64748B;text-transform:uppercase;margin-bottom:6px;">Desired Destinations</div>
      <div class="v-dest-row">${destChips}</div>
    </div>

    ${v.notes ? `<div><div style="font-size:12px;font-weight:700;color:#64748B;text-transform:uppercase;margin-bottom:4px;">Owner Notes</div><p style="font-size:13.5px;color:#334155;">${escapeHtml(v.notes)}</p></div>` : ""}

    <div class="owner-contact-box">
      <div style="display:flex;align-items:center;justify-content:space-between;gap:10px;flex-wrap:wrap;">
        <div>
          <div style="font-size:11px;font-weight:700;color:#475569;text-transform:uppercase;">Direct Vehicle Owner Contact</div>
          <div style="font-size:16px;font-weight:800;color:#0F2942;">${escapeHtml(v.ownerName || "Vehicle Owner")}</div>
          <div class="tabular" style="font-size:13.5px;color:#334155;font-weight:600;">+91 ${escapeHtml(phone || v.ownerPhone)}</div>
        </div>
        <span class="badge badge-navy">No Booking / Zero Fee</span>
      </div>
      <div class="contact-actions-grid">
        <a href="${escapeHtml(telUrl)}" class="btn btn-primary btn-sm">Call Owner</a>
        <a href="${escapeHtml(waUrl)}" target="_blank" rel="noopener" class="btn btn-whatsapp btn-sm">WhatsApp</a>
        <a href="${escapeHtml(mapsUrl)}" target="_blank" rel="noopener" class="btn btn-navy btn-sm">Open in Google Maps</a>
      </div>
    </div>
  `;

  modal.classList.remove("hidden");

  // Lazy-load carousel photos
  const photoIds = Array.isArray(v.photoIds) ? v.photoIds.filter(Boolean) : [];
  if (photoIds.length) {
    const urls = (await Promise.all(photoIds.map((id) => loadVehicleImageUrl(id)))).filter(Boolean);
    if (!modal.classList.contains("hidden") && urls.length) {
      let idx = 0;
      const stage = $("vm-gallery-stage");
      const thumbs = $("vm-gallery-thumbs");
      function renderSlide() {
        stage.innerHTML =
          `<img src="${urls[idx]}" alt="${escapeHtml(v.title)} photo ${idx + 1}" />` +
          (urls.length > 1
            ? `<button type="button" class="gallery-arrow gallery-prev" aria-label="Previous photo">‹</button>
               <button type="button" class="gallery-arrow gallery-next" aria-label="Next photo">›</button>`
            : "");
        stage.querySelector(".gallery-prev")?.addEventListener("click", () => {
          idx = (idx - 1 + urls.length) % urls.length;
          renderSlide();
        });
        stage.querySelector(".gallery-next")?.addEventListener("click", () => {
          idx = (idx + 1) % urls.length;
          renderSlide();
        });
        thumbs.innerHTML = urls.length > 1
          ? urls.map((u, i) => `<button type="button" class="gallery-thumb ${i === idx ? "active" : ""}" data-gi="${i}"><img src="${u}" alt="Thumbnail ${i + 1}" /></button>`).join("")
          : "";
        thumbs.querySelectorAll(".gallery-thumb").forEach((b) => {
          b.addEventListener("click", () => {
            idx = Number(b.dataset.gi);
            renderSlide();
          });
        });
      }
      renderSlide();
    }
  }
}

// ==================== OWNER FLEET: 15-MIN AUTO LOCATION SHARE ====================

function setAutoShareState(enabled, persist = true) {
  state.autoShareEnabled = Boolean(enabled);
  const toggle = $("autoshare-toggle");
  if (toggle) toggle.checked = state.autoShareEnabled;

  clearInterval(state.autoShareTimerId);
  clearInterval(state.autoShareTickId);
  state.autoShareTimerId = null;
  state.autoShareTickId = null;

  const badge = $("autoshare-status-badge");
  const dot = $("autoshare-dot");
  const text = $("autoshare-status-text");
  const cd = $("autoshare-countdown");

  if (state.autoShareEnabled) {
    state.autoShareNextAtMs = Date.now() + AUTO_SHARE_INTERVAL_MS;
    badge.className = "badge badge-emerald";
    dot.className = "dot dot-live";
    text.textContent = "Auto-Share Active (15 min)";
    updateAutoShareCountdown();
    state.autoShareTickId = setInterval(updateAutoShareCountdown, 1000);
    state.autoShareTimerId = setInterval(() => {
      state.autoShareNextAtMs = Date.now() + AUTO_SHARE_INTERVAL_MS;
      executeLocationPing("BACKGROUND_15M", true);
    }, AUTO_SHARE_INTERVAL_MS);
  } else {
    badge.className = "badge badge-slate";
    dot.className = "dot dot-stale";
    text.textContent = "Auto-Share Paused";
    cd.textContent = "Next ping: OFF";
  }

  if (persist && state.profile?.uid) {
    localStorage.setItem(`gc_autoshare_${state.profile.uid}`, state.autoShareEnabled ? "1" : "0");
    updateDoc(doc(db, "users", state.profile.uid), {
      autoShareLocation: state.autoShareEnabled,
      updatedAtMs: Date.now()
    }).catch(() => {});
  }
}

function updateAutoShareCountdown() {
  const cd = $("autoshare-countdown");
  if (!cd || !state.autoShareEnabled) return;
  const remSec = Math.max(0, Math.round((state.autoShareNextAtMs - Date.now()) / 1000));
  const mm = String(Math.floor(remSec / 60)).padStart(2, "0");
  const ss = String(remSec % 60).padStart(2, "0");
  cd.textContent = `Next ping: ${mm}:${ss}`;
}

function getBrowserPosition() {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) {
      reject(new Error("Geolocation API is not supported by this browser."));
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => resolve({
        lat: pos.coords.latitude,
        lng: pos.coords.longitude,
        accuracyMeters: Math.round(pos.coords.accuracy || 25)
      }),
      (err) => reject(err),
      { enableHighAccuracy: true, timeout: 10000, maximumAge: 60000 }
    );
  });
}

async function executeLocationPing(source = "GPS", silentIfNoVehicles = false, manualOverride = null) {
  if (!state.user || state.profile?.role !== "ROLE_OWNER") return;
  const availVehicles = state.ownerVehicles.filter((v) => v.isAvailable === true);
  if (!availVehicles.length) {
    if (!silentIfNoVehicles) showToast("No available vehicles to update. Add or enable a vehicle first.", "info");
    return;
  }

  let coords = null;
  if (manualOverride) {
    coords = { ...manualOverride, accuracyMeters: 25 };
  } else {
    try {
      coords = await getBrowserPosition();
    } catch (err) {
      $("manual-ping-panel").classList.remove("hidden");
      showToast("GPS unavailable or denied. Use Manual Location Fallback below.", "error");
      return;
    }
  }

  const rev = manualOverride?.city
    ? { name: manualOverride.name, city: manualOverride.city, address: manualOverride.address, lat: coords.lat, lng: coords.lng }
    : await reverseGeocode(coords.lat, coords.lng);

  await pushLocationToVehicles(availVehicles, rev, source, coords.accuracyMeters || 25);
}

async function pushLocationToVehicles(vehicles, loc, source, accuracyMeters = 25) {
  const now = Date.now();
  try {
    await Promise.all(
      vehicles.map(async (v) => {
        await updateDoc(doc(db, "vehicles", v.vehicleId), {
          currentLat: Number(loc.lat),
          currentLng: Number(loc.lng),
          currentCity: loc.city || v.currentCity || "India",
          currentAddress: loc.address || loc.name || v.currentAddress || "",
          currentArea: loc.name || loc.address || v.currentArea || "",
          locationSource: source,
          locationUpdatedAtMs: now,
          updatedAtMs: now
        });
        const pingId = `ping_${state.user.uid.slice(0, 6)}_${now}_${Math.floor(Math.random() * 10000)}`;
        await setDoc(doc(db, "location_pings", pingId), {
          pingId,
          vehicleId: v.vehicleId,
          ownerUid: state.user.uid,
          lat: Number(loc.lat),
          lng: Number(loc.lng),
          city: loc.city || "",
          address: loc.address || loc.name || "",
          area: loc.name || "",
          source,
          accuracyMeters: Number(accuracyMeters || 25),
          createdAtMs: now
        });
      })
    );
    state.lastPingSentAtMs = now;
    $("autoshare-last-sent").textContent = `Last ping: ${timeAgo(now)} (${loc.city || loc.name} · ${locationSourceLabel(source)})`;
    showToast(`Updated location for ${vehicles.length} vehicle${vehicles.length > 1 ? "s" : ""} → ${loc.city || loc.name}.`, "success");
    await Promise.all([loadOwnerVehicles(), loadOwnerPings(), refreshSystemStatusFromFleet()]);
  } catch (err) {
    showToast(`Location update failed: ${friendlyFirebaseError(err)}`, "error");
  }
}

// ==================== OWNER FLEET: FORM, MAP & PHOTO COMPRESSOR ====================

async function ensureOwnerMap() {
  if (state.ownerMap) return state.ownerMap;
  const L = await waitForLeaflet();
  if (!L) return null;
  const map = L.map("owner-picker-map").setView([19.076, 72.8777], 6);
  L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
    maxZoom: 18,
    attribution: "&copy; OpenStreetMap"
  }).addTo(map);
  map.on("click", async (ev) => {
    const { lat, lng } = ev.latlng;
    const rev = await reverseGeocode(lat, lng);
    if (state.ownerMapMode === "dest") {
      addFormDestination(rev);
      showToast(`Added destination: ${rev.name}`, "success");
    } else {
      setFormLocation({ ...rev, source: "MANUAL" });
      showToast(`Current location pinned: ${rev.name}`, "success");
    }
  });
  state.ownerMap = map;
  state.ownerMapLayer = L.layerGroup().addTo(map);
  renderOwnerMapPins();
  return map;
}

function setOwnerMapMode(mode) {
  state.ownerMapMode = mode;
  $("vf-loc-map-mode-btn").classList.toggle("btn-navy", mode === "current");
  $("vf-loc-map-mode-btn").classList.toggle("btn-secondary", mode !== "current");
  $("vf-dest-map-mode-btn").classList.toggle("btn-primary", mode === "dest");
  $("vf-dest-map-mode-btn").classList.toggle("btn-secondary", mode !== "dest");
}

function setFormLocation(loc) {
  state.formLocation = loc;
  $("vf-loc-summary").textContent = loc
    ? `${loc.name} (${loc.lat.toFixed(4)}, ${loc.lng.toFixed(4)})`
    : "No location chosen yet";
  if (loc) $("vf-loc-search").value = loc.name;
  renderOwnerMapPins();
}

function addFormDestination(loc) {
  if (state.formDestinations.length >= 10) {
    showToast("Maximum 10 desired destinations allowed.", "error");
    return;
  }
  const clean = {
    name: loc.name || loc.city,
    city: loc.city || loc.name,
    address: loc.address || loc.name,
    lat: Number(loc.lat),
    lng: Number(loc.lng)
  };
  if (state.formDestinations.some((d) => d.name.toLowerCase() === clean.name.toLowerCase())) {
    showToast(`${clean.name} is already added.`, "info");
    return;
  }
  state.formDestinations.push(clean);
  $("vf-dest-search").value = "";
  renderFormDestinations();
  renderOwnerMapPins();
}

function renderFormDestinations() {
  $("vf-dest-count").textContent = `${state.formDestinations.length} / 10`;
  $("vf-dest-chips").innerHTML = state.formDestinations
    .map(
      (d, idx) => `
      <span class="chip-removable">
        ${escapeHtml(d.name)}
        <button type="button" data-remove-dest="${idx}" aria-label="Remove ${escapeHtml(d.name)}">×</button>
      </span>
    `
    )
    .join("");
  $("vf-dest-chips").querySelectorAll("[data-remove-dest]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.formDestinations.splice(Number(btn.dataset.removeDest), 1);
      renderFormDestinations();
      renderOwnerMapPins();
    });
  });
}

function renderOwnerMapPins() {
  const map = state.ownerMap;
  const L = window.L;
  if (!map || !L || !state.ownerMapLayer) return;
  state.ownerMapLayer.clearLayers();
  const pts = [];
  if (state.formLocation) {
    L.marker([state.formLocation.lat, state.formLocation.lng], {
      icon: makeMarkerIcon(L, "gc-marker-from", "C")
    })
      .bindPopup(`<strong>Current Location</strong><br>${escapeHtml(state.formLocation.name)}`)
      .addTo(state.ownerMapLayer);
    pts.push([state.formLocation.lat, state.formLocation.lng]);
  }
  state.formDestinations.forEach((d, idx) => {
    if (Number.isFinite(d.lat) && Number.isFinite(d.lng)) {
      L.marker([d.lat, d.lng], {
        icon: makeMarkerIcon(L, "gc-marker-to", String(idx + 1))
      })
        .bindPopup(`<strong>Dest ${idx + 1}</strong><br>${escapeHtml(d.name)}`)
        .addTo(state.ownerMapLayer);
      pts.push([d.lat, d.lng]);
    }
  });
  if (pts.length) {
    map.fitBounds(L.latLngBounds(pts).pad(0.35), { maxZoom: 12 });
  }
}

/**
 * Compresses an image File into JPEG targeting <= 320 KB raw (hard cap 550 KB).
 * Returns { imageBase64 (raw, NO data: prefix), sizeBytes, dataUrl }.
 */
async function compressImageToJpeg(file) {
  const dataUrlIn = await new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result);
    reader.onerror = () => reject(new Error("Could not read selected image."));
    reader.readAsDataURL(file);
  });

  const img = await new Promise((resolve, reject) => {
    const el = new Image();
    el.onload = () => resolve(el);
    el.onerror = () => reject(new Error("Unsupported or corrupt image file."));
    el.src = dataUrlIn;
  });

  const maxDims = [1024, 840, 640];
  let best = null;

  for (const maxDim of maxDims) {
    let w = img.naturalWidth || img.width;
    let h = img.naturalHeight || img.height;
    if (Math.max(w, h) > maxDim) {
      const ratio = maxDim / Math.max(w, h);
      w = Math.round(w * ratio);
      h = Math.round(h * ratio);
    }
    const canvas = document.createElement("canvas");
    canvas.width = w;
    canvas.height = h;
    const ctx = canvas.getContext("2d");
    ctx.fillStyle = "#FFFFFF";
    ctx.fillRect(0, 0, w, h);
    ctx.drawImage(img, 0, 0, w, h);

    for (let q = 0.82; q >= 0.38; q -= 0.08) {
      const quality = Number(q.toFixed(2));
      const dataUrl = canvas.toDataURL("image/jpeg", quality);
      const b64 = dataUrl.replace(/^data:image\/jpeg;base64,/, "");
      const sizeBytes = Math.floor((b64.length * 3) / 4) - (b64.endsWith("==") ? 2 : b64.endsWith("=") ? 1 : 0);
      best = { imageBase64: b64, sizeBytes, dataUrl, width: w, height: h };
      if (sizeBytes <= PHOTO_TARGET_MAX_BYTES && b64.length <= PHOTO_HARD_MAX_B64) {
        return best;
      }
    }
  }

  if (!best || best.sizeBytes > PHOTO_HARD_MAX_BYTES || best.imageBase64.length > PHOTO_HARD_MAX_B64) {
    throw new Error("Image is still too large after compression (limit 550 KB). Try a smaller photo.");
  }
  return best;
}

function renderPhotoSlots() {
  const wrap = $("vf-photo-slots");
  wrap.innerHTML = state.formPhotos
    .map((photo, slot) => {
      if (!photo) {
        return `
          <div class="photo-slot">
            <span style="font-size:20px;color:#94A3B8;">+</span>
            <span>Slot ${slot + 1}</span>
            <span style="font-weight:400;font-size:10.5px;">JPEG ≤320 KB</span>
          </div>
        `;
      }
      return `
        <div class="photo-slot filled">
          <img src="${photo.dataUrl}" alt="Vehicle photo slot ${slot + 1}" />
          ${slot === 0 ? `<span class="photo-cover-tag">Cover</span>` : ""}
          <span class="photo-slot-meta">${Math.round(photo.sizeBytes / 1024)} KB</span>
          <button type="button" class="photo-slot-remove" data-remove-photo="${slot}" aria-label="Remove photo ${slot + 1}">×</button>
        </div>
      `;
    })
    .join("");

  wrap.querySelectorAll("[data-remove-photo]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const slot = Number(btn.dataset.removePhoto);
      const removed = state.formPhotos[slot];
      if (removed?.isExisting && removed.imageId) {
        state.deletedImageIds.push(removed.imageId);
      }
      // Compact slots cleanly so slot indices stay 0..n-1
      state.formPhotos.splice(slot, 1);
      state.formPhotos.push(null);
      renderPhotoSlots();
    });
  });
}

async function handlePhotoFilesSelected(fileList) {
  const files = Array.from(fileList || []);
  if (!files.length) return;
  const statusEl = $("vf-photo-status");
  statusEl.classList.remove("hidden");

  for (const file of files) {
    const emptyIdx = state.formPhotos.findIndex((x) => x === null);
    if (emptyIdx === -1) {
      showToast("Maximum 4 photos per vehicle reached.", "info");
      break;
    }
    if (!/^image\/(jpeg|png|webp)$/i.test(file.type)) {
      showToast(`Skipped "${file.name}" — only JPEG, PNG, or WebP supported.`, "error");
      continue;
    }
    statusEl.textContent = `Compressing ${file.name}…`;
    try {
      const compressed = await compressImageToJpeg(file);
      state.formPhotos[emptyIdx] = {
        slot: emptyIdx,
        imageId: null,
        imageBase64: compressed.imageBase64,
        sizeBytes: compressed.sizeBytes,
        dataUrl: compressed.dataUrl,
        isExisting: false,
        dirty: true
      };
      renderPhotoSlots();
      showToast(`Photo ready: ${Math.round(compressed.sizeBytes / 1024)} KB JPEG.`, "success");
    } catch (err) {
      showToast(err.message, "error");
    }
  }

  statusEl.classList.add("hidden");
  $("vf-photo-input").value = "";
}

function resetVehicleForm() {
  state.editingVehicleId = null;
  state.deletedImageIds = [];
  state.formDestinations = [];
  state.formPhotos = [null, null, null, null];
  $("vehicle-form").reset();
  $("vf-id").value = "";
  $("vf-available").checked = true;
  $("vehicle-form-title").textContent = "Add New Commercial Vehicle";
  $("vf-submit-btn").textContent = "Save Vehicle";
  $("vehicle-form-reset-btn").classList.add("hidden");
  setBannerError("vehicle-form-error", "");
  setFormLocation(null);
  renderFormDestinations();
  renderPhotoSlots();
}

async function startEditVehicle(v) {
  state.editingVehicleId = v.vehicleId;
  state.deletedImageIds = [];
  $("vf-id").value = v.vehicleId;
  $("vf-title").value = v.title || "";
  $("vf-number").value = v.vehicleNumber || "";
  $("vf-type").value = v.vehicleType || "MINI_TRUCK";
  $("vf-body").value = v.bodyType || "OPEN";
  $("vf-capacity").value = v.capacityKg || "";
  $("vf-price").value = v.pricePerKm || "";
  $("vf-notes").value = v.notes || "";
  $("vf-available").checked = Boolean(v.isAvailable);

  setFormLocation({
    name: v.currentAddress || v.currentArea || v.currentCity || "Pinned Location",
    city: v.currentCity || "India",
    address: v.currentAddress || v.currentArea || v.currentCity || "",
    lat: Number(v.currentLat),
    lng: Number(v.currentLng),
    source: v.locationSource || "MANUAL"
  });

  state.formDestinations = (v.desiredDestinations || []).map(resolveDestination).filter(Boolean).map((d) => ({
    name: d.name,
    city: d.city,
    address: d.address,
    lat: d.lat,
    lng: d.lng
  }));
  renderFormDestinations();

  // Load existing photos into slots
  state.formPhotos = [null, null, null, null];
  const ids = Array.isArray(v.photoIds) ? v.photoIds.slice(0, 4) : [];
  renderPhotoSlots();
  if (ids.length) {
    const loaded = await Promise.all(ids.map((id) => fetchVehicleImageDoc(id).catch(() => null)));
    loaded.forEach((docObj, i) => {
      if (docObj && i < 4) {
        state.formPhotos[i] = {
          ...docObj,
          slot: i,
          isExisting: true,
          dirty: false
        };
      }
    });
    renderPhotoSlots();
  }

  $("vehicle-form-title").textContent = `Edit Vehicle: ${v.vehicleNumber}`;
  $("vf-submit-btn").textContent = "Update Vehicle";
  $("vehicle-form-reset-btn").classList.remove("hidden");
  $("vehicle-form-card").scrollIntoView({ behavior: "smooth", block: "start" });
}

async function handleVehicleFormSubmit(e) {
  e.preventDefault();
  setBannerError("vehicle-form-error", "");
  if (!state.user || state.profile?.role !== "ROLE_OWNER") return;

  const title = $("vf-title").value.trim();
  const vehicleNumber = $("vf-number").value.trim().toUpperCase();
  const vehicleType = $("vf-type").value;
  const bodyType = $("vf-body").value;
  const capacityKg = Number($("vf-capacity").value);
  const pricePerKm = Number($("vf-price").value);
  const isAvailable = $("vf-available").checked;
  const notes = $("vf-notes").value.trim();

  if (title.length < 2 || title.length > 100) {
    setBannerError("vehicle-form-error", "Vehicle title must be 2–100 characters.");
    return;
  }
  if (vehicleNumber.length < 4 || vehicleNumber.length > 20) {
    setBannerError("vehicle-form-error", "Registration number must be 4–20 characters.");
    return;
  }
  if (!Number.isFinite(capacityKg) || capacityKg <= 0) {
    setBannerError("vehicle-form-error", "Enter a valid carrying capacity (> 0 kg).");
    return;
  }
  if (!Number.isFinite(pricePerKm) || pricePerKm <= 0) {
    setBannerError("vehicle-form-error", "Enter a valid rate (> ₹0/km).");
    return;
  }
  if (!state.formLocation) {
    setBannerError("vehicle-form-error", "Select or pin the vehicle's current location.");
    return;
  }

  const ownerNorm = normalizeIndianPhone(state.profile.phone);
  if (!ownerNorm.valid) {
    setBannerError("vehicle-form-error", "Your owner profile needs a valid 10-digit Indian mobile number.");
    return;
  }

  const now = Date.now();
  const isEdit = Boolean(state.editingVehicleId);
  const vehicleId = isEdit
    ? state.editingVehicleId
    : `veh_${state.user.uid.slice(0, 6)}_${now}`;

  const submitBtn = $("vf-submit-btn");
  submitBtn.disabled = true;
  submitBtn.textContent = isEdit ? "Updating…" : "Saving…";

  try {
    // 1. Delete removed image docs first
    if (state.deletedImageIds.length) {
      await Promise.all(
        state.deletedImageIds.map((id) => {
          state.imageCache.delete(id);
          return deleteDoc(doc(db, "vehicle_images", id)).catch(() => {});
        })
      );
    }

    // 2. Upload/sync photo slots 0..3 using deterministic ${vehicleId}__${slot} IDs
    const activePhotos = state.formPhotos.filter(Boolean).slice(0, 4);
    const photoIds = [];
    for (let slot = 0; slot < activePhotos.length; slot++) {
      const p = activePhotos[slot];
      const imageId = `${vehicleId}__${slot}`;
      photoIds.push(imageId);

      // Re-write if new, dirty, or compacted into a different slot
      if (p.dirty || p.imageId !== imageId) {
        const cleanB64 = String(p.imageBase64 || "").replace(/^data:image\/[a-z+]+;base64,/i, "");
        await setDoc(doc(db, "vehicle_images", imageId), {
          imageId,
          vehicleId,
          ownerUid: state.user.uid,
          slot,
          mimeType: "image/jpeg",
          sizeBytes: Math.round(p.sizeBytes),
          imageBase64: cleanB64,
          updatedAtMs: now
        });
        state.imageCache.set(imageId, `data:image/jpeg;base64,${cleanB64}`);
        if (p.isExisting && p.imageId && p.imageId !== imageId) {
          state.imageCache.delete(p.imageId);
          await deleteDoc(doc(db, "vehicle_images", p.imageId)).catch(() => {});
        }
      }
    }

    // Clean any orphaned slot docs > activePhotos.length - 1 during edit
    if (isEdit) {
      for (let s = activePhotos.length; s < 4; s++) {
        const staleId = `${vehicleId}__${s}`;
        if (state.deletedImageIds.includes(staleId)) continue;
        await deleteDoc(doc(db, "vehicle_images", staleId)).catch(() => {});
      }
    }

    // 3. Build Firestore vehicle document matching rules strictly
    const existing = isEdit ? state.ownerVehicles.find((x) => x.vehicleId === vehicleId) : null;
    const payload = {
      vehicleId,
      ownerUid: state.user.uid,
      ownerName: state.profile.fullName,
      ownerPhone: ownerNorm.phone,
      title,
      vehicleNumber,
      vehicleType,
      bodyType,
      capacityKg,
      pricePerKm,
      isAvailable,
      notes,
      currentLat: Number(state.formLocation.lat),
      currentLng: Number(state.formLocation.lng),
      currentAddress: state.formLocation.address || state.formLocation.name || state.formLocation.city || "",
      currentArea: state.formLocation.name || state.formLocation.city || "",
      currentCity: state.formLocation.city || "India",
      locationSource: state.formLocation.source || "MANUAL",
      locationUpdatedAtMs: now,
      desiredDestinations: state.formDestinations.slice(0, 10).map((d) => ({
        label: d.label || d.name || d.city || "",
        name: d.name || d.label || d.city || "",
        city: d.city || d.name || d.label || "",
        address: d.address || d.label || d.name || d.city || "",
        lat: Number(d.lat),
        lng: Number(d.lng),
      })),
      photoIds,
      coverImageId: photoIds[0] || "",
      createdAtMs: Number(existing?.createdAtMs || now),
      updatedAtMs: now
    };

    await setDoc(doc(db, "vehicles", vehicleId), payload);

    // 4. Append initial location ping
    const pingId = `ping_${state.user.uid.slice(0, 6)}_${now}_${Math.floor(Math.random() * 10000)}`;
    await setDoc(doc(db, "location_pings", pingId), {
      pingId,
      vehicleId,
      ownerUid: state.user.uid,
      lat: payload.currentLat,
      lng: payload.currentLng,
      city: payload.currentCity,
      address: payload.currentAddress,
      area: payload.currentArea,
      source: payload.locationSource,
      accuracyMeters: 20,
      createdAtMs: now
    });

    showToast(isEdit ? "Vehicle updated successfully!" : "Vehicle published to GaadiChahiye!", "success");
    resetVehicleForm();
    await Promise.all([loadOwnerVehicles(), loadOwnerPings(), refreshSystemStatusFromFleet()]);
  } catch (err) {
    setBannerError("vehicle-form-error", friendlyFirebaseError(err));
  } finally {
    submitBtn.disabled = false;
    submitBtn.textContent = state.editingVehicleId ? "Update Vehicle" : "Save Vehicle";
  }
}

// ==================== OWNER FLEET: LIST, TOGGLE, DELETE & PINGS ====================

async function loadOwnerVehicles() {
  if (!state.user) return;
  try {
    let snap;
    try {
      snap = await getDocs(
        query(
          collection(db, "vehicles"),
          where("ownerUid", "==", state.user.uid),
          orderBy("updatedAtMs", "desc")
        )
      );
    } catch {
      snap = await getDocs(query(collection(db, "vehicles"), where("ownerUid", "==", state.user.uid)));
    }
    const list = [];
    snap.forEach((d) => {
      const v = d.data();
      list.push({
        ...v,
        vehicleId: v.vehicleId || d.id,
        photoIds: Array.isArray(v.photoIds) ? v.photoIds : [],
        desiredDestinations: Array.isArray(v.desiredDestinations) ? v.desiredDestinations : []
      });
    });
    list.sort((a, b) => Number(b.updatedAtMs || 0) - Number(a.updatedAtMs || 0));
    state.ownerVehicles = list;
    renderOwnerVehicles();
  } catch (err) {
    showToast(`Failed loading fleet: ${friendlyFirebaseError(err)}`, "error");
  }
}

function renderOwnerVehicles() {
  const wrap = $("owner-vehicles-list");
  const list = state.ownerVehicles;
  $("owner-vehicles-count").textContent = `${list.length} vehicle${list.length === 1 ? "" : "s"} in your fleet (${list.filter((x) => x.isAvailable).length} available)`;

  if (!list.length) {
    wrap.innerHTML = `<div class="empty-state" style="grid-column:1 / -1;"><h3>No vehicles listed yet</h3><p>Use the form above to add your first commercial vehicle with route destinations and photos.</p></div>`;
    return;
  }

  wrap.innerHTML = list.map((v) => {
    const fresh = pingFreshness(v.locationUpdatedAtMs);
    const destNames = v.desiredDestinations.map(resolveDestination).filter(Boolean).map((d) => d.name);
    const coverId = v.coverImageId || v.photoIds[0] || "";
    const cached = coverId ? state.imageCache.get(coverId) : null;
    const thumbHtml = cached ? `<img src="${cached}" alt="${escapeHtml(v.title)}" />` : vehicleSilhouetteSvg(v.vehicleType, v.bodyType);

    return `
      <div class="ov-card">
        <div class="v-card-top">
          <div class="v-thumb" data-cover-id="${escapeHtml(coverId)}">
            ${thumbHtml}
            ${v.photoIds.length ? `<span class="v-thumb-count">${v.photoIds.length}</span>` : ""}
          </div>
          <div class="v-info">
            <div class="v-head-row">
              <div class="v-title">${escapeHtml(v.title)}</div>
              <div class="v-price">${escapeHtml(formatPricePerKm(v.pricePerKm))}</div>
            </div>
            <span class="v-plate">${escapeHtml(v.vehicleNumber)}</span>
            <div class="v-pills">
              <span class="badge ${v.isAvailable ? "badge-emerald" : "badge-slate"}">${v.isAvailable ? "Available" : "Offline"}</span>
              <span class="badge badge-amber tabular">${escapeHtml(formatCapacity(v.capacityKg))}</span>
            </div>
          </div>
        </div>

        <div style="font-size:12px;color:#475569;display:flex;justify-content:space-between;gap:8px;flex-wrap:wrap;">
          <span><strong>${escapeHtml(v.currentCity || "India")}</strong> · ${escapeHtml(fresh.label)} (${escapeHtml(locationSourceLabel(v.locationSource))})</span>
          <span class="badge" style="background:${fresh.bg};color:${fresh.color};"><span class="dot dot-${fresh.level}"></span>${fresh.level === "live" ? "Live" : "Stale"}</span>
        </div>

        <div class="v-dest-row">
          ${destNames.length ? destNames.slice(0, 4).map((n) => `<span class="dest-chip">${escapeHtml(n)}</span>`).join("") : `<span class="dest-chip dest-chip-open">Open Route</span>`}
        </div>

        <div class="ov-actions">
          <button type="button" class="btn btn-sm ${v.isAvailable ? "btn-secondary" : "btn-emerald"}" data-ov-toggle="${escapeHtml(v.vehicleId)}">
            ${v.isAvailable ? "Mark Offline" : "Mark Available"}
          </button>
          <button type="button" class="btn btn-secondary btn-sm" data-ov-ping="${escapeHtml(v.vehicleId)}">Update Loc</button>
          <button type="button" class="btn btn-secondary btn-sm" data-ov-edit="${escapeHtml(v.vehicleId)}">Edit</button>
          <button type="button" class="btn btn-danger btn-sm" data-ov-delete="${escapeHtml(v.vehicleId)}">Delete</button>
        </div>
      </div>
    `;
  }).join("");

  wrap.querySelectorAll("[data-ov-toggle]").forEach((b) => {
    b.addEventListener("click", async () => {
      const v = state.ownerVehicles.find((x) => x.vehicleId === b.dataset.ovToggle);
      if (!v) return;
      try {
        await updateDoc(doc(db, "vehicles", v.vehicleId), {
          isAvailable: !v.isAvailable,
          updatedAtMs: Date.now()
        });
        showToast(`${v.vehicleNumber} marked ${!v.isAvailable ? "Available" : "Offline"}.`, "success");
        await Promise.all([loadOwnerVehicles(), refreshSystemStatusFromFleet()]);
      } catch (err) {
        showToast(friendlyFirebaseError(err), "error");
      }
    });
  });

  wrap.querySelectorAll("[data-ov-ping]").forEach((b) => {
    b.addEventListener("click", async () => {
      const v = state.ownerVehicles.find((x) => x.vehicleId === b.dataset.ovPing);
      if (!v) return;
      try {
        const coords = await getBrowserPosition();
        const rev = await reverseGeocode(coords.lat, coords.lng);
        await pushLocationToVehicles([v], rev, "GPS", coords.accuracyMeters);
      } catch {
        showToast("GPS denied. Open Manual Location Fallback above or Edit Vehicle.", "error");
      }
    });
  });

  wrap.querySelectorAll("[data-ov-edit]").forEach((b) => {
    b.addEventListener("click", () => {
      const v = state.ownerVehicles.find((x) => x.vehicleId === b.dataset.ovEdit);
      if (v) startEditVehicle(v);
    });
  });

  wrap.querySelectorAll("[data-ov-delete]").forEach((b) => {
    b.addEventListener("click", () => {
      const v = state.ownerVehicles.find((x) => x.vehicleId === b.dataset.ovDelete);
      if (!v) return;
      openConfirmModal(
        `Delete "${v.title}" (${v.vehicleNumber})? This permanently removes the vehicle listing and its uploaded photos.`,
        async () => {
          try {
            const photoIds = Array.isArray(v.photoIds) ? v.photoIds : [];
            await Promise.all(
              photoIds.map((id) => {
                state.imageCache.delete(id);
                return deleteDoc(doc(db, "vehicle_images", id)).catch(() => {});
              })
            );
            // Also clean deterministic slots 0..3 defensively
            await Promise.all([0, 1, 2, 3].map((s) => deleteDoc(doc(db, "vehicle_images", `${v.vehicleId}__${s}`)).catch(() => {})));
            await deleteDoc(doc(db, "vehicles", v.vehicleId));
            showToast(`Deleted ${v.vehicleNumber}.`, "success");
            await Promise.all([loadOwnerVehicles(), refreshSystemStatusFromFleet()]);
          } catch (err) {
            showToast(friendlyFirebaseError(err), "error");
          }
        }
      );
    });
  });

  lazyLoadCardThumbnails(wrap);
}

async function loadOwnerPings() {
  if (!state.user) return;
  try {
    let snap;
    try {
      snap = await getDocs(
        query(
          collection(db, "location_pings"),
          where("ownerUid", "==", state.user.uid),
          orderBy("createdAtMs", "desc"),
          limit(15)
        )
      );
    } catch {
      snap = await getDocs(
        query(collection(db, "location_pings"), where("ownerUid", "==", state.user.uid), limit(50))
      );
    }
    const rows = [];
    snap.forEach((d) => rows.push(d.data()));
    rows.sort((a, b) => Number(b.createdAtMs || 0) - Number(a.createdAtMs || 0));
    state.ownerPings = rows.slice(0, 15);
    renderOwnerPings();
  } catch (err) {
    console.warn("Could not load pings:", err);
  }
}

function renderOwnerPings() {
  const tbody = $("owner-pings-tbody");
  if (!state.ownerPings.length) {
    tbody.innerHTML = `<tr><td colspan="5" style="color:#64748B;">No location pings recorded yet.</td></tr>`;
    return;
  }
  const byId = new Map(state.ownerVehicles.map((v) => [v.vehicleId, v]));
  tbody.innerHTML = state.ownerPings.map((p) => {
    const v = byId.get(p.vehicleId);
    const vLabel = v ? `${v.vehicleNumber} (${v.title})` : p.vehicleId;
    return `
      <tr>
        <td class="tabular">${escapeHtml(timeAgo(p.createdAtMs))}</td>
        <td><strong>${escapeHtml(vLabel)}</strong></td>
        <td>${escapeHtml(p.city || "—")}${p.area && p.area !== p.city ? ` · ${escapeHtml(p.area)}` : ""}</td>
        <td><span class="badge badge-navy">${escapeHtml(locationSourceLabel(p.source))}</span></td>
        <td class="tabular" style="font-size:11.5px;color:#475569;">${Number(p.lat).toFixed(4)}, ${Number(p.lng).toFixed(4)}</td>
      </tr>
    `;
  }).join("");
}

// ==================== PROFILE & CONFIRM MODALS ====================

function openProfileModal() {
  const p = state.profile;
  if (!p) return;
  $("pm-role-pill").textContent = p.role === "ROLE_OWNER" ? "ROLE_OWNER" : "ROLE_CUSTOMER";
  $("pm-phone-pill").textContent = `+91 ${p.phone}`;
  $("pm-name").value = p.fullName || "";
  $("pm-city").value = p.city || "";
  $("pm-company").value = p.companyName || p.businessName || "";
  setBannerError("pm-error", "");
  $("profile-modal").classList.remove("hidden");
}

async function handleProfileSave(e) {
  e.preventDefault();
  setBannerError("pm-error", "");
  const fullName = $("pm-name").value.trim();
  const city = $("pm-city").value;
  const company = $("pm-company").value.trim();
  if (fullName.length < 2 || fullName.length > 100) {
    setBannerError("pm-error", "Full name must be 2–100 characters.");
    return;
  }
  const btn = $("pm-save-btn");
  btn.disabled = true;
  try {
    const now = Date.now();
    await updateDoc(doc(db, "users", state.profile.uid), {
      fullName,
      city,
      companyName: company,
      businessName: company,
      updatedAtMs: now
    });
    state.profile = { ...state.profile, fullName, city, companyName: company, businessName: company, updatedAtMs: now };
    syncAuthenticatedUI();
    $("profile-modal").classList.add("hidden");
    showToast("Profile updated.", "success");
  } catch (err) {
    setBannerError("pm-error", friendlyFirebaseError(err));
  } finally {
    btn.disabled = false;
  }
}

function openConfirmModal(message, onConfirm) {
  state.confirmCallback = onConfirm;
  $("cm-message").textContent = message;
  $("confirm-modal").classList.remove("hidden");
}

// ==================== WIRE EVENTS & BOOT ====================

function bindEvents() {
  // Auth mode tabs
  document.querySelectorAll(".auth-tab").forEach((btn) => {
    btn.addEventListener("click", () => setAuthMode(btn.dataset.authMode));
  });

  $("signin-form").addEventListener("submit", (e) => {
    e.preventDefault();
    handleSignIn($("signin-phone").value, $("signin-pin").value);
  });

  $("register-form").addEventListener("submit", handleRegister);

  $("demo-owner-btn").addEventListener("click", () => {
    setAuthMode("signin");
    $("signin-phone").value = "9820011001";
    $("signin-pin").value = "123456";
    handleSignIn("9820011001", "123456");
  });

  $("demo-customer-btn").addEventListener("click", () => {
    setAuthMode("signin");
    $("signin-phone").value = "9810099001";
    $("signin-pin").value = "123456";
    handleSignIn("9810099001", "123456");
  });

  // Navigation tabs (desktop + mobile)
  document.querySelectorAll("[data-tab]").forEach((btn) => {
    btn.addEventListener("click", () => switchTab(btn.dataset.tab));
  });
  $("header-brand-home").addEventListener("click", () => switchTab("search"));

  // Header actions & Sign out
  $("profile-btn").addEventListener("click", openProfileModal);
  $("signout-btn").addEventListener("click", () => signOut(auth));
  $("pm-signout-btn").addEventListener("click", () => {
    $("profile-modal").classList.add("hidden");
    signOut(auth);
  });
  $("gate-signout-register-btn").addEventListener("click", async () => {
    await signOut(auth);
    setAuthMode("register-owner");
  });

  // Search autocompletes
  attachAutocomplete({
    inputEl: $("search-from-input"),
    listEl: $("search-from-ac"),
    onSelect: (loc) => setFromLocation(loc)
  });
  attachAutocomplete({
    inputEl: $("search-to-input"),
    listEl: $("search-to-ac"),
    onSelect: (loc) => setToLocation(loc)
  });

  // From / To controls
  $("from-gps-btn").addEventListener("click", async () => {
    const btn = $("from-gps-btn");
    btn.disabled = true;
    btn.textContent = "…";
    try {
      const coords = await getBrowserPosition();
      const rev = await reverseGeocode(coords.lat, coords.lng);
      setFromLocation(rev);
      showToast(`Pickup set to ${rev.name}`, "success");
    } catch {
      showToast("GPS permission denied or unavailable. Type a city or click Pin.", "error");
    } finally {
      btn.disabled = false;
      btn.textContent = "GPS";
    }
  });
  $("from-map-pick-btn").addEventListener("click", () => setMapPickTarget(state.mapPickTarget === "from" ? null : "from"));
  $("to-map-pick-btn").addEventListener("click", () => setMapPickTarget(state.mapPickTarget === "to" ? null : "to"));
  $("map-pick-cancel").addEventListener("click", () => setMapPickTarget(null));
  $("from-clear-btn").addEventListener("click", () => setFromLocation(null));
  $("to-clear-btn").addEventListener("click", () => setToLocation(null));

  // Radius pills
  document.querySelectorAll("[data-radius-target]").forEach((btn) => {
    btn.addEventListener("click", () => setRadius(btn.dataset.radiusTarget, btn.dataset.radius));
  });
  $("from-custom-km").addEventListener("input", () => applySearchFiltersAndRender());
  $("to-custom-km").addEventListener("input", () => applySearchFiltersAndRender());
  $("show-all-india-btn").addEventListener("click", clearSearchFiltersToAllIndia);

  // Filters drawer
  $("toggle-filters-btn").addEventListener("click", () => {
    $("filters-drawer").classList.toggle("hidden");
  });
  $("refresh-vehicles-btn").addEventListener("click", loadAvailableVehicles);
  $("filter-vehicle-type").addEventListener("change", (e) => {
    state.filterType = e.target.value;
    applySearchFiltersAndRender();
  });
  $("filter-min-capacity").addEventListener("input", (e) => {
    state.filterMinCapacity = Number(e.target.value || 0);
    applySearchFiltersAndRender();
  });
  $("filter-max-price").addEventListener("input", (e) => {
    state.filterMaxPrice = Number(e.target.value || 0);
    applySearchFiltersAndRender();
  });
  $("filter-sort").addEventListener("change", (e) => {
    state.sortBy = e.target.value;
    applySearchFiltersAndRender();
  });
  $("filter-open-route").addEventListener("change", (e) => {
    state.includeOpenRoute = e.target.checked;
    applySearchFiltersAndRender();
  });

  // Mobile List/Map toggle
  document.querySelectorAll(".mobile-view-btn").forEach((btn) => {
    btn.addEventListener("click", () => setMobileSearchView(btn.dataset.mobileView));
  });

  // Owner 15-min Auto Share
  $("autoshare-toggle").addEventListener("change", (e) => {
    setAutoShareState(e.target.checked, true);
    showToast(e.target.checked ? "15-min auto location share enabled." : "Auto location share paused.", "info");
  });
  $("share-now-btn").addEventListener("click", () => executeLocationPing("GPS", false));
  $("manual-ping-open-btn").addEventListener("click", () => $("manual-ping-panel").classList.toggle("hidden"));
  $("manual-ping-cancel-btn").addEventListener("click", () => $("manual-ping-panel").classList.add("hidden"));
  $("manual-ping-send-btn").addEventListener("click", () => {
    const hub = INDIAN_HUBS[Number($("manual-ping-city").value)];
    if (!hub) return;
    $("manual-ping-panel").classList.add("hidden");
    executeLocationPing("MANUAL", false, {
      lat: hub.lat,
      lng: hub.lng,
      name: hub.name,
      city: hub.city,
      address: `${hub.name}, ${hub.state}`
    });
  });

  // Owner Vehicle Form
  attachAutocomplete({
    inputEl: $("vf-loc-search"),
    listEl: $("vf-loc-ac"),
    onSelect: (loc) => setFormLocation({ ...loc, source: "MANUAL" })
  });
  attachAutocomplete({
    inputEl: $("vf-dest-search"),
    listEl: $("vf-dest-ac"),
    onSelect: (loc) => addFormDestination(loc)
  });
  $("vf-loc-gps-btn").addEventListener("click", async () => {
    try {
      const coords = await getBrowserPosition();
      const rev = await reverseGeocode(coords.lat, coords.lng);
      setFormLocation({ ...rev, source: "GPS" });
      showToast(`Current vehicle location set to ${rev.name}`, "success");
    } catch {
      showToast("GPS blocked or unavailable. Search a hub or click the map.", "error");
    }
  });
  $("vf-loc-map-mode-btn").addEventListener("click", () => setOwnerMapMode("current"));
  $("vf-dest-map-mode-btn").addEventListener("click", () => setOwnerMapMode("dest"));
  $("vf-photo-input").addEventListener("change", (e) => handlePhotoFilesSelected(e.target.files));
  $("vehicle-form").addEventListener("submit", handleVehicleFormSubmit);
  $("vehicle-form-reset-btn").addEventListener("click", resetVehicleForm);
  $("owner-refresh-btn").addEventListener("click", () => Promise.all([loadOwnerVehicles(), loadOwnerPings()]));

  // Status refresh
  $("status-refresh-btn").addEventListener("click", loadSystemStatus);

  // Modals close handlers
  $("vm-close-btn").addEventListener("click", () => $("vehicle-modal").classList.add("hidden"));
  $("vehicle-modal").addEventListener("click", (e) => {
    if (e.target.id === "vehicle-modal") $("vehicle-modal").classList.add("hidden");
  });
  $("pm-close-btn").addEventListener("click", () => $("profile-modal").classList.add("hidden"));
  $("profile-modal").addEventListener("click", (e) => {
    if (e.target.id === "profile-modal") $("profile-modal").classList.add("hidden");
  });
  $("profile-form").addEventListener("submit", handleProfileSave);

  const closeConfirm = () => {
    $("confirm-modal").classList.add("hidden");
    state.confirmCallback = null;
  };
  $("cm-close-btn").addEventListener("click", closeConfirm);
  $("cm-cancel-btn").addEventListener("click", closeConfirm);
  $("cm-ok-btn").addEventListener("click", async () => {
    const fn = state.confirmCallback;
    closeConfirm();
    if (fn) await fn();
  });

  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape") {
      $("vehicle-modal").classList.add("hidden");
      $("profile-modal").classList.add("hidden");
      closeConfirm();
      if (state.mapPickTarget) setMapPickTarget(null);
    }
  });
}

function boot() {
  populateStaticSelects();
  renderPhotoSlots();
  setOwnerMapMode("current");
  bindEvents();
  loadSystemStatus();

  onAuthStateChanged(auth, async (user) => {
    $("boot-loader").classList.add("hidden");
    if (!user) {
      setAutoShareState(false, false);
      state.user = null;
      state.profile = null;
      $("app-shell").classList.add("hidden");
      $("auth-section").classList.remove("hidden");
      loadSystemStatus();
      return;
    }

    state.user = user;
    state.profile = await loadUserProfile(user);
    $("auth-section").classList.add("hidden");
    $("app-shell").classList.remove("hidden");
    syncAuthenticatedUI();
    await switchTab(state.activeTab || "search");
  });
}

boot();
