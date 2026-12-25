package io.github.jhuebel.homeshelf.data

import org.junit.Assert.*
import org.junit.Test

class PinTest {
    private val plain = Account("u@s", "u", "ann", "http://s", "", "r")

    @Test fun onlyFourDigitsAreValid() {
        assertTrue(Pins.isValid("0042"))
        assertFalse(Pins.isValid("123")); assertFalse(Pins.isValid("12345")); assertFalse(Pins.isValid("12a4"))
    }

    @Test fun accountWithoutPinAlwaysPasses() {
        assertTrue(Pins.check(plain, "", 1000).ok)
    }

    @Test fun storesOnlyASaltedHash() {
        val a = Pins.withPin(plain, "1234"); val b = Pins.withPin(plain, "1234")
        assertTrue(Pins.hasPin(a))
        assertFalse(a.pinHash.contains("1234"))
        assertNotEquals(a.pinHash, b.pinHash) // different salts
    }

    @Test fun rightPinResetsFailures() {
        val locked = Pins.withPin(plain, "1234").copy(pinFails = 2)
        val result = Pins.check(locked, "1234", 1000)
        assertTrue(result.ok); assertEquals(0, result.account.pinFails)
    }

    @Test fun waitsGrowAfterThreeWrongEntries() {
        var account = Pins.withPin(plain, "1234")
        val waits = (1..6).map {
            val r = Pins.check(account, "0000", 1000L * it * 1000)
            assertFalse(r.ok); account = r.account; r.waitSeconds
        }
        assertEquals(listOf(0L, 0L, 30L, 60L, 300L, 300L), waits)
    }

    @Test fun lockedAccountRefusesEvenTheRightPin() {
        val failed = Pins.check(Pins.withPin(plain, "1234").copy(pinFails = 2), "0000", 1000).account
        val r = Pins.check(failed, "1234", 1010)
        assertFalse(r.ok); assertEquals(Pins.Error.Locked, r.error); assertEquals(20L, r.waitSeconds)
        assertTrue(Pins.check(failed, "1234", 1031).ok)
    }

    @Test fun defaultAvatarComesFromTheNameAndStaysInRange() {
        assertTrue(plain.avatarNumber in 1..Account.AVATAR_COUNT)
        assertEquals(7, plain.copy(avatar = 7).avatarNumber)
        assertEquals(plain.avatarNumber, plain.copy(avatar = 99).avatarNumber)
    }
}
