package com.gaadichahiye.app.data

object FirebaseConfig {
    const val APP_NAME = "GaadiChahiye"
    const val APP_VERSION = "1.0.0"
    const val PROJECT_ID = "gaadichahiye-pushp"
    const val API_KEY = "AIzaSyDPLnmVqdpwFgvXRfvv_mHf11eD_xCp_gs"
    const val AUTH_BASE = "https://identitytoolkit.googleapis.com/v1"
    const val SECURE_TOKEN_BASE = "https://securetoken.googleapis.com/v1"
    const val FIRESTORE_DOC_ROOT = "projects/$PROJECT_ID/databases/(default)/documents"
    const val FIRESTORE_BASE = "https://firestore.googleapis.com/v1/$FIRESTORE_DOC_ROOT"
    const val SYNTHETIC_EMAIL_DOMAIN = "gaadichahiye.app"

    const val NOMINATIM_SEARCH_URL = "https://nominatim.openstreetmap.org/search"
    const val NOMINATIM_REVERSE_URL = "https://nominatim.openstreetmap.org/reverse"
    const val USER_AGENT = "GaadiChahiyeAndroid/1.0"

    const val DEMO_OWNER_PHONE = "9820011001"
    const val DEMO_CUSTOMER_PHONE = "9810099001"
    const val DEMO_PIN = "123456"

    const val DEFAULT_RADIUS_KM = 5.0
    const val MIN_RADIUS_KM = 1.0
    const val MAX_RADIUS_KM = 500.0
    const val MAX_DESTINATIONS = 10
    const val MAX_PHOTOS_PER_VEHICLE = 4
    const val MAX_IMAGE_RAW_BYTES = 320_000
    const val HARD_IMAGE_RAW_BYTES = 550_000
    const val HARD_IMAGE_BASE64_LEN = 750_000

    const val CONNECT_TIMEOUT_MS = 12_000
    const val READ_TIMEOUT_MS = 18_000
    const val SYNC_INTERVAL_MS = 15L * 60L * 1000L
}
