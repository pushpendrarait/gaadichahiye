/**
 * GaadiChahiye — Indian Freight Hubs, Enumerations & Formatting Helpers
 * Shared across Search, Owner Fleet, Map Markers, and Nominatim fallback.
 */

export const INDIAN_HUBS = [
  // Maharashtra & Konkan
  { name: "Mumbai", city: "Mumbai", state: "Maharashtra", lat: 19.076, lng: 72.8777, aliases: ["bombay", "andheri", "kurla", "wadala", "midc"] },
  { name: "Bhiwandi", city: "Thane", state: "Maharashtra", lat: 19.2968, lng: 73.0631, aliases: ["bhiwandi logistics hub", "mankoli", "kalher", "dapoda"] },
  { name: "Navi Mumbai", city: "Navi Mumbai", state: "Maharashtra", lat: 19.033, lng: 73.0297, aliases: ["vashi", "kalamboli", "taloja", "panvel", "jnpt", "apmc"] },
  { name: "Thane", city: "Thane", state: "Maharashtra", lat: 19.2183, lng: 72.9781, aliases: ["ghodbunder", "wagle estate", "kalyan"] },
  { name: "Pune", city: "Pune", state: "Maharashtra", lat: 18.5204, lng: 73.8567, aliases: ["pimpri", "chinchwad", "hadapsar", "wagholi", "hinjewadi"] },
  { name: "Chakan", city: "Pune", state: "Maharashtra", lat: 18.7606, lng: 73.8636, aliases: ["chakan midc", "talegaon", "bhosari", "ranjangaon"] },
  { name: "Nashik", city: "Nashik", state: "Maharashtra", lat: 19.9975, lng: 73.7898, aliases: ["satpur", "ambad", "sinnar", "nasik"] },
  { name: "Nagpur", city: "Nagpur", state: "Maharashtra", lat: 21.1458, lng: 79.0882, aliases: ["mihan", "hingna", "butibori", "kalmana"] },
  { name: "Chhatrapati Sambhajinagar", city: "Aurangabad", state: "Maharashtra", lat: 19.8762, lng: 75.3433, aliases: ["aurangabad", "waluj", "shendra"] },

  // Gujarat
  { name: "Surat", city: "Surat", state: "Gujarat", lat: 21.1702, lng: 72.8311, aliases: ["hazira", "sachin", "kadodara", "kim"] },
  { name: "Ahmedabad", city: "Ahmedabad", state: "Gujarat", lat: 23.0225, lng: 72.5714, aliases: ["narol", "aslali", "sarkhej", "changodar", "amdavad"] },
  { name: "Sanand", city: "Ahmedabad", state: "Gujarat", lat: 22.9901, lng: 72.3818, aliases: ["sanand auto hub", "sanand gidc", "bavla"] },
  { name: "Vadodara", city: "Vadodara", state: "Gujarat", lat: 22.3072, lng: 73.1812, aliases: ["baroda", "makarpura", "halol", "savli"] },
  { name: "Rajkot", city: "Rajkot", state: "Gujarat", lat: 22.3039, lng: 70.8022, aliases: ["metoda", "shapar", "morbi"] },
  { name: "Vapi", city: "Vapi", state: "Gujarat", lat: 20.3893, lng: 72.9106, aliases: ["vapi gidc", "daman", "silvassa"] },

  // Delhi NCR & North
  { name: "Delhi", city: "Delhi", state: "Delhi", lat: 28.6139, lng: 77.209, aliases: ["new delhi", "sanjay gandhi transport nagar", "azadpur", "bawana", "narela"] },
  { name: "Okhla", city: "Delhi", state: "Delhi", lat: 28.5355, lng: 77.271, aliases: ["okhla industrial", "okhla phase 3", "badarpur", "tughlakabad"] },
  { name: "Gurugram", city: "Gurugram", state: "Haryana", lat: 28.4595, lng: 77.0266, aliases: ["gurgaon", "udyog vihar", "manesar", "imt manesar", "bilaspur"] },
  { name: "Noida", city: "Noida", state: "Uttar Pradesh", lat: 28.5355, lng: 77.391, aliases: ["sector 63", "greater noida", "dadri", "surajpur"] },
  { name: "Faridabad", city: "Faridabad", state: "Haryana", lat: 28.4089, lng: 77.3178, aliases: ["ballabgarh", "nit faridabad"] },
  { name: "Ghaziabad", city: "Ghaziabad", state: "Uttar Pradesh", lat: 28.6692, lng: 77.4538, aliases: ["sahibabad", "loni", "dasna"] },
  { name: "Jaipur", city: "Jaipur", state: "Rajasthan", lat: 26.9124, lng: 75.7873, aliases: ["vishwakarma", "vki", "sitapura", "transport nagar jaipur"] },
  { name: "Agra", city: "Agra", state: "Uttar Pradesh", lat: 27.1767, lng: 78.0081, aliases: ["transport nagar agra", "sikandra"] },
  { name: "Lucknow", city: "Lucknow", state: "Uttar Pradesh", lat: 26.8467, lng: 80.9462, aliases: ["transport nagar lucknow", "amausi", "chinhat"] },
  { name: "Kanpur", city: "Kanpur", state: "Uttar Pradesh", lat: 26.4499, lng: 80.3319, aliases: ["panki", "fazalganj", "unnao"] },
  { name: "Chandigarh", city: "Chandigarh", state: "Chandigarh", lat: 30.7333, lng: 76.7794, aliases: ["panchkula", "mohali", "zirakpur", "baddi"] },
  { name: "Ludhiana", city: "Ludhiana", state: "Punjab", lat: 30.901, lng: 75.8573, aliases: ["focal point", "sahnewal", "dhandari"] },

  // Central India
  { name: "Indore", city: "Indore", state: "Madhya Pradesh", lat: 22.7196, lng: 75.8577, aliases: ["pithampur", "dewas naka", "lasudia", "sanwer"] },
  { name: "Bhopal", city: "Bhopal", state: "Madhya Pradesh", lat: 23.2599, lng: 77.4126, aliases: ["govindpura", "mandideep"] },

  // South India
  { name: "Bengaluru", city: "Bengaluru", state: "Karnataka", lat: 12.9716, lng: 77.5946, aliases: ["bangalore", "bommasandra", "whitefield", "yeshwanthpur", "nelamangala"] },
  { name: "Peenya", city: "Bengaluru", state: "Karnataka", lat: 13.0285, lng: 77.5197, aliases: ["peenya industrial area", "jalahalli", "hebbal"] },
  { name: "Hosur", city: "Hosur", state: "Tamil Nadu", lat: 12.7409, lng: 77.8253, aliases: ["sipcot hosur", "electronic city"] },
  { name: "Mysuru", city: "Mysuru", state: "Karnataka", lat: 12.2958, lng: 76.6394, aliases: ["mysore", "nanjangud", "hebbal mysuru"] },
  { name: "Hyderabad", city: "Hyderabad", state: "Telangana", lat: 17.385, lng: 78.4867, aliases: ["secunderabad", "autonagar", "medchal", "jeedimetla", "patancheru"] },
  { name: "LB Nagar", city: "Hyderabad", state: "Telangana", lat: 17.3457, lng: 78.5522, aliases: ["lb nagar transport yard", "hayathnagar", "uppal"] },
  { name: "Vijayawada", city: "Vijayawada", state: "Andhra Pradesh", lat: 16.5062, lng: 80.648, aliases: ["autonagar vijayawada", "guntur"] },
  { name: "Visakhapatnam", city: "Visakhapatnam", state: "Andhra Pradesh", lat: 17.6868, lng: 83.2185, aliases: ["vizag", "gajuwaka", "duvvada"] },
  { name: "Chennai", city: "Chennai", state: "Tamil Nadu", lat: 13.0827, lng: 80.2707, aliases: ["madhavaram", "ambattur", "sriperumbudur", "oragadam", "ennore"] },
  { name: "Coimbatore", city: "Coimbatore", state: "Tamil Nadu", lat: 11.0168, lng: 76.9558, aliases: ["peelamedu", "tiruppur", "kurichi"] },
  { name: "Kochi", city: "Kochi", state: "Kerala", lat: 9.9312, lng: 76.2673, aliases: ["cochin", "ernakulam", "vallarpadam", "kalamassery"] },

  // East India
  { name: "Kolkata", city: "Kolkata", state: "West Bengal", lat: 22.5726, lng: 88.3639, aliases: ["calcutta", "dhulagarh", "dankuni", "taratala"] },
  { name: "Howrah", city: "Howrah", state: "West Bengal", lat: 22.5958, lng: 88.2636, aliases: ["sankrail", "uluberia", "kona expressway"] },
  { name: "Patna", city: "Patna", state: "Bihar", lat: 25.5941, lng: 85.1376, aliases: ["didarganj", "bihta", "fatua", "hajipur"] }
];

