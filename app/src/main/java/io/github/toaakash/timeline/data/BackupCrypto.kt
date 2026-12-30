package io.github.toaakash.timeline.data

import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** The password was wrong, or the file was changed after it was written. The two can't be told apart. */
class WrongPasswordException : IOException("Wrong password or damaged file")

/**
 * Password protection for backups (F112): PBKDF2 turns the password into an AES-256 key, and the file is
 * sealed in 64 KB pieces with AES-GCM. Pieces are numbered and the last one is marked, so a file that was
 * cut short, reordered or changed doesn't open. The layout is in docs/bundle-format.md.
 */
object BackupCrypto {
    private val MAGIC = "TLBACKUP".toByteArray(Charsets.US_ASCII)
    private const val VERSION = 1
    const val ITERATIONS = 310_000
    private const val MAX_ITERATIONS = 5_000_000
    private const val SALT_BYTES = 16
    private const val PREFIX_BYTES = 7
    private const val PIECE = 64 * 1024
    private const val TAG_BYTES = 16
    private const val HEADER_BYTES = 8 + 1 + 4 + SALT_BYTES + PREFIX_BYTES

    /** Whether a file that starts with [start] is a protected backup. */
    fun isProtected(start: ByteArray): Boolean =
        start.size >= MAGIC.size && start.copyOf(MAGIC.size).contentEquals(MAGIC)

    /** A stream that seals what is written to it. Closing it seals the last piece and closes [out]. */
    fun encrypting(out: OutputStream, password: CharArray, iterations: Int = ITERATIONS): OutputStream {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val prefix = ByteArray(PREFIX_BYTES).also(random::nextBytes)
        val header = ByteBuffer.allocate(HEADER_BYTES)
            .put(MAGIC).put(VERSION.toByte()).putInt(iterations).put(salt).put(prefix).array()
        out.write(header)
        return sealing(out, keyFrom(password, salt, iterations), header, prefix)
    }

    /** Seals what is written to it with [key], after a [header] that the caller has written. Share files use it too. */
    internal fun sealing(out: OutputStream, key: SecretKeySpec, header: ByteArray, prefix: ByteArray): OutputStream =
        Sealer(out, key, header, prefix)

    /** Opens [input] into [out]. Throws [WrongPasswordException] if the password or the file is wrong. */
    fun decrypt(input: InputStream, password: CharArray, out: OutputStream) {
        val data = DataInputStream(input.buffered())
        val header = ByteArray(HEADER_BYTES).also(data::readFully)
        val fields = ByteBuffer.wrap(header)
        val magic = ByteArray(MAGIC.size).also(fields::get)
        if (!magic.contentEquals(MAGIC)) throw IOException("Not a protected backup")
        if (fields.get().toInt() != VERSION) throw IOException("From a newer version of the app")
        val iterations = fields.getInt()
        if (iterations !in 1..MAX_ITERATIONS) throw IOException("Damaged backup")
        val salt = ByteArray(SALT_BYTES).also(fields::get)
        val prefix = ByteArray(PREFIX_BYTES).also(fields::get)
        unsealing(data, keyFrom(password, salt, iterations), header, prefix, out)
    }

    /** Opens the pieces that [sealing] wrote. Throws [WrongPasswordException] if the key or the file is wrong. */
    internal fun unsealing(input: InputStream, key: SecretKeySpec, header: ByteArray, prefix: ByteArray, out: OutputStream) {
        val data = DataInputStream(input)
        var number = 0
        var piece = data.readPiece()
        while (true) {
            // Only the end of the file tells which piece is the last, so look one ahead.
            val next = if (piece.size == PIECE + TAG_BYTES) data.readPiece() else ByteArray(0)
            val last = next.isEmpty()
            try {
                out.write(cipher(Cipher.DECRYPT_MODE, key, header, prefix, number++, last).doFinal(piece))
            } catch (_: GeneralSecurityException) {
                throw WrongPasswordException()
            }
            if (last) return
            piece = next
        }
    }

    private fun DataInputStream.readPiece(): ByteArray {
        val buffer = ByteArray(PIECE + TAG_BYTES)
        var size = 0
        while (size < buffer.size) {
            val read = read(buffer, size, buffer.size - size)
            if (read < 0) break
            size += read
        }
        return buffer.copyOf(size)
    }

    private fun keyFrom(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        try {
            return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun cipher(mode: Int, key: SecretKeySpec, header: ByteArray, prefix: ByteArray, number: Int, last: Boolean): Cipher {
        val nonce = ByteBuffer.allocate(12).put(prefix).putInt(number).put(if (last) 1 else 0).array()
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, key, GCMParameterSpec(TAG_BYTES * 8, nonce))
            updateAAD(header)
        }
    }

    private class Sealer(
        private val out: OutputStream,
        private val key: SecretKeySpec,
        private val header: ByteArray,
        private val prefix: ByteArray,
    ) : OutputStream() {
        private val piece = ByteArray(PIECE)
        private var size = 0
        private var number = 0
        private var closed = false

        override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

        override fun write(b: ByteArray, off: Int, len: Int) {
            var from = off
            var left = len
            while (left > 0) {
                // A full piece waits until more arrives, because it might turn out to be the last.
                if (size == PIECE) seal(last = false)
                val count = minOf(left, PIECE - size)
                b.copyInto(piece, size, from, from + count)
                size += count
                from += count
                left -= count
            }
        }

        private fun seal(last: Boolean) {
            out.write(cipher(Cipher.ENCRYPT_MODE, key, header, prefix, number++, last).doFinal(piece, 0, size))
            size = 0
        }

        override fun close() {
            if (closed) return
            closed = true
            seal(last = true)
            out.close()
        }
    }
}
