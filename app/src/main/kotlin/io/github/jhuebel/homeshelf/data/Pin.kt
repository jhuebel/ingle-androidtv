package io.github.jhuebel.homeshelf.data

import java.security.MessageDigest
import java.util.UUID

/**
 * Optional per-user PIN. Only a salted hash is stored. It keeps household members out of each
 * other's books; four digits would not resist someone who extracted the storage.
 */
object Pins {
    enum class Error { BadPin, Locked }

    class Check(val account: Account, val ok: Boolean, val error: Error? = null, val waitSeconds: Long = 0)

    fun isValid(pin: String) = pin.length == 4 && pin.all { it in '0'..'9' }

    fun hash(pin: String, salt: String): String =
        MessageDigest.getInstance("SHA-256").digest("$salt:$pin".toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun hasPin(account: Account) = account.pinHash.isNotEmpty()

    fun withPin(account: Account, pin: String): Account {
        val salt = UUID.randomUUID().toString()
        return account.copy(pinSalt = salt, pinHash = hash(pin, salt), pinFails = 0, pinLockUntil = 0)
    }

    fun withoutPin(account: Account) =
        account.copy(pinSalt = "", pinHash = "", pinFails = 0, pinLockUntil = 0)

    /** Seconds to wait after this many wrong entries in a row. */
    fun delaySeconds(fails: Int): Long = when {
        fails < 3 -> 0
        fails == 3 -> 30
        fails == 4 -> 60
        else -> 300
    }

    /** Check a PIN, recording a failure on the returned account. [now] is in seconds. */
    fun check(account: Account, pin: String, now: Long): Check {
        if (!hasPin(account)) return Check(account, true)
        if (now < account.pinLockUntil) return Check(account, false, Error.Locked, account.pinLockUntil - now)
        if (hash(pin, account.pinSalt) == account.pinHash) {
            return Check(account.copy(pinFails = 0, pinLockUntil = 0), true)
        }
        val fails = account.pinFails + 1
        val delay = delaySeconds(fails)
        return Check(account.copy(pinFails = fails, pinLockUntil = now + delay), false, Error.BadPin, delay)
    }
}
