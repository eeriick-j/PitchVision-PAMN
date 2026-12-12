package com.example.pitchvision.data.auth

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class PasswordHash(val hash: String, val salt: String)

/**
 * PBKDF2-HMAC-SHA256 with a random salt. Implemented with the JDK primitives so
 * it also works on API 24/25 and can be unit tested without Android.
 */
class PasswordHasher(
    private val iterations: Int = 120_000,
    private val saltLengthBytes: Int = 16,
    private val keyLengthBytes: Int = 32,
    private val secureRandom: SecureRandom = SecureRandom(),
) {
    init {
        require(iterations > 0) { "iterations must be positive" }
        require(saltLengthBytes > 0) { "saltLengthBytes must be positive" }
        require(keyLengthBytes > 0) { "keyLengthBytes must be positive" }
    }

    fun hash(password: String): PasswordHash {
        require(password.isNotEmpty()) { "password must not be empty" }
        val salt = ByteArray(saltLengthBytes).also(secureRandom::nextBytes)
        val derived = derive(password, salt)
        return PasswordHash(hash = derived.toHex(), salt = salt.toHex())
    }

    fun verify(password: String, hashHex: String, saltHex: String): Boolean {
        if (password.isEmpty()) return false
        val expected = hashHex.hexToBytesOrNull() ?: return false
        val salt = saltHex.hexToBytesOrNull() ?: return false
        if (expected.isEmpty()) return false
        val actual = derive(password, salt, expected.size)
        return MessageDigest.isEqual(expected, actual)
    }

    private fun derive(password: String, salt: ByteArray, lengthBytes: Int = keyLengthBytes): ByteArray {
        val mac = Mac.getInstance(ALGORITHM)
        mac.init(SecretKeySpec(password.toByteArray(Charsets.UTF_8), ALGORITHM))

        val hLen = mac.macLength
        val blockCount = (lengthBytes + hLen - 1) / hLen
        val output = ByteArray(blockCount * hLen)
        val blockIndex = ByteArray(4)

        for (block in 1..blockCount) {
            blockIndex[0] = (block ushr 24).toByte()
            blockIndex[1] = (block ushr 16).toByte()
            blockIndex[2] = (block ushr 8).toByte()
            blockIndex[3] = block.toByte()

            mac.update(salt)
            mac.update(blockIndex)
            var u = mac.doFinal()
            val t = u.copyOf()

            for (iteration in 1 until iterations) {
                u = mac.doFinal(u)
                for (i in t.indices) {
                    t[i] = (t[i].toInt() xor u[i].toInt()).toByte()
                }
            }
            System.arraycopy(t, 0, output, (block - 1) * hLen, hLen)
        }
        return output.copyOf(lengthBytes)
    }

    private companion object {
        const val ALGORITHM = "HmacSHA256"
    }
}

private fun ByteArray.toHex(): String = buildString(size * 2) {
    for (byte in this@toHex) {
        val value = byte.toInt() and 0xFF
        append(HEX[value shr 4])
        append(HEX[value and 0x0F])
    }
}

private fun String.hexToBytesOrNull(): ByteArray? {
    if (length % 2 != 0) return null
    return runCatching {
        ByteArray(length / 2) { index ->
            substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }.getOrNull()
}

private const val HEX = "0123456789abcdef"
