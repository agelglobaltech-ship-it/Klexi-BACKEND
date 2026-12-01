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

                if (
                    usuarioId == null ||
                    usuarioId <= 0 ||
                    rolId == null ||
                    rolId !in 1..4 ||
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
                            """.trimIndent()
                        ).use { stmt ->

                            stmt.setInt(1, usuarioId)
                            stmt.setInt(2, rolId)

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
                        "Token invalido, expirado o cuenta no autorizada"
                    )
                )
            }
        }
    }

    routing {

        authenticate("auth-jwt") {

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