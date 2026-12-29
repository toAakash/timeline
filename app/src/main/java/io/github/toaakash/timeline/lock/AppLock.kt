package io.github.toaakash.timeline.lock

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

const val MIN_PIN = 4
const val MAX_PIN = 12

/** How long the app can be out of sight before it locks: enough to pick a photo or a file. */
const val LOCK_AFTER_MILLIS = 60_000L

private const val FREE_TRIES = 5

/** How long to wait after [wrongTries] wrong PINs in a row (F110). It doubles each time, up to an hour. */
fun waitAfter(wrongTries: Int): Long =
    if (wrongTries < FREE_TRIES) 0L else (30_000L shl (wrongTries - FREE_TRIES).coerceAtMost(7)).coerceAtMost(3_600_000L)

/** Whether the app has to lock after being out of sight from [hiddenAt] to [now], on a clock that can't be set. */
fun shouldLock(hiddenAt: Long?, now: Long): Boolean = hiddenAt != null && now - hiddenAt >= LOCK_AFTER_MILLIS

/** A PIN turned into something that can be checked but not read back. */
internal fun hashPin(pin: String, salt: ByteArray): ByteArray {
    val spec = PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)
    return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
}

/** The app's own PIN and whether the phone's fingerprint or face can be used instead (F108). */
class AppLockStore(context: Context) {
    private val preferences = context.getSharedPreferences("app_lock", Context.MODE_PRIVATE)

    val isOn: Boolean get() = preferences.contains(HASH)

    var useBiometrics: Boolean
        get() = preferences.getBoolean(BIOMETRICS, true)
        set(value) = preferences.edit { putBoolean(BIOMETRICS, value) }

    /** Slow on purpose, so call it off the main thread. */
    fun setPin(pin: String) {
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        val hash = hashPin(pin, salt)
        preferences.edit(commit = true) {
            putString(SALT, salt.encoded())
            putString(HASH, hash.encoded())
            remove(WRONG_TRIES)
            remove(WAIT_UNTIL)
        }
    }

    fun turnOff() = preferences.edit(commit = true) { clear() }

    /** When the next try is allowed, by the phone's clock. */
    val waitUntil: Long
        get() {
            val until = preferences.getLong(WAIT_UNTIL, 0L)
            // A clock that was moved back must not lock the user out for longer than the wait itself.
            return until.coerceAtMost(System.currentTimeMillis() + waitAfter(preferences.getInt(WRONG_TRIES, 0)))
        }

    /** Checks a PIN and counts wrong ones. Slow on purpose, so call it off the main thread. */
    fun check(pin: String): Boolean {
        val now = System.currentTimeMillis()
        if (now < waitUntil) return false
        val salt = preferences.getString(SALT, null)?.decoded() ?: return true
        val hash = preferences.getString(HASH, null)?.decoded() ?: return true
        val right = MessageDigest.isEqual(hash, hashPin(pin, salt))
        preferences.edit(commit = true) {
            if (right) {
                remove(WRONG_TRIES)
                remove(WAIT_UNTIL)
            } else {
                val tries = preferences.getInt(WRONG_TRIES, 0) + 1
                putInt(WRONG_TRIES, tries)
                putLong(WAIT_UNTIL, now + waitAfter(tries))
            }
        }
        return right
    }

    private fun ByteArray.encoded(): String = Base64.encodeToString(this, Base64.NO_WRAP)

    private fun String.decoded(): ByteArray = Base64.decode(this, Base64.NO_WRAP)

    private companion object {
        const val SALT = "salt"
        const val HASH = "hash"
        const val BIOMETRICS = "biometrics"
        const val WRONG_TRIES = "wrong_tries"
        const val WAIT_UNTIL = "wait_until"
    }
}
