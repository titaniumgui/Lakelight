package io.github.lakelight.backup

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.random.Random

class BackupCryptoTest {
    // Test value only; also used when trying backups on the test copy of the app.
    private val password = "lakelight-test-only".toCharArray()

    // Few iterations keep the tests quick; the app uses its much higher default.
    private fun seal(plain: ByteArray) = ByteArrayOutputStream().also { out ->
        BackupCrypto.encrypting(out, password, iterations = 1000).use { it.write(plain) }
    }.toByteArray()

    private fun open(sealed: ByteArray, with: CharArray = password) =
        BackupCrypto.decrypting(ByteArrayInputStream(sealed), with).use { it.readBytes() }

    private fun fails(sealed: ByteArray, with: CharArray = password) {
        assertThrows(BadBackup::class.java) { open(sealed, with) }
    }

    private val big = Random(1).nextBytes(200_000)

    @Test fun comesBackAtAnySize() = listOf(0, 1, 65_536, 65_537, 200_000).forEach {
        val plain = big.copyOf(it)
        assertArrayEquals(plain, open(seal(plain)))
    }

    @Test fun theContentIsNotReadableInTheFile() {
        val text = "my private note ".repeat(100).toByteArray()
        assertFalse(String(seal(text), Charsets.ISO_8859_1).contains("private"))
    }

    @Test fun wrongPasswordFails() = fails(seal(big), "something else".toCharArray())

    @Test fun anyChangedByteFails() {
        val sealed = seal(big)
        // Header salt, first chunk's flag, its content, and the very end.
        listOf(10, 24, 100, sealed.size - 1).forEach { at ->
            fails(sealed.copyOf().also { it[at] = (it[at] + 1).toByte() })
        }
    }

    @Test fun cuttingOffOrAddingFails() {
        val sealed = seal(big)
        fails(sealed.copyOf(sealed.size - 1))
        // Exactly the first chunk: a clean cut between chunks must still be noticed.
        fails(sealed.copyOf(24 + 5 + 65_536 + 16))
        fails(sealed + 0)
    }

    @Test fun recognisesItsOwnFiles() {
        assertTrue(BackupCrypto.isEncrypted(BufferedInputStream(ByteArrayInputStream(seal(big)))))
        assertFalse(BackupCrypto.isEncrypted(BufferedInputStream(ByteArrayInputStream("PK".toByteArray()))))
    }
}
