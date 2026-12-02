package com.example

import java.security.SecureRandom
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PasswordUtils {

    private const val ITERATIONS = 600000
    private const val KEY_LENGTH = 256
    private val random = SecureRandom()

    fun hash(password: String): String {
        val salt = ByteArray(16)
        random.nextBytes(salt)

        val hash = derive(password, salt, ITERATIONS)

        val encoder = Base64.getEncoder()

        return "$ITERATIONS:${encoder.encodeToString(salt)}:${encoder.encodeToString(hash)}"
    }

    fun verify(password: String, stored: String): Boolean {
        return try {
            val parts = stored.split(":")
            require(parts.size == 3)

            val iterations = parts[0].toInt()
            require(iterations == ITERATIONS)

            val decoder = Base64.getDecoder()
            val salt = decoder.decode(parts[1])
            val expected = decoder.decode(parts[2])

            val actual = derive(password, salt, iterations)

            MessageDigest.isEqual(expected, actual)
        } catch (e: Exception) {
            false
        }
    }

    private fun derive(
        password: String,
        salt: ByteArray,
        iterations: Int
    ): ByteArray {
        val spec = PBEKeySpec(
            password.toCharArray(),
            salt,
            iterations,
            KEY_LENGTH
        )

        return try {
            SecretKeyFactory
                .getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }
}
