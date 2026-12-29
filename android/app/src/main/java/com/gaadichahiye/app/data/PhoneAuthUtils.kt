package com.gaadichahiye.app.data

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object PhoneAuthUtils {
    private val INDIAN_MOBILE_REGEX = Regex("^[6-9][0-9]{9}$")

    /**
     * Normalizes an Indian mobile number input (strips spaces, dashes, brackets, +91/91/0 prefix).
     * Returns null if result is not a valid 10-digit Indian mobile number starting with 6-9.
     */
    fun normalizeIndianPhone(raw: String): String? {
        val digitsOnly = raw.filter { it.isDigit() }
        val normalized = when {
            digitsOnly.length == 12 && digitsOnly.startsWith("91") -> digitsOnly.substring(2)
            digitsOnly.length == 11 && digitsOnly.startsWith("0") -> digitsOnly.substring(1)
            digitsOnly.length == 10 -> digitsOnly
            else -> return null
        }
        return if (INDIAN_MOBILE_REGEX.matches(normalized)) normalized else null
    }

    fun isValidIndianPhone(phone: String): Boolean = INDIAN_MOBILE_REGEX.matches(phone)

    /**
     * Maps raw user phone input to synthetic Firebase Email/Password address.
     * Example: "+91 98200 11001" -> "9820011001@gaadichahiye.app".
     */
    fun toSyntheticEmail(rawPhone: String): String? {
        val normalized = normalizeIndianPhone(rawPhone) ?: return null
        return "$normalized@${FirebaseConfig.SYNTHETIC_EMAIL_DOMAIN}"
    }

    fun validatePin(pin: String): String? {
        if (pin.length < 6) return "PIN/Password must be at least 6 characters."
        return null
    }

    fun normalizeVehicleNumber(raw: String): String =
        raw.trim().uppercase().replace(Regex("\\s+"), "")

    fun dialUri(ownerPhone: String): String {
        val phone = normalizeIndianPhone(ownerPhone) ?: ownerPhone.filter { it.isDigit() }
        return "tel:$phone"
    }

    fun whatsappUri(
        ownerPhone: String,
        vehicleTitle: String,
        vehicleNumber: String,
        fromLabel: String? = null,
        toLabel: String? = null
    ): String {
        val phone = normalizeIndianPhone(ownerPhone) ?: ownerPhone.filter { it.isDigit() }
        val routePart = buildString {
            if (!fromLabel.isNullOrBlank()) append(" from $fromLabel")
            if (!toLabel.isNullOrBlank()) append(" to $toLabel")
        }
        val msg = "Hi, I found your $vehicleTitle ($vehicleNumber) on GaadiChahiye$routePart. Is it available?"
        val encoded = URLEncoder.encode(msg, StandardCharsets.UTF_8.name())
        return "https://wa.me/91$phone?text=$encoded"
    }

    fun googleMapsUri(lat: Double, lng: Double): String =
        "https://www.google.com/maps/search/?api=1&query=$lat,$lng"

    fun geoUri(lat: Double, lng: Double, label: String): String {
        val encoded = URLEncoder.encode(label, StandardCharsets.UTF_8.name())
        return "geo:$lat,$lng?q=$lat,$lng($encoded)"
    }
}
