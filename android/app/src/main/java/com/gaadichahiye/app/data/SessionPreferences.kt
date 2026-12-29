package com.gaadichahiye.app.data

import android.content.Context
import android.content.SharedPreferences

class SessionPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveSession(session: AuthSession) {
        prefs.edit()
            .putString(KEY_UID, session.uid)
            .putString(KEY_EMAIL, session.email)
            .putString(KEY_ID_TOKEN, session.idToken)
            .putString(KEY_REFRESH_TOKEN, session.refreshToken)
            .putLong(KEY_EXPIRES_AT_MS, session.expiresAtMs)
            .apply()
    }

    fun loadSession(): AuthSession? {
        val uid = prefs.getString(KEY_UID, null)?.takeIf { it.isNotBlank() } ?: return null
        val email = prefs.getString(KEY_EMAIL, null).orEmpty()
        val idToken = prefs.getString(KEY_ID_TOKEN, null).orEmpty()
        val refreshToken = prefs.getString(KEY_REFRESH_TOKEN, null)?.takeIf { it.isNotBlank() } ?: return null
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT_MS, 0L)
        return AuthSession(
            uid = uid,
            email = email,
            idToken = idToken,
            refreshToken = refreshToken,
            expiresAtMs = expiresAt
        )
    }

    fun saveProfile(profile: UserProfile) {
        prefs.edit()
            .putString(KEY_PROFILE_UID, profile.uid)
            .putString(KEY_PROFILE_PHONE, profile.phone)
            .putString(KEY_PROFILE_EMAIL, profile.email)
            .putString(KEY_PROFILE_NAME, profile.fullName)
            .putString(KEY_PROFILE_ROLE, profile.role.wireValue)
            .putString(KEY_PROFILE_CITY, profile.city)
            .putString(KEY_PROFILE_BUSINESS, profile.businessName)
            .putBoolean(KEY_AUTO_SHARE_ENABLED, profile.autoShareLocation)
            .apply()
    }

    fun loadProfile(): UserProfile? {
        val uid = prefs.getString(KEY_PROFILE_UID, null)?.takeIf { it.isNotBlank() } ?: return null
        val phone = prefs.getString(KEY_PROFILE_PHONE, null).orEmpty()
        val email = prefs.getString(KEY_PROFILE_EMAIL, null).orEmpty()
        val name = prefs.getString(KEY_PROFILE_NAME, null).orEmpty()
        val role = UserRole.fromWire(prefs.getString(KEY_PROFILE_ROLE, null))
        val city = prefs.getString(KEY_PROFILE_CITY, null).orEmpty()
        val business = prefs.getString(KEY_PROFILE_BUSINESS, null).orEmpty()
        val autoShare = prefs.getBoolean(KEY_AUTO_SHARE_ENABLED, role == UserRole.ROLE_OWNER)
        return UserProfile(
            uid = uid,
            phone = phone,
            email = email,
            fullName = name,
            role = role,
            city = city,
            businessName = business,
            active = true,
            autoShareLocation = autoShare
        )
    }

    fun isAutoShareEnabled(): Boolean =
        prefs.getBoolean(KEY_AUTO_SHARE_ENABLED, false)

    fun setAutoShareEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SHARE_ENABLED, enabled).apply()
    }

    fun saveLastPing(timestampMs: Long, summary: String, count: Int) {
        prefs.edit()
            .putLong(KEY_LAST_PING_MS, timestampMs)
            .putString(KEY_LAST_PING_SUMMARY, summary)
            .putInt(KEY_LAST_PING_COUNT, count)
            .apply()
    }

    fun getLastPingAtMs(): Long = prefs.getLong(KEY_LAST_PING_MS, 0L)

    fun getLastPingSummary(): String = prefs.getString(KEY_LAST_PING_SUMMARY, "").orEmpty()

    fun getLastPingCount(): Int = prefs.getInt(KEY_LAST_PING_COUNT, 0)

    fun clearSession() {
        prefs.edit()
            .remove(KEY_UID)
            .remove(KEY_EMAIL)
            .remove(KEY_ID_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_EXPIRES_AT_MS)
            .remove(KEY_PROFILE_UID)
            .remove(KEY_PROFILE_PHONE)
            .remove(KEY_PROFILE_EMAIL)
            .remove(KEY_PROFILE_NAME)
            .remove(KEY_PROFILE_ROLE)
            .remove(KEY_PROFILE_CITY)
            .remove(KEY_PROFILE_BUSINESS)
            .putBoolean(KEY_AUTO_SHARE_ENABLED, false)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "gaadichahiye_session"
        private const val KEY_UID = "auth_uid"
        private const val KEY_EMAIL = "auth_email"
        private const val KEY_ID_TOKEN = "auth_id_token"
        private const val KEY_REFRESH_TOKEN = "auth_refresh_token"
        private const val KEY_EXPIRES_AT_MS = "auth_expires_at_ms"
        private const val KEY_PROFILE_UID = "profile_uid"
        private const val KEY_PROFILE_PHONE = "profile_phone"
        private const val KEY_PROFILE_EMAIL = "profile_email"
        private const val KEY_PROFILE_NAME = "profile_name"
        private const val KEY_PROFILE_ROLE = "profile_role"
        private const val KEY_PROFILE_CITY = "profile_city"
        private const val KEY_PROFILE_BUSINESS = "profile_business"
        private const val KEY_AUTO_SHARE_ENABLED = "auto_share_location_15m"
        private const val KEY_LAST_PING_MS = "last_ping_ms"
        private const val KEY_LAST_PING_SUMMARY = "last_ping_summary"
        private const val KEY_LAST_PING_COUNT = "last_ping_count"
    }
}
