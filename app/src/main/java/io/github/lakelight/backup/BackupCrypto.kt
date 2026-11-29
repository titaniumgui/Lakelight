package io.github.lakelight.backup

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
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

/**
 * Password encryption for backup files, using only what Android provides.
 *
 * Layout: "LKB1", iteration count, 16 byte salt, then chunks of [last flag][length][data].
 * The key comes from the password by PBKDF2-HMAC-SHA256. Each chunk is sealed with
 * AES-256-GCM; its nonce holds the chunk number and the last flag, and the header is
 * authenticated with every chunk. So changing, reordering or cutting off anything is
 * detected, and large backups never have to fit in memory at once.
 */
object BackupCrypto {
    const val MIN_PASSWORD = 8
    private const val ITERATIONS = 600_000
    private const val CHUNK = 64 * 1024
    private const val TAG_BYTES = 16
    private const val SALT_BYTES = 16
    private val MAGIC = "LKB1".toByteArray()

    private const val WRONG = "Wrong password, or the file is damaged."

    /** True if the stream starts like an encrypted backup. Leaves the stream where it was. */
    fun isEncrypted(input: InputStream): Boolean {
        require(input.markSupported())
        input.mark(MAGIC.size)
        val start = ByteArray(MAGIC.size)
        var read = 0
        while (read < start.size) {
            val count = input.read(start, read, start.size - read)
            if (count < 0) break
            read += count
        }
        input.reset()
        return start.contentEquals(MAGIC)
    }

    private fun key(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        try {
            return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun cipher(mode: Int, key: SecretKeySpec, header: ByteArray, number: Int, last: Boolean): Cipher {
        val nonce = ByteBuffer.allocate(12).putInt(7, number).also { it.put(11, if (last) 1 else 0) }.array()
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, key, GCMParameterSpec(TAG_BYTES * 8, nonce))
            updateAAD(header)
        }
    }

    /** Everything written is encrypted. Closing writes the last chunk, so it must be closed. */
    fun encrypting(output: OutputStream, password: CharArray, iterations: Int = ITERATIONS): OutputStream {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val header = ByteBuffer.allocate(MAGIC.size + 4 + SALT_BYTES).put(MAGIC).putInt(iterations).put(salt).array()
        val key = key(password, salt, iterations)
        val data = DataOutputStream(output)
        data.write(header)

        return object : OutputStream() {
            private val buffer = ByteArray(CHUNK)
            private var used = 0
            private var number = 0
            private var closed = false

            private fun seal(last: Boolean) {
                val sealed = cipher(Cipher.ENCRYPT_MODE, key, header, number++, last).doFinal(buffer, 0, used)
                data.writeBoolean(last)
                data.writeInt(sealed.size)
                data.write(sealed)
                used = 0
            }

            override fun write(value: Int) = write(byteArrayOf(value.toByte()), 0, 1)

            override fun write(bytes: ByteArray, offset: Int, length: Int) {
                var from = offset
                var left = length
                while (left > 0) {
                    // A full buffer is only sealed once it is known that more follows.
                    if (used == CHUNK) seal(last = false)
                    val take = minOf(left, CHUNK - used)
                    bytes.copyInto(buffer, used, from, from + take)
                    used += take
                    from += take
                    left -= take
                }
            }

            override fun close() {
                if (closed) return
                closed = true
                data.use { seal(last = true) }
            }
        }
    }

    /** Reading fails with [BadBackup] for a wrong password or any change to the file. */
    fun decrypting(input: InputStream, password: CharArray): InputStream {
        val data = DataInputStream(input)
        val header = ByteArray(MAGIC.size + 4 + SALT_BYTES)
        try {
            data.readFully(header)
        } catch (e: EOFException) {
            throw BadBackup(WRONG)
        }
        val parsed = ByteBuffer.wrap(header)
        val magic = ByteArray(MAGIC.size).also { parsed.get(it) }
        val iterations = parsed.int
        val salt = ByteArray(SALT_BYTES).also { parsed.get(it) }
        // The count comes from the file, so keep a hostile one from stalling the phone.
        if (!magic.contentEquals(MAGIC) || iterations !in 1_000..5_000_000) throw BadBackup(WRONG)
        val key = key(password, salt, iterations)

        return object : InputStream() {
            private var chunk = ByteArray(0)
            private var position = 0
            private var number = 0
            private var finished = false

            private fun fill(): Boolean {
                while (position == chunk.size) {
                    if (finished) return false
                    try {
                        val last = data.readBoolean()
                        val length = data.readInt()
                        if (length !in TAG_BYTES..CHUNK + TAG_BYTES) throw BadBackup(WRONG)
                        val sealed = ByteArray(length).also { data.readFully(it) }
                        chunk = cipher(Cipher.DECRYPT_MODE, key, header, number++, last).doFinal(sealed)
                        position = 0
                        finished = last
                        if (last && data.read() != -1) throw BadBackup(WRONG)
                    } catch (e: EOFException) {
                        throw BadBackup(WRONG)
                    } catch (e: GeneralSecurityException) {
                        throw BadBackup(WRONG)
                    }
                }
                return true
            }

            override fun read(): Int = if (fill()) chunk[position++].toInt() and 0xFF else -1

            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                if (length == 0) return 0
                if (!fill()) return -1
                val take = minOf(length, chunk.size - position)
                chunk.copyInto(bytes, offset, position, position + take)
                position += take
                return take
            }

            override fun close() = data.close()
        }
    }
}