export const VEHICLE_TYPES = [
  { value: "THREE_WHEELER", label: "3-Wheeler Cargo", short: "3-Wheeler", hint: "Up to 550 kg" },
  { value: "MINI_TRUCK", label: "Mini Truck (Tata Ace)", short: "Mini Truck", hint: "650–1,000 kg" },
  { value: "PICKUP", label: "Pickup (Bolero / Dost)", short: "Pickup", hint: "1,000–2,000 kg" },
  { value: "TEMPO", label: "Tempo / LCV Van", short: "Tempo", hint: "1,500–3,000 kg" },
  { value: "LCV_14FT", label: "14ft LCV Truck", short: "14ft LCV", hint: "3,000–5,000 kg" },
  { value: "TRUCK_19FT", label: "19ft Medium Truck", short: "19ft Truck", hint: "7,000–10,000 kg" },
  { value: "CONTAINER_20FT", label: "20ft Heavy Container", short: "20ft Container", hint: "10,000–18,000 kg" },
  { value: "FLATBED", label: "Flatbed Trailer", short: "Flatbed", hint: "6,000–25,000 kg" }
];

export const BODY_TYPES = [
  { value: "OPEN", label: "Open Body" },
  { value: "CLOSED", label: "Closed Body" },
  { value: "CONTAINER", label: "Container" },
  { value: "REFRIGERATED", label: "Refrigerated" },
  { value: "FLATBED", label: "Flatbed" }
];

