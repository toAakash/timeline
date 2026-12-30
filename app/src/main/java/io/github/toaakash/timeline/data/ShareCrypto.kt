package io.github.toaakash.timeline.data

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** None of the keys on this phone opens the file: it was made for someone else. */
class NotForThisPhoneException : IOException("The file is for someone else")

/**
 * Locks a share file so that only the chosen people can open it (F150), and signs it so that they know who it is
 * from. The content is sealed with a key of its own, like a protected backup. That key is wrapped once for each
 * recipient, with ECDH on P-256 and AES-GCM. The layout is in docs/share-format.md.
 */
object ShareCrypto {
    private val MAGIC = "TLSHARE1".toByteArray(Charsets.US_ASCII)
    private const val CURVE = "secp256r1"
    private const val PREFIX_BYTES = 7
    private const val KEY_BYTES = 32
    private const val WRAPPED_BYTES = KEY_BYTES + 16
    private const val KEY_ID_BYTES = 8
    private const val MAX_RECIPIENTS = 200
    private const val MAX_PUBLIC_KEY = 200
    private const val MAX_SIGNATURE = 200

    fun newKeyPair(): KeyPair =
        KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec(CURVE)) }.generateKeyPair()

    /** A public key as the text that a profile code holds. */
    fun encodeKey(key: PublicKey): String = Base64.getUrlEncoder().withoutPadding().encodeToString(key.encoded)

    /** The key in [text], or null if it isn't one on the right curve. */
    fun decodeKey(text: String): PublicKey? = runCatching { publicKey(Base64.getUrlDecoder().decode(text)) }.getOrNull()

    private fun publicKey(bytes: ByteArray): PublicKey {
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes)) as ECPublicKey
        if (key.params.order != (REFERENCE.public as ECPublicKey).params.order) throw GeneralSecurityException("Wrong curve")
        return key
    }

    private val REFERENCE: KeyPair by lazy(::newKeyPair)

    /** Writes [content] to [file], locked for [recipients] and signed by [sender]. */
    fun write(content: (OutputStream) -> Unit, recipients: List<PublicKey>, sender: PrivateKey, file: File) {
        require(recipients.isNotEmpty() && recipients.size <= MAX_RECIPIENTS) { "Between 1 and $MAX_RECIPIENTS recipients" }
        val random = SecureRandom()
        val contentKey = ByteArray(KEY_BYTES).also(random::nextBytes)
        val prefix = ByteArray(PREFIX_BYTES).also(random::nextBytes)
        val header = ByteArrayOutputStream().also { bytes ->
            DataOutputStream(bytes).apply {
                write(MAGIC)
                write(prefix)
                writeShort(recipients.size)
                recipients.forEach { recipient ->
                    val once = newKeyPair()
                    write(keyId(recipient))
                    writeShort(once.public.encoded.size)
                    write(once.public.encoded)
                    val wrapping = wrappingKey(once.private, recipient, once.public, recipient)
                    write(wrapCipher(Cipher.ENCRYPT_MODE, wrapping).doFinal(contentKey))
                }
            }
        }.toByteArray()

        file.outputStream().buffered().use { out ->
            out.write(header)
            BackupCrypto.sealing(NotClosing(out), SecretKeySpec(contentKey, "AES"), header, prefix).use(content)
        }
        val signature = Signature.getInstance("SHA256withECDSA").run {
            initSign(sender)
            file.inputStream().use { it.eachPart(Long.MAX_VALUE) { bytes, size -> update(bytes, 0, size) } }
            sign()
        }
        java.io.FileOutputStream(file, true).use { DataOutputStream(it).run { write(signature); writeShort(signature.size) } }
    }

    /** Whether [file] looks like a share file. */
    fun isShare(file: File): Boolean = file.inputStream().use { input ->
        val start = ByteArray(MAGIC.size)
        runCatching { DataInputStream(input).readFully(start) }.isSuccess && start.contentEquals(MAGIC)
    }

    /**
     * Unlocks [file] into [out] with one of the keys in [mine], given by the ID of the timeline they belong to.
     * The signature is not checked here, because the sender's key is in the content: see [isSignedBy].
     *
     * @return the ID of the timeline it was for.
     */
    fun open(file: File, mine: Map<String, KeyPair>, out: OutputStream): String {
        val header = ByteArrayOutputStream()
        file.inputStream().buffered().use { input ->
            val data = DataInputStream(input)
            val copy = DataOutputStream(header)
            fun read(size: Int) = ByteArray(size).also(data::readFully).also(copy::write)
            fun readSize(max: Int) = data.readUnsignedShort().also { if (it !in 1..max) throw IOException("Damaged share file") }.also(copy::writeShort)

            if (!read(MAGIC.size).contentEquals(MAGIC)) throw IOException("Not a share file")
            val prefix = read(PREFIX_BYTES)
            var found: Pair<String, ByteArray>? = null
            repeat(readSize(MAX_RECIPIENTS)) {
                val id = read(KEY_ID_BYTES)
                val once = read(readSize(MAX_PUBLIC_KEY))
                val wrapped = read(WRAPPED_BYTES)
                if (found == null) {
                    mine.entries.firstOrNull { keyId(it.value.public).contentEquals(id) }?.let { (owner, keys) ->
                        try {
                            val sender = publicKey(once)
                            val wrapping = wrappingKey(keys.private, sender, sender, keys.public)
                            found = owner to wrapCipher(Cipher.DECRYPT_MODE, wrapping).doFinal(wrapped)
                        } catch (error: GeneralSecurityException) {
                            throw IOException("Damaged share file", error)
                        }
                    }
                }
            }
            val (owner, contentKey) = found ?: throw NotForThisPhoneException()
            val headerBytes = header.toByteArray()
            val sealedBytes = file.length() - headerBytes.size - signatureBytes(file)
            if (sealedBytes <= 0) throw IOException("Damaged share file")
            BackupCrypto.unsealing(FirstBytes(input, sealedBytes), SecretKeySpec(contentKey, "AES"), headerBytes, prefix, out)
            return owner
        }
    }

    /** Whether all of [file] was signed with the private key that belongs to [key]. */
    fun isSignedBy(file: File, key: PublicKey): Boolean = runCatching {
        val trailer = signatureBytes(file)
        val signed = file.length() - trailer
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            file.inputStream().use { input ->
                input.eachPart(signed) { bytes, size -> update(bytes, 0, size) }
                val signature = ByteArray(trailer - 2)
                DataInputStream(input).readFully(signature)
                verify(signature)
            }
        }
    }.getOrDefault(false)

    /** The size of the signature at the end of [file], with the two bytes that say how long it is. */
    private fun signatureBytes(file: File): Int = java.io.RandomAccessFile(file, "r").use {
        if (it.length() < 2) throw IOException("Damaged share file")
        it.seek(it.length() - 2)
        val size = it.readUnsignedShort()
        if (size !in 1..MAX_SIGNATURE || size + 2 > it.length()) throw IOException("Damaged share file")
        size + 2
    }

    private fun keyId(key: PublicKey): ByteArray =
        java.security.MessageDigest.getInstance("SHA-256").digest(key.encoded).copyOf(KEY_ID_BYTES)

    /** HKDF with SHA-256 over the shared secret, bound to both public keys. The key is used once only. */
    private fun wrappingKey(own: PrivateKey, other: PublicKey, once: PublicKey, recipient: PublicKey): SecretKeySpec {
        val secret = KeyAgreement.getInstance("ECDH").run {
            init(own)
            doPhase(other, true)
            generateSecret()
        }
        fun hmac(key: ByteArray, vararg parts: ByteArray) = Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key, "HmacSHA256"))
            parts.forEach(::update)
            doFinal()
        }
        val extracted = hmac(MAGIC, secret)
        return SecretKeySpec(hmac(extracted, once.encoded, recipient.encoded, byteArrayOf(1)), "AES")
    }

    private fun wrapCipher(mode: Int, key: SecretKeySpec): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, key, GCMParameterSpec(128, ByteArray(12))) }

    /** Hands over up to [limit] bytes, a part at a time. */
    private fun InputStream.eachPart(limit: Long, use: (ByteArray, Int) -> Unit) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var left = limit
        while (left > 0) {
            val read = read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
            if (read < 0) return
            use(buffer, read)
            left -= read
        }
    }

    private class NotClosing(private val out: OutputStream) : OutputStream() {
        override fun write(b: Int) = out.write(b)
        override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
        override fun close() = out.flush()
    }

    private class FirstBytes(input: InputStream, private var left: Long) : FilterInputStream(input) {
        override fun read(): Int = if (left <= 0) -1 else super.read().also { if (it >= 0) left-- }
        override fun read(b: ByteArray, off: Int, len: Int): Int =
            if (left <= 0) -1 else super.read(b, off, minOf(len.toLong(), left).toInt()).also { if (it > 0) left -= it }
    }
}
