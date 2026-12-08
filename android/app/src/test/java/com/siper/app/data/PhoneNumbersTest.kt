package com.siper.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** US-01: the app accepts Turkish mobile numbers written in any common way. */
class PhoneNumbersTest {

    @Test
    fun turkishNumbersAreNormalized() {
        listOf("05321112233", "5321112233", "905321112233", "+90 532 111 22 33", "0090 532 111 2233").forEach {
            assertEquals(it, "+905321112233", PhoneNumbers.normalize(it))
        }
    }

    @Test
    fun invalidNumbersAreRejected() {
        assertNull(PhoneNumbers.normalize(""))
        assertNull(PhoneNumbers.normalize("123"))
        assertNull(PhoneNumbers.normalize(null))
    }

    @Test
    fun onlyMobileNumbersCanSubscribe() {
        assertTrue(PhoneNumbers.isTurkishMobile("+905321112233"))
        assertFalse(PhoneNumbers.isTurkishMobile("+902562121212"))
        assertFalse(PhoneNumbers.isTurkishMobile("+447700900123"))
    }

    @Test
    fun numbersAreShownInLocalFormat() {
        assertEquals("0532 111 22 33", PhoneNumbers.pretty("+905321112233"))
        assertEquals("+447700900123", PhoneNumbers.pretty("+447700900123"))
    }
}