export const LOCATION_SOURCES = {
  GPS: "GPS",
  MANUAL: "Manual Pin",
  BACKGROUND_15M: "15-Min Auto",
  SEED: "Hub GPS"
};

export function vehicleTypeLabel(type, useShort = false) {
  const found = VEHICLE_TYPES.find((t) => t.value === type);
  if (!found) return String(type || "Vehicle").replace(/_/g, " ");
  return useShort ? found.short : found.label;
}

export function bodyTypeLabel(body) {
  const found = BODY_TYPES.find((b) => b.value === body);
  if (!found) return String(body || "Standard").replace(/_/g, " ");
  return found.label;
}

export function locationSourceLabel(source) {
  return LOCATION_SOURCES[source] || String(source || "Manual");
}

/**
 * Great-circle Haversine distance in kilometers.
 */
export function haversineKm(lat1, lng1, lat2, lng2) {
  const a1 = Number(lat1);
  const o1 = Number(lng1);
  const a2 = Number(lat2);
  const o2 = Number(lng2);
  if (![a1, o1, a2, o2].every(Number.isFinite)) return Number.POSITIVE_INFINITY;
  const R = 6371;
  const dLat = ((a2 - a1) * Math.PI) / 180;
  const dLng = ((o2 - o1) * Math.PI) / 180;
  const s1 = Math.sin(dLat / 2);
  const s2 = Math.sin(dLng / 2);
  const c =
    s1 * s1 +
    Math.cos((a1 * Math.PI) / 180) * Math.cos((a2 * Math.PI) / 180) * s2 * s2;
  return R * 2 * Math.atan2(Math.sqrt(c), Math.sqrt(Math.max(0, 1 - c)));
}

/**
 * Normalizes an Indian mobile number (+91 / 91 / leading 0 / spaces / dashes)
 * and enforces ^[6-9][0-9]{9}$.
 */
export function normalizeIndianPhone(raw) {
  const cleaned = String(raw || "").replace(/[\s\-()]/g, "");
  let digits = cleaned;
  if (digits.startsWith("+91") && digits.length === 13) {
    digits = digits.slice(3);
  } else if (digits.startsWith("91") && digits.length === 12) {
    digits = digits.slice(2);
  } else if (digits.startsWith("0") && digits.length === 11) {
    digits = digits.slice(1);
  }
  const valid = /^[6-9][0-9]{9}$/.test(digits);
  return {
    valid,
    phone: digits,
    error: valid ? "" : "Enter a valid 10-digit Indian mobile number (starts with 6–9)."
  };
}

export function phoneToEmail(phone) {
  return `${String(phone).trim().toLowerCase()}@gaadichahiye.app`;
}

export function formatCapacity(kg) {
  const n = Number(kg);
  if (!Number.isFinite(n) || n <= 0) return "—";
  const kgText = `${Math.round(n).toLocaleString("en-IN")} kg`;
  const tonnes = n / 1000;
  const tonneText = Number.isInteger(tonnes)
    ? `${tonnes} T`
    : `${tonnes.toFixed(tonnes < 1 ? 2 : 1).replace(/\.?0+$/, "")} T`;
  return `${kgText} / ${tonneText}`;
}

