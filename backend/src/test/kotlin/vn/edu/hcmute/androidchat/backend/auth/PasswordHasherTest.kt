package vn.edu.hcmute.androidchat.backend.auth

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PasswordHasherTest {

    @Test
    fun hashesPasswordAndVerifiesCorrectly() {
        val password = "StrongPassword@123".toCharArray()
        val hash = PasswordHasher.hash(password)

        assertTrue(hash.startsWith("PBKDF2-HMAC-SHA256$210000$"))
        assertTrue(PasswordHasher.verify("StrongPassword@123".toCharArray(), hash))
        assertFalse(PasswordHasher.verify("WrongPassword@123".toCharArray(), hash))
    }

    @Test
    fun generatesUniqueSaltsForSamePassword() {
        val hash1 = PasswordHasher.hash("SamePassword!1".toCharArray())
        val hash2 = PasswordHasher.hash("SamePassword!1".toCharArray())

        assertNotEquals(hash1, hash2)
        assertTrue(PasswordHasher.verify("SamePassword!1".toCharArray(), hash1))
        assertTrue(PasswordHasher.verify("SamePassword!1".toCharArray(), hash2))
    }

    @Test
    fun rejectsMalformedHashes() {
        assertFalse(PasswordHasher.verify("pass".toCharArray(), "malformed_string"))
        assertFalse(PasswordHasher.verify("pass".toCharArray(), "PBKDF2-HMAC-SHA256\$210000\$bad_salt\$bad_hash"))
    }
}
