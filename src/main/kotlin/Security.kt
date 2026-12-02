package com.example

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.transactions.TransactionManager
import org.jetbrains.exposed.sql.transactions.transaction
import java.sql.Connection
import java.sql.Timestamp
import java.util.Calendar
import java.util.TimeZone

fun Application.configureSecurity() {

    install(Authentication) {

        jwt("auth-jwt") {

            realm = "Klexi API"

            verifier(JwtManager.verifier)

            validate { credential ->

                val usuarioId = credential.payload
                    .getClaim("usuarioId").asInt()

                val rolId = credential.payload
                    .getClaim("rolId").asInt()

                val tokenId = credential.payload.id

                if (
                    usuarioId == null ||
                    usuarioId <= 0 ||
                    rolId == null ||
                    rolId !in 1..4 ||
                    tokenId.isNullOrBlank() ||
                    tokenId.length != 36 ||
                    credential.payload.subject != usuarioId.toString()
                ) {
                    null
                } else {

                    val cuentaValida = transaction {

                        val conn = TransactionManager.current()
                            .connection.connection as Connection

                        conn.prepareStatement(
                            """
                            SELECT usuario_id
                            FROM usuarios
                            WHERE usuario_id = ?
                            AND rol_id = ?
                            AND estado_cuenta = 'activo'
                            AND NOT EXISTS (
                                SELECT 1
                                FROM tokens_revocados
                                WHERE token_id = ?
                            )
                            """.trimIndent()
                        ).use { stmt ->

                            stmt.setInt(1, usuarioId)
                            stmt.setInt(2, rolId)
                            stmt.setString(3, tokenId)

                            stmt.executeQuery().use { rs ->
                                rs.next()
                            }
                        }
                    }

                    if (cuentaValida) {
                        JWTPrincipal(credential.payload)
                    } else {
                        null
                    }
                }
            }

            challenge { _, _ ->

                call.respond(
                    HttpStatusCode.Unauthorized,
                    AuthResponse(
                        false,
                        "Token invalido, expirado, revocado o cuenta no autorizada"
                    )
                )
            }
        }
    }

    routing {

        authenticate("auth-jwt") {

            // VERIFICAR SESION

            get("/api/auth/me") {

                val principal = call.principal<JWTPrincipal>()!!

                call.respond(
                    AuthResponse(
                        exito = true,
                        mensaje = "Sesion autenticada correctamente",
                        usuarioId = principal.payload
                            .getClaim("usuarioId").asInt(),
                        rolId = principal.payload
                            .getClaim("rolId").asInt()
                    )
                )
            }

            // CERRAR SESION Y REVOCAR TOKEN

            post("/api/auth/logout") {

                val principal = call.principal<JWTPrincipal>()!!

                val tokenId = principal.payload.id

                val usuarioId = principal.payload
                    .getClaim("usuarioId").asInt()

                val expiracion = principal.payload.expiresAt

                if (
                    tokenId.isNullOrBlank() ||
                    usuarioId == null ||
                    expiracion == null
                ) {
                    call.respond(
                        HttpStatusCode.Unauthorized,
                        AuthResponse(
                            false,
                            "Sesion no valida"
                        )
                    )

                    return@post
                }

                try {

                    transaction {

                        val conn = TransactionManager.current()
                            .connection.connection as Connection

                        conn.prepareStatement(
                            """
                            INSERT INTO tokens_revocados (
                                token_id,
                                usuario_id,
                                fecha_expiracion
                            )
                            VALUES (?, ?, ?)
                            ON DUPLICATE KEY UPDATE
                                token_id = token_id
                            """.trimIndent()
                        ).use { stmt ->

                            stmt.setString(1, tokenId)
                            stmt.setInt(2, usuarioId)

                            stmt.setTimestamp(
                                3,
                                Timestamp(expiracion.time),
                                Calendar.getInstance(
                                    TimeZone.getTimeZone("UTC")
                                )
                            )

                            stmt.executeUpdate()
                        }
                    }

                    call.respond(
                        HttpStatusCode.OK,
                        AuthResponse(
                            true,
                            "Sesion cerrada correctamente"
                        )
                    )

                } catch (e: Exception) {

                    call.application.log.error(
                        "Error al revocar la sesion",
                        e
                    )

                    call.respond(
                        HttpStatusCode.InternalServerError,
                        AuthResponse(
                            false,
                            "No se pudo cerrar la sesion"
                        )
                    )
                }
            }

            // VERIFICAR PERMISOS DE ADMINISTRADOR

            get("/api/admin/verificar") {

                val principal = call.principal<JWTPrincipal>()!!

                val rolId = principal.payload
                    .getClaim("rolId").asInt()

                if (rolId != 4) {

                    call.respond(
                        HttpStatusCode.Forbidden,
                        AuthResponse(
                            false,
                            "No tienes permisos de administrador"
                        )
                    )

                } else {

                    call.respond(
                        AuthResponse(
                            true,
                            "Acceso de administrador autorizado"
                        )
                    )
                }
            }
        }
    }
}