export function formatPricePerKm(price) {
  const n = Number(price);
  if (!Number.isFinite(n) || n <= 0) return "—";
  const formatted = Number.isInteger(n)
    ? n.toLocaleString("en-IN")
    : n.toFixed(1).replace(/\.0$/, "");
  return `₹${formatted}/km`;
}

export function formatBytes(bytes) {
  const n = Number(bytes);
  if (!Number.isFinite(n) || n <= 0) return "Pending release";
  if (n < 1024) return `${n} B`;
  if (n < 1024 * 1024) return `${(n / 1024).toFixed(1)} KB`;
  return `${(n / (1024 * 1024)).toFixed(2)} MB`;
}

export function formatDistance(km) {
  const n = Number(km);
  if (!Number.isFinite(n)) return "";
  if (n < 1) return `${Math.max(100, Math.round(n * 1000))} m`;
  return `${n < 10 ? n.toFixed(1) : Math.round(n)} km`;
}

export function timeAgo(epochMs) {
  const ts = Number(epochMs);
  if (!Number.isFinite(ts) || ts <= 0) return "Unknown";
  const diffSec = Math.max(0, Math.floor((Date.now() - ts) / 1000));
  if (diffSec < 45) return "Just now";
  const mins = Math.floor(diffSec / 60);
  if (mins < 60) return `${mins} min ago`;
  const hrs = Math.floor(mins / 60);
  if (hrs < 24) return `${hrs} hr${hrs === 1 ? "" : "s"} ago`;
  const days = Math.floor(hrs / 24);
  if (days < 30) return `${days} d ago`;
  return new Date(ts).toLocaleDateString("en-IN", { day: "numeric", month: "short" });
}

export function pingFreshness(epochMs) {
  const ts = Number(epochMs);
  if (!Number.isFinite(ts) || ts <= 0) {
    return { level: "stale", label: "No ping", color: "#64748B", bg: "#F1F5F9" };
  }
  const ageMin = (Date.now() - ts) / 60000;
  if (ageMin <= 20) {
    return { level: "live", label: timeAgo(ts), color: "#059669", bg: "#ECFDF5" };
  }
  if (ageMin <= 120) {
    return { level: "warm", label: timeAgo(ts), color: "#D97706", bg: "#FFFBEB" };
  }
  return { level: "stale", label: timeAgo(ts), color: "#64748B", bg: "#F1F5F9" };
}

export function searchLocalHubs(query, limit = 6) {
  const q = String(query || "").trim().toLowerCase();
  if (!q) {
    return INDIAN_HUBS.slice(0, limit).map((h) => ({ ...h, source: "hub" }));
  }
  const scored = [];
  for (const h of INDIAN_HUBS) {
    const nameL = h.name.toLowerCase();
    const cityL = h.city.toLowerCase();
    const stateL = h.state.toLowerCase();
    const aliasHit = h.aliases.some((a) => a.toLowerCase().includes(q));
    let score = 0;
    if (nameL === q || cityL === q) score = 100;
    else if (nameL.startsWith(q)) score = 80;
    else if (cityL.startsWith(q)) score = 70;
    else if (h.aliases.some((a) => a.toLowerCase().startsWith(q))) score = 60;
    else if (nameL.includes(q) || cityL.includes(q)) score = 40;
    else if (aliasHit) score = 30;
    else if (stateL.includes(q)) score = 15;
    if (score > 0) scored.push({ ...h, source: "hub", score });
  }
  scored.sort((a, b) => b.score - a.score || a.name.localeCompare(b.name));
  return scored.slice(0, limit);
}

export function findHubByName(text) {
  const q = String(text || "").trim().toLowerCase();
  if (!q) return null;
  const exact = INDIAN_HUBS.find(
    (h) => h.name.toLowerCase() === q || h.city.toLowerCase() === q
  );
  if (exact) return exact;
  const firstToken = q.split(",")[0].trim();
  const byToken = INDIAN_HUBS.find(
    (h) =>
      h.name.toLowerCase() === firstToken ||
      h.city.toLowerCase() === firstToken ||
      h.aliases.some((a) => a.toLowerCase() === firstToken)
  );
  if (byToken) return byToken;
  return (
    INDIAN_HUBS.find(
      (h) =>
        q.includes(h.name.toLowerCase()) ||
        h.name.toLowerCase().includes(firstToken) ||
        h.aliases.some((a) => q.includes(a.toLowerCase()))
    ) || null
  );
}

