package app.aaral.vault

import app.aaral.vault.crypto.Argon2id
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test

/**
 * Reference vectors generated with argon2-cffi
 * (argon2.low_level.hash_secret_raw, type=Type.ID, version=19),
 * the reference Argon2 implementation.
 */
class Argon2idTest {

    private fun hex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    private fun check(
        password: ByteArray,
        salt: ByteArray,
        timeCost: Int,
        memoryKiB: Int,
        parallelism: Int,
        hashLen: Int,
        expectedHex: String,
    ) {
        val out = Argon2id.hash(password, salt, timeCost, memoryKiB, parallelism, hashLen)
        assertEquals(hashLen, out.size)
        assertEquals(expectedHex, hex(out))
    }

    @Test
    fun referenceVector() {
        check(
            password = "password".toByteArray(Charsets.UTF_8),
            salt = "somesalt12345678".toByteArray(Charsets.UTF_8),
            timeCost = 3,
            memoryKiB = 32768,
            parallelism = 1,
            hashLen = 32,
            expectedHex = "6a5ba67a85aee62c55d0ff43cbe67f454a78a98715074bf708f4571b08e79ab8",
        )
    }

    @Test
    fun smallParametersVector() {
        check(
            password = "password".toByteArray(Charsets.UTF_8),
            salt = "somesalt12345678".toByteArray(Charsets.UTF_8),
            timeCost = 1,
            memoryKiB = 64,
            parallelism = 1,
            hashLen = 32,
            expectedHex = "2a8bf2c64a9623c36221b9d54ec1c91ad59d6b4edac54aa825522e3e8b6a2027",
        )
    }

    @Test
    fun parallelismTwoVector() {
        check(
            password = "password".toByteArray(Charsets.UTF_8),
            salt = "somesalt12345678".toByteArray(Charsets.UTF_8),
            timeCost = 2,
            memoryKiB = 1024,
            parallelism = 2,
            hashLen = 32,
            expectedHex = "8d1390d7801dc612ca9579d9fd349fa7f3edcceb25955b45177d4ea72f2ba86e",
        )
    }

    @Test
    fun emptyPasswordShortHashVector() {
        check(
            password = ByteArray(0),
            salt = "12345678".toByteArray(Charsets.UTF_8),
            timeCost = 1,
            memoryKiB = 64,
            parallelism = 1,
            hashLen = 16,
            expectedHex = "cf2a6a4a87412ccc9cfec6f28b2fde94",
        )
    }

    @Test
    fun parallelismFourLongHashVector() {
        check(
            password = "hunter2".toByteArray(Charsets.UTF_8),
            salt = "0123456789abcdef".toByteArray(Charsets.UTF_8),
            timeCost = 3,
            memoryKiB = 4096,
            parallelism = 4,
            hashLen = 64,
            expectedHex = "35e3cce1ef9026295cdd07e5bdb9499283677f74b55e7b5c80b1fe5363b8a8a" +
                "cca46fc37f3af69c7d6a9a0f8893a3220ea3d449327be8c065bc45c60a5425d53",
        )
    }

    @Test
    fun unicodePasswordVector() {
        check(
            password = "গোপন-পিন-১২৩৪".toByteArray(Charsets.UTF_8),
            salt = "somesalt12345678".toByteArray(Charsets.UTF_8),
            timeCost = 2,
            memoryKiB = 256,
            parallelism = 2,
            hashLen = 48,
            expectedHex = "b86624b78bcf4691cbf98308cc69b7cda8ae159de40d90187de535c3c2564" +
                "f07d3dd37a6577fac9f2e885d005b54fa8f",
        )
    }

    @Test
    fun deterministicAndSaltSensitive() {
        val password = "123456".toByteArray(Charsets.UTF_8)
        val salt = ByteArray(16) { it.toByte() }
        val a = Argon2id.hash(password, salt, 1, 64, 1, 32)
        val b = Argon2id.hash(password, salt, 1, 64, 1, 32)
        assertArrayEquals(a, b)
        val otherSalt = ByteArray(16) { (it + 1).toByte() }
        val c = Argon2id.hash(password, otherSalt, 1, 64, 1, 32)
        assertFalse(a.contentEquals(c))
        // The caller's arrays must be left untouched.
        assertArrayEquals("123456".toByteArray(Charsets.UTF_8), password)
        assertArrayEquals(ByteArray(16) { it.toByte() }, salt)
    }

    @Test
    fun invalidParametersThrow() {
        val password = "password".toByteArray(Charsets.UTF_8)
        val salt = "somesalt12345678".toByteArray(Charsets.UTF_8)
        fun expectThrow(block: () -> Unit) {
            try {
                block()
                fail("expected IllegalArgumentException")
            } catch (e: IllegalArgumentException) {
                // expected
            }
        }
        expectThrow { Argon2id.hash(password, salt, 0, 64, 1, 32) }
        expectThrow { Argon2id.hash(password, salt, 1, 0, 1, 32) }
        expectThrow { Argon2id.hash(password, salt, 1, 64, 0, 32) }
        expectThrow { Argon2id.hash(password, salt, 1, 64, 1, 3) }
        expectThrow { Argon2id.hash(password, ByteArray(0), 1, 64, 1, 32) }
    }
}
