package com.example.pitchvision.data.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordHasherTest {

    // Lower iterations keep the unit tests fast while exercising the same code path.
    private val hasher = PasswordHasher(iterations = 1_000)

    @Test
    fun `hash produces lowercase hex salt and hash`() {
        val result = hasher.hash("pitch2026")

        assertEquals(32, result.salt.length) // 16 bytes
        assertEquals(64, result.hash.length) // 32 bytes
        assertTrue(result.salt.all { it in '0'..'9' || it in 'a'..'f' })
        assertTrue(result.hash.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun `verify accepts the origin password only`() {
        val stored = hasher.hash("pitch2026")

        assertTrue(hasher.verify("pitch2026", stored.hash, stored.salt))
        assertFalse(hasher.verify("pitch2027", stored.hash, stored.salt))
        assertFalse(hasher.verify("Pitch2026", stored.hash, stored.salt))
        assertFalse(hasher.verify("", stored.hash, stored.salt))
    }

    @Test
    fun `salt is random so equal passwords produce different hashes`() {
        val first = hasher.hash("pitch2026")
        val second = hasher.hash("pitch2026")

        assertNotEquals(first.salt, second.salt)
        assertNotEquals(first.hash, second.hash)
        assertTrue(hasher.verify("pitch2026", first.hash, first.salt))
        assertTrue(hasher.verify("pitch2026", second.hash, second.salt))
    }

    @Test
    fun `malformed stored values never verify`() {
        val stored = hasher.hash("pitch2026")

        assertFalse(hasher.verify("pitch2026", "not-hex", stored.salt))
        assertFalse(hasher.verify("pitch2026", stored.hash, "not-hex"))
        assertFalse(hasher.verify("pitch2026", "", stored.salt))
        assertFalse(hasher.verify("pitch2026", stored.hash, ""))
        assertFalse(hasher.verify("pitch2026", "abc", stored.salt))
    }

    @Test
    fun `verify works with a hash of any supported length`() {
        val shortHasher = PasswordHasher(iterations = 2_000, keyLengthBytes = 16)
        val stored = shortHasher.hash("pitch2026")

        assertEquals(32, stored.hash.length)
        assertTrue(shortHasher.verify("pitch2026", stored.hash, stored.salt))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `iterations must be positive`() {
        PasswordHasher(iterations = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `hash rejects an empty password`() {
        hasher.hash("")
    }
}