export function nearestHub(lat, lng) {
  let best = null;
  let bestKm = Number.POSITIVE_INFINITY;
  for (const h of INDIAN_HUBS) {
    const d = haversineKm(lat, lng, h.lat, h.lng);
    if (d < bestKm) {
      bestKm = d;
      best = h;
    }
  }
  return best ? { ...best, distanceKm: bestKm } : null;
}

/**
 * Normalizes a desiredDestinations entry from Firestore.
 * Supports BOTH legacy/seed string entries ("Pune") AND coordinate objects ({ name, city, lat, lng }).
 */
export function resolveDestination(entry) {
  if (!entry) return null;
  if (typeof entry === "string") {
    const name = entry.trim();
    if (!name) return null;
    const hub = findHubByName(name);
    return {
      name,
      city: hub ? hub.city : name,
      address: hub ? `${hub.name}, ${hub.state}` : name,
      lat: hub ? hub.lat : null,
      lng: hub ? hub.lng : null,
      hasCoords: Boolean(hub)
    };
  }
  if (typeof entry === "object") {
    const lat = Number(entry.lat);
    const lng = Number(entry.lng);
    const name = String(entry.name || entry.city || entry.address || "").trim();
    const hasDirect = Number.isFinite(lat) && Number.isFinite(lng) && !(lat === 0 && lng === 0);
    if (hasDirect) {
      return {
        name: name || `${lat.toFixed(3)}, ${lng.toFixed(3)}`,
        city: String(entry.city || name || "").trim(),
        address: String(entry.address || entry.name || entry.city || "").trim(),
        lat,
        lng,
        hasCoords: true
      };
    }
    const hub = findHubByName(entry.city || entry.name || entry.address);
    if (hub) {
      return {
        name: name || hub.name,
        city: hub.city,
        address: String(entry.address || `${hub.name}, ${hub.state}`),
        lat: hub.lat,
        lng: hub.lng,
        hasCoords: true
      };
    }
    return name
      ? { name, city: String(entry.city || name), address: String(entry.address || name), lat: null, lng: null, hasCoords: false }
      : null;
  }
  return null;
}

/**
 * Crisp vector silhouette SVG for commercial vehicles when photoIds is empty.
 */
