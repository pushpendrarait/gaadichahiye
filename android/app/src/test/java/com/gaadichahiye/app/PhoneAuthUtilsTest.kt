package com.gaadichahiye.app

import com.gaadichahiye.app.data.PhoneAuthUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneAuthUtilsTest {

    @Test
    fun normalizesValidIndianPhones() {
        assertEquals("9820011001", PhoneAuthUtils.normalizeIndianPhone("+91 98200 11001"))
        assertEquals("9820011001", PhoneAuthUtils.normalizeIndianPhone("91-98200-11001"))
        assertEquals("9810099001", PhoneAuthUtils.normalizeIndianPhone("09810099001"))
        assertEquals("6000000001", PhoneAuthUtils.normalizeIndianPhone("6000000001"))
    }

    @Test
    fun rejectsInvalidIndianPhones() {
        assertNull(PhoneAuthUtils.normalizeIndianPhone("5820011001"))
        assertNull(PhoneAuthUtils.normalizeIndianPhone("982001100"))
        assertNull(PhoneAuthUtils.normalizeIndianPhone("98200110012"))
        assertNull(PhoneAuthUtils.normalizeIndianPhone("abc"))
        assertNull(PhoneAuthUtils.normalizeIndianPhone(""))
        assertFalse(PhoneAuthUtils.isValidIndianPhone("+919820011001"))
    }

    @Test
    fun mapsSyntheticEmailExactly() {
        assertEquals(
            "9820011001@gaadichahiye.app",
            PhoneAuthUtils.toSyntheticEmail("+91 98200 11001")
        )
        assertNull(PhoneAuthUtils.toSyntheticEmail("1234567890"))
    }

    @Test
    fun validatesPinAndVehiclePlate() {
        assertNotNull(PhoneAuthUtils.validatePin("12345"))
        assertNull(PhoneAuthUtils.validatePin("123456"))
        assertEquals("MH-01-CV-4410", PhoneAuthUtils.normalizeVehicleNumber(" mh-01-cv-4410 "))
    }

    @Test
    fun buildsDirectContactAndMapUris() {
        assertEquals("tel:9820011001", PhoneAuthUtils.dialUri("+91 98200 11001"))
        val wa = PhoneAuthUtils.whatsappUri(
            ownerPhone = "9820011001",
            vehicleTitle = "Tata Ace",
            vehicleNumber = "MH-01-CV-4410",
            fromLabel = "Mumbai",
            toLabel = "Pune"
        )
        assertTrue(wa.startsWith("https://wa.me/919820011001?text="))
        assertTrue(wa.contains("Tata+Ace"))
        assertTrue(wa.contains("Pune"))

        val maps = PhoneAuthUtils.googleMapsUri(19.076, 72.8777)
        assertEquals("https://www.google.com/maps/search/?api=1&query=19.076,72.8777", maps)
    }
}
