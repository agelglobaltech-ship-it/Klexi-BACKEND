
package com.example

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import java.util.Date
import java.util.UUID

object JwtManager {

    private const val ISSUER = "klexi-backend"
    private const val AUDIENCE = "klexi-users"
    private const val EXPIRATION = 3600000L

    private val secret: String by lazy {
        val value = System.getenv("JWT_SECRET")
            ?: error("JWT_SECRET no configurado")

        require(value.length >= 32) {
            "JWT_SECRET demasiado corto"
        }

        value
    }

    private val algorithm by lazy {
        Algorithm.HMAC256(secret)
    }

    fun generateToken(usuarioId: Int, rolId: Int): String {

        val now = System.currentTimeMillis()

        return JWT.create()
            .withJWTId(UUID.randomUUID().toString())
            .withIssuer(ISSUER)
            .withAudience(AUDIENCE)
            .withSubject(usuarioId.toString())
            .withClaim("usuarioId", usuarioId)
            .withClaim("rolId", rolId)
            .withIssuedAt(Date(now))
            .withExpiresAt(Date(now + EXPIRATION))
            .sign(algorithm)
    }

    val verifier by lazy {
        JWT.require(algorithm)
            .withIssuer(ISSUER)
            .withAudience(AUDIENCE)
            .withClaimPresence("exp")
            .withClaimPresence("jti")
            .build()
    }
}