export function vehicleSilhouetteSvg(vehicleType, bodyType = "OPEN") {
  const palette = {
    OPEN: { cab: "#0F2942", cargo: "#E86A00", accent: "#F59E0B", bg: "#EFF4F9" },
    CLOSED: { cab: "#0F2942", cargo: "#1E40AF", accent: "#60A5FA", bg: "#EFF6FF" },
    CONTAINER: { cab: "#0F2942", cargo: "#163A5F", accent: "#E86A00", bg: "#F1F5F9" },
    REFRIGERATED: { cab: "#0F2942", cargo: "#0284C7", accent: "#38BDF8", bg: "#F0F9FF" },
    FLATBED: { cab: "#0F2942", cargo: "#475569", accent: "#F59E0B", bg: "#F8FAFC" }
  };
  const c = palette[bodyType] || palette.OPEN;
  let bodyGraphic = "";

  if (vehicleType === "THREE_WHEELER") {
    bodyGraphic = `
      <rect x="64" y="42" width="66" height="44" rx="4" fill="${c.cargo}" opacity="0.92"/>
      <path d="M134 46 L160 46 Q172 46 174 58 L178 86 L134 86 Z" fill="${c.cab}"/>
      <path d="M142 52 L160 52 Q166 52 167 60 L169 70 L142 70 Z" fill="#E0F2FE"/>
      <line x1="56" y1="86" x2="184" y2="86" stroke="#334155" stroke-width="4" stroke-linecap="round"/>
      <circle cx="84" cy="92" r="12" fill="#0F172A"/><circle cx="84" cy="92" r="5" fill="#CBD5E1"/>
      <circle cx="164" cy="92" r="11" fill="#0F172A"/><circle cx="164" cy="92" r="4.5" fill="#CBD5E1"/>
    `;
  } else if (vehicleType === "FLATBED") {
    bodyGraphic = `
      <rect x="34" y="76" width="118" height="8" rx="2" fill="${c.cargo}"/>
      <rect x="40" y="64" width="38" height="12" rx="2" fill="${c.accent}" opacity="0.85"/>
      <rect x="84" y="56" width="52" height="20" rx="2" fill="#334155" opacity="0.8"/>
      <path d="M156 44 L182 44 Q194 44 198 56 L204 84 L156 84 Z" fill="${c.cab}"/>
      <path d="M164 50 L184 50 L191 66 L164 66 Z" fill="#E0F2FE"/>
      <circle cx="62" cy="92" r="13" fill="#0F172A"/><circle cx="62" cy="92" r="5.5" fill="#CBD5E1"/>
      <circle cx="94" cy="92" r="13" fill="#0F172A"/><circle cx="94" cy="92" r="5.5" fill="#CBD5E1"/>
      <circle cx="180" cy="92" r="13" fill="#0F172A"/><circle cx="180" cy="92" r="5.5" fill="#CBD5E1"/>
    `;
  } else if (vehicleType === "CONTAINER_20FT" || vehicleType === "TRUCK_19FT") {
    const isContainer = vehicleType === "CONTAINER_20FT" || bodyType === "CONTAINER";
    bodyGraphic = `
      <rect x="28" y="30" width="126" height="54" rx="4" fill="${c.cargo}"/>
      ${
        isContainer
          ? `<line x1="46" y1="36" x2="46" y2="78" stroke="#FFFFFF" stroke-opacity="0.24" stroke-width="2"/>
             <line x1="64" y1="36" x2="64" y2="78" stroke="#FFFFFF" stroke-opacity="0.24" stroke-width="2"/>
             <line x1="82" y1="36" x2="82" y2="78" stroke="#FFFFFF" stroke-opacity="0.24" stroke-width="2"/>
             <line x1="100" y1="36" x2="100" y2="78" stroke="#FFFFFF" stroke-opacity="0.24" stroke-width="2"/>
             <line x1="118" y1="36" x2="118" y2="78" stroke="#FFFFFF" stroke-opacity="0.24" stroke-width="2"/>
             <line x1="136" y1="36" x2="136" y2="78" stroke="#FFFFFF" stroke-opacity="0.24" stroke-width="2"/>`
          : `<rect x="34" y="62" width="114" height="6" fill="#FFFFFF" opacity="0.28"/>`
      }
      <rect x="28" y="79" width="126" height="6" fill="${c.accent}"/>
      <path d="M158 42 L184 42 Q196 42 200 54 L206 85 L158 85 Z" fill="${c.cab}"/>
      <path d="M166 49 L186 49 L192 66 L166 66 Z" fill="#E0F2FE"/>
      <circle cx="58" cy="92" r="13" fill="#0F172A"/><circle cx="58" cy="92" r="5.5" fill="#CBD5E1"/>
      <circle cx="90" cy="92" r="13" fill="#0F172A"/><circle cx="90" cy="92" r="5.5" fill="#CBD5E1"/>
      <circle cx="182" cy="92" r="13" fill="#0F172A"/><circle cx="182" cy="92" r="5.5" fill="#CBD5E1"/>
    `;
  } else {
    bodyGraphic = `
      <rect x="46" y="${bodyType === "OPEN" ? 56 : 36}" width="98" height="${bodyType === "OPEN" ? 28 : 48}" rx="4" fill="${c.cargo}"/>
      <rect x="46" y="78" width="98" height="6" fill="${c.accent}"/>
      ${bodyType === "REFRIGERATED" ? `<rect x="118" y="29" width="22" height="9" rx="2" fill="#E0F2FE"/>` : ""}
      <path d="M148 44 L176 44 Q188 44 192 56 L198 84 L148 84 Z" fill="${c.cab}"/>
      <path d="M156 50 L177 50 L183 66 L156 66 Z" fill="#E0F2FE"/>
      <circle cx="76" cy="92" r="13" fill="#0F172A"/><circle cx="76" cy="92" r="5.5" fill="#CBD5E1"/>
      <circle cx="174" cy="92" r="13" fill="#0F172A"/><circle cx="174" cy="92" r="5.5" fill="#CBD5E1"/>
    `;
  }

  return `
    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 240 120" width="100%" height="100%" preserveAspectRatio="xMidYMid meet" aria-hidden="true">
      <rect width="240" height="120" fill="${c.bg}"/>
      <line x1="16" y1="104" x2="224" y2="104" stroke="#CBD5E1" stroke-width="2" stroke-dasharray="6 5"/>
      ${bodyGraphic}
    </svg>
  `.trim();
}
