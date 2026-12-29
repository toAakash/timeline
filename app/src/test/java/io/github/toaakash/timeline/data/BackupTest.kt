package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.backup.autoBackupName
import io.github.toaakash.timeline.backup.backupsToDelete
import io.github.toaakash.timeline.lock.shouldLock
import io.github.toaakash.timeline.lock.waitAfter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDateTime
import java.util.zip.ZipFile
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Protected files, the zip, automatic backup names and the lock's rules (F104, F108–F113). */
class BackupTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val password = "correct horse".toCharArray()

    private fun seal(data: ByteArray): ByteArray = ByteArrayOutputStream().also { out ->
        BackupCrypto.encrypting(out, password, iterations = 1_000).use { it.write(data) }
    }.toByteArray()

    private fun open(sealed: ByteArray, with: CharArray = password): ByteArray =
        ByteArrayOutputStream().also { BackupCrypto.decrypt(ByteArrayInputStream(sealed), with, it) }.toByteArray()

    @Test
    fun `a protected file opens with its password, whatever its size`() {
        val piece = 64 * 1024
        listOf(0, 1, piece - 1, piece, piece + 1, 2 * piece, 200_000).forEach { size ->
            val data = ByteArray(size) { (it * 31).toByte() }
            val sealed = seal(data)
            assertTrue(BackupCrypto.isProtected(sealed))
            assertArrayEquals("size $size", data, open(sealed))
        }
        assertFalse(BackupCrypto.isProtected("PK".toByteArray()))
    }

    @Test
    fun `a wrong password, a cut or a changed byte is refused`() {
        val sealed = seal(ByteArray(200_000) { it.toByte() })
        assertThrows(WrongPasswordException::class.java) { open(sealed, "wrong".toCharArray()) }
        val piece = 64 * 1024 + 16
        val header = sealed.size - (200_000 + 4 * 16)
        // Cut in the middle, exactly after a whole piece, and in the header.
        listOf(sealed.size - 1, header + piece, header + 2 * piece, header, 10).forEach { size ->
            assertThrows(java.io.IOException::class.java) { open(sealed.copyOf(size)) }
        }
        listOf(20, header + 5, sealed.size - 1).forEach { index ->
            val changed = sealed.copyOf().also { it[index] = (it[index] + 1).toByte() }
            assertThrows(java.io.IOException::class.java) { open(changed) }
        }
    }

    @Test
    fun `the same data never looks the same twice`() {
        assertFalse(seal(ByteArray(10)).contentEquals(seal(ByteArray(10))))
    }

    @Test
    fun `the zip holds the data, photos and voice notes`() {
        val photo = folder.newFile("a-1.jpg").apply { writeText("photo") }
        val voice = folder.newFile("v.m4a").apply { writeText("voice") }
        val archive = folder.newFile("out.zip")
        archive.outputStream().use {
            BundleArchive.write("{}", listOf(photo, photo, File("missing.jpg")), listOf(voice), it)
        }
        assertEquals("{}", BundleArchive.readJson(archive))
        ZipFile(archive).use { zip ->
            assertEquals(listOf("timeline.json", "images/a-1.jpg", "audio/v.m4a"), zip.entries().toList().map { it.name })
            val target = File(folder.root, "copy.jpg")
            assertTrue(BundleArchive.extract(zip, BundleArchive.Kind.Image, "a-1.jpg", target))
            assertEquals("photo", target.readText())
            listOf("missing.jpg", "../a-1.jpg", "a/b.jpg", "", ".jpg", "..").forEach {
                assertFalse(it, BundleArchive.extract(zip, BundleArchive.Kind.Image, it, File(folder.root, "no.jpg")))
            }
        }
    }

    @Test
    fun `only the oldest automatic backups are deleted`() {
        val start = LocalDateTime.of(2026, 12, 25, 3, 0)
        val names = (0L..6L).map { autoBackupName(start.plusDays(it), isProtected = it % 2 == 0L) }
        assertEquals("timeline-auto-20261225-030000.timeline", names[0])
        val others = listOf("timeline-all.zip", "holiday.jpg", "timeline-auto-20200101-000000.zip.txt")
        assertEquals(setOf(names[0], names[1]), backupsToDelete(names.shuffled() + others).toSet())
    }

    @Test
    fun `wrong PINs make the user wait longer each time`() {
        assertEquals(0L, waitAfter(4))
        assertEquals(30_000L, waitAfter(5))
        assertEquals(60_000L, waitAfter(6))
        assertEquals(3_600_000L, waitAfter(100))
    }

    @Test
    fun `the app locks after a minute out of sight`() {
        assertFalse(shouldLock(null, 1_000_000L))
        assertFalse(shouldLock(1_000L, 60_999L))
        assertTrue(shouldLock(1_000L, 61_000L))
    }
}
