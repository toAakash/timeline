package io.github.toaakash.timeline.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.content.edit
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyStore
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The keys of the timelines on this phone, by the timelines' IDs. */
interface ShareKeys {
    /** The keys of the timeline with [profileId], which are made the first time they are needed. */
    fun of(profileId: String): KeyPair

    fun all(): Map<String, KeyPair>
}

/**
 * Keeps the private keys sealed with a key in Android's own key store, so that a copy of the app's files is no use.
 * They are in no backup: after moving to a new phone, friends have to scan the code again.
 */
class PhoneShareKeys(context: Context) : ShareKeys {
    private val prefs = context.getSharedPreferences("share_keys", Context.MODE_PRIVATE)
    private val loaded = HashMap<String, KeyPair>()

    @Synchronized
    override fun of(profileId: String): KeyPair = loaded[profileId] ?: (load(profileId) ?: make(profileId)).also { loaded[profileId] = it }

    @Synchronized
    override fun all(): Map<String, KeyPair> =
        prefs.all.keys.mapNotNull { id -> (loaded[id] ?: load(id)?.also { loaded[id] = it })?.let { id to it } }.toMap()

    private fun make(profileId: String): KeyPair {
        val keys = ShareCrypto.newKeyPair()
        val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, sealingKey()) }
        val sealed = cipher.doFinal(keys.private.encoded)
        val text = listOf(keys.public.encoded, cipher.iv, sealed).joinToString(".") { Base64.getEncoder().encodeToString(it) }
        prefs.edit(commit = true) { putString(profileId, text) }
        return keys
    }

    /** Null if there are none, or if the phone lost the key they are sealed with. */
    private fun load(profileId: String): KeyPair? = runCatching {
        val (public, iv, sealed) = prefs.getString(profileId, null)?.split('.')?.map { Base64.getDecoder().decode(it) }
            ?: return null
        val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.DECRYPT_MODE, sealingKey(), GCMParameterSpec(128, iv)) }
        val private = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(cipher.doFinal(sealed)))
        KeyPair(ShareCrypto.decodeKey(Base64.getUrlEncoder().encodeToString(public)), private)
    }.getOrNull()

    private fun sealingKey(): SecretKey {
        val store = KeyStore.getInstance(STORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generateKey()
        }
    }

    private companion object {
        const val STORE = "AndroidKeyStore"
        const val ALIAS = "share_keys"
        const val TRANSFORM = "AES/GCM/NoPadding"
    }
}
