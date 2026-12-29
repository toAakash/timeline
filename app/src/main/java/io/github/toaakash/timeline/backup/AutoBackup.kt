package io.github.toaakash.timeline.backup

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.annotation.StringRes
import androidx.core.content.edit
import io.github.toaakash.timeline.R
import java.security.KeyStore
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class BackupFrequency(@param:StringRes val label: Int, val days: Int) {
    Off(R.string.auto_backup_off, 0),
    Daily(R.string.auto_backup_daily, 1),
    Weekly(R.string.auto_backup_weekly, 7),
}

/** The automatic backup's settings and how the last one went (F113). */
data class AutoBackupState(
    val frequency: BackupFrequency = BackupFrequency.Off,
    val folder: Uri? = null,
    val hasPassword: Boolean = false,
    val lastAt: Long? = null,
    val lastWorked: Boolean = true,
) {
    val isOn: Boolean get() = frequency != BackupFrequency.Off && folder != null
}

/**
 * Keeps the automatic backup's settings. The password has to be on the phone for a backup to run on its
 * own, so it is stored sealed with a key that the phone's keystore never gives out.
 */
class AutoBackupStore(context: Context) {
    private val preferences = context.getSharedPreferences("auto_backup", Context.MODE_PRIVATE)

    fun load(): AutoBackupState = AutoBackupState(
        frequency = BackupFrequency.entries.find { it.name == preferences.getString(FREQUENCY, null) }
            ?: BackupFrequency.Off,
        folder = preferences.getString(FOLDER, null)?.let(Uri::parse),
        hasPassword = preferences.contains(PASSWORD),
        lastAt = preferences.getLong(LAST_AT, 0L).takeIf { it > 0L },
        lastWorked = preferences.getBoolean(LAST_WORKED, true),
    )

    fun setFrequency(frequency: BackupFrequency) = preferences.edit { putString(FREQUENCY, frequency.name) }

    fun setFolder(folder: Uri) = preferences.edit { putString(FOLDER, folder.toString()) }

    fun setResult(at: Long, worked: Boolean) = preferences.edit {
        // A failure keeps the time of the last backup that worked.
        if (worked) putLong(LAST_AT, at)
        putBoolean(LAST_WORKED, worked)
    }

    /** Null or empty turns the protection off. */
    fun setPassword(password: String?) {
        if (password.isNullOrEmpty()) return preferences.edit { remove(PASSWORD) }
        val cipher = Cipher.getInstance(CIPHER).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val sealed = cipher.iv + cipher.doFinal(password.toByteArray())
        preferences.edit { putString(PASSWORD, Base64.encodeToString(sealed, Base64.NO_WRAP)) }
    }

    /** The password, or null if there is none. Throws if there is one that can't be read any more. */
    fun password(): CharArray? {
        val sealed = Base64.decode(preferences.getString(PASSWORD, null) ?: return null, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, sealed, 0, IV_BYTES))
        return String(cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)).toCharArray()
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getKey(KEY, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply {
            init(
                KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()
    }

    private companion object {
        const val FREQUENCY = "frequency"
        const val FOLDER = "folder"
        const val PASSWORD = "password"
        const val LAST_AT = "last_at"
        const val LAST_WORKED = "last_worked"
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY = "auto_backup_password"
        const val CIPHER = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
    }
}

/** How many automatic backups stay in the folder. */
const val BACKUPS_KEPT = 5

private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
private val OWN_NAME = Regex("timeline-auto-\\d{8}-\\d{6}\\.(zip|timeline)")

fun autoBackupName(at: LocalDateTime, isProtected: Boolean): String =
    "timeline-auto-${at.format(STAMP)}.${if (isProtected) "timeline" else "zip"}"

/** The automatic backups to delete so that the newest [keep] stay. Other files are never on the list. */
fun backupsToDelete(names: List<String>, keep: Int = BACKUPS_KEPT): List<String> =
    names.filter(OWN_NAME::matches).sortedByDescending { it.substringBeforeLast('.') }.drop(keep)
