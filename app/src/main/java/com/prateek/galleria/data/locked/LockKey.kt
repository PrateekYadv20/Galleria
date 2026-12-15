package com.prateek.galleria.data.locked

import android.content.Context
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * The Lock Folder's password. Only a salted, slow hash of it is kept (PBKDF2, in Galleria's
 * private preferences), never the password itself. Also remembers whether fingerprint or face
 * unlock is on, and slows down guessing after a few wrong tries.
 */
class LockKey(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Whether a PIN or pattern has been set (the Lock Folder is set up). */
    val isSet: Boolean get() = prefs.contains(KEY_HASH)

    /** What unlocks it; an older text password from before PINs and patterns reads as [LockType.PASSWORD]. */
    val type: LockType
        get() = prefs.getString(KEY_TYPE, null)?.let { name -> LockType.entries.firstOrNull { it.name == name } } ?: LockType.PASSWORD

    var biometric: Boolean
        get() = prefs.getBoolean(KEY_BIOMETRIC, false)
        set(value) {
            prefs.edit().putBoolean(KEY_BIOMETRIC, value).apply()
        }

    /**
     * Saves [secret] (the PIN's digits, or the pattern's boxes like "0,1,2,4") as the new one, of
     * [type]. Slow on purpose: call it off the main thread.
     */
    fun set(secret: String, type: LockType) {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        prefs.edit()
            .putString(KEY_TYPE, type.name)
            .putString(KEY_SALT, salt.encode())
            .putString(KEY_HASH, hash(secret, salt, ITERATIONS).encode())
            .putInt(KEY_ITERATIONS, ITERATIONS)
            .putInt(KEY_FAILURES, 0)
            .putLong(KEY_LOCKED_UNTIL, 0)
            .apply()
    }

    /** Whether [password] is the one set. Slow on purpose: call it off the main thread. */
    fun check(password: String): Boolean {
        val salt = prefs.getString(KEY_SALT, null)?.decode() ?: return false
        val expected = prefs.getString(KEY_HASH, null)?.decode() ?: return false
        val iterations = prefs.getInt(KEY_ITERATIONS, ITERATIONS)
        val ok = MessageDigest.isEqual(hash(password, salt, iterations), expected)
        // (A PIN or a pattern goes through here as its text, the same way.)
        if (ok) {
            prefs.edit().putInt(KEY_FAILURES, 0).putLong(KEY_LOCKED_UNTIL, 0).apply()
        } else {
            val failures = prefs.getInt(KEY_FAILURES, 0) + 1
            val wait = waitAfter(failures)
            prefs.edit()
                .putInt(KEY_FAILURES, failures)
                .putLong(KEY_LOCKED_UNTIL, if (wait > 0) System.currentTimeMillis() + wait else 0)
                .apply()
        }
        return ok
    }

    /** How long (ms) before another password can be tried; 0 when it can be now. */
    fun waitMs(now: Long = System.currentTimeMillis()): Long =
        (prefs.getLong(KEY_LOCKED_UNTIL, 0) - now).coerceAtLeast(0)

    companion object {
        private const val PREFS = "lock_folder"
        private const val KEY_SALT = "salt"
        private const val KEY_HASH = "hash"
        private const val KEY_ITERATIONS = "iterations"
        private const val KEY_BIOMETRIC = "biometric"
        private const val KEY_TYPE = "type"
        private const val KEY_FAILURES = "failures"
        private const val KEY_LOCKED_UNTIL = "locked_until"
        private const val SALT_BYTES = 16
        private const val ITERATIONS = 120_000
        private const val KEY_BITS = 256

        /** Digits in a Lock Folder PIN. */
        const val PIN_LENGTH = 4

        /** Fewest boxes a pattern connects. */
        const val MIN_PATTERN = 4

        /** Wrong tries allowed before each further one has to wait. */
        private const val FREE_TRIES = 5

        fun hash(password: String, salt: ByteArray, iterations: Int): ByteArray {
            val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
            return try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        }

        /** The wait after [failures] wrong tries in a row: none for the first few, then 30 s, doubling to 10 min. */
        fun waitAfter(failures: Int): Long {
            if (failures < FREE_TRIES) return 0
            val steps = (failures - FREE_TRIES).coerceAtMost(5)
            return (30_000L shl steps).coerceAtMost(600_000L)
        }

        private fun ByteArray.encode(): String = Base64.encodeToString(this, Base64.NO_WRAP)
        private fun String.decode(): ByteArray = Base64.decode(this, Base64.NO_WRAP)
    }
}

/**
 * Whether the Lock Folder is open right now. Unlocked once, it stays open while Galleria is in
 * use (leaving it and coming back doesn't ask again); it closes when Galleria goes to the
 * background (home, recent apps, screen off) or with "Lock now".
 */
object LockSession {
    var unlocked: Boolean by mutableStateOf(false)
        private set

    /**
     * Set while Android's own question about deleting the originals is up (it covers Galleria,
     * which would otherwise count as "left" and lock in the middle of a move).
     */
    var awaitingSystemDialog: Boolean = false

    fun unlock() {
        unlocked = true
    }

    fun lock() {
        unlocked = false
    }
}

/** What unlocks Lock Folder: a 4-digit PIN, a pattern, or (set before those) a text password. */
enum class LockType { PIN, PATTERN, PASSWORD }
