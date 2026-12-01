
package com.example

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.plugins.ratelimit.*
import org.jetbrains.exposed.sql.transactions.TransactionManager
import org.jetbrains.exposed.sql.transactions.transaction
import java.sql.Connection
import java.sql.Statement

fun Application.configureRouting() {
    DatabaseFactory.init()

    routing {

        get("/") {
            call.respondText(
                "Servidor Klexi funcionando correctamente"
            )
        }

        route("/api/auth") {

            // REGISTRO DE ADULTOS

            post("/registro-adulto") {
                val req = call.receive<RegistroAdultoRequest>()

                if (
                    req.rangoId !in 5..7 ||
                    req.nombreCompleto.isBlank() ||
                    req.nombreUsuario.isBlank() ||
                    req.correoElectronico.isBlank() ||
                    req.contrasena.length !in 12..128
                ) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        AuthResponse(false, "Datos invalidos")
                    )
                    return@post
                }

                try {
                    val hash = PasswordUtils.hash(req.contrasena)

                    val nuevoId = transaction {

                        val conn = TransactionManager.current()
                            .connection.connection as Connection

                        val id = conn.prepareStatement(
                            """
                            INSERT INTO usuarios
                            (rol_id, nombre_completo, nombre_usuario,
                            correo_electronico, contrasena)
                            VALUES (1, ?, ?, ?, ?)
                            """.trimIndent(),
                            Statement.RETURN_GENERATED_KEYS
                        ).use { stmt ->

                            stmt.setString(1, req.nombreCompleto.trim())
                            stmt.setString(2, req.nombreUsuario.trim())
                            stmt.setString(3, req.correoElectronico.trim())
                            stmt.setString(4, hash)

                            stmt.executeUpdate()

                            stmt.generatedKeys.use { keys ->
                                check(keys.next())
                                keys.getInt(1)
                            }
                        }

                        conn.prepareStatement(
                            """
                            INSERT INTO perfiles_pacientes
                            (paciente_id, rango_id)
                            VALUES (?, ?)
                            """.trimIndent()
                        ).use { stmt ->

                            stmt.setInt(1, id)
                            stmt.setInt(2, req.rangoId)
                            stmt.executeUpdate()
                        }

                        id
                    }

                    call.respond(
                        HttpStatusCode.Created,
                        AuthResponse(
                            true,
                            "Usuario registrado",
                            nuevoId,
                            1,
                            req.nombreCompleto.trim()
                        )
                    )

                } catch (e: Exception) {

                    call.respond(
                        HttpStatusCode.BadRequest,
                        AuthResponse(
                            false,
                            "No se pudo completar el registro"
                        )
                    )
                }
            }

            // REGISTRO DE MENORES Y TUTORES

            post("/registro-menor") {

                if (
                    System.getenv("ENABLE_MINOR_REGISTRATION") != "true"
                ) {
                    call.respond(
                        HttpStatusCode.ServiceUnavailable,
                        AuthResponse(
                            false,
                            "Registro de menores no disponible"
                        )
                    )
                    return@post
                }

                val req = call.receive<RegistroMenorRequest>()

                if (
                    req.rangoId !in 1..4 ||
                    req.nombreMenor.isBlank() ||
                    req.userMenor.isBlank() ||
                    req.nombreTutor.isBlank() ||
                    req.userTutor.isBlank() ||
                    req.correoTutor.isBlank() ||
                    req.nombreMenor.length > 150 ||
                    req.nombreTutor.length > 150 ||
                    req.userMenor.length > 100 ||
                    req.userTutor.length > 100 ||
                    req.correoTutor.length > 254 ||
                    !req.correoTutor.contains("@") ||
                    req.userMenor.trim().equals(
                        req.userTutor.trim(),
                        ignoreCase = true
                    ) ||
                    req.contrasena.length !in 12..128 ||
                    req.contrasenaTutor.length !in 12..128 ||
                    req.contrasena == req.contrasenaTutor
                ) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        AuthResponse(
                            false,
                            "Datos de registro invalidos"
                        )
                    )
                    return@post
                }

                try {

                    val hashMenor = PasswordUtils.hash(
                        req.contrasena
                    )

                    val hashTutor = PasswordUtils.hash(
                        req.contrasenaTutor
                    )

                    val menorId = transaction {

                        val conn = TransactionManager.current()
                            .connection.connection as Connection

                        // Crear cuenta del menor

                        val idMenor = conn.prepareStatement(
                            """
                            INSERT INTO usuarios
                            (rol_id, nombre_completo, nombre_usuario,
                            correo_electronico, contrasena)
                            VALUES (1, ?, ?, NULL, ?)
                            """.trimIndent(),
                            Statement.RETURN_GENERATED_KEYS
                        ).use { stmt ->

                            stmt.setString(1, req.nombreMenor.trim())
                            stmt.setString(2, req.userMenor.trim())
                            stmt.setString(3, hashMenor)

                            stmt.executeUpdate()

                            stmt.generatedKeys.use { keys ->
                                check(keys.next())
                                keys.getInt(1)
                            }
                        }

                        // Crear cuenta del tutor

                        val idTutor = conn.prepareStatement(
                            """
                            INSERT INTO usuarios
                            (rol_id, nombre_completo, nombre_usuario,
                            correo_electronico, contrasena)
                            VALUES (2, ?, ?, ?, ?)
                            """.trimIndent(),
                            Statement.RETURN_GENERATED_KEYS
                        ).use { stmt ->

                            stmt.setString(1, req.nombreTutor.trim())
                            stmt.setString(2, req.userTutor.trim())
                            stmt.setString(3, req.correoTutor.trim())
                            stmt.setString(4, hashTutor)

                            stmt.executeUpdate()

                            stmt.generatedKeys.use { keys ->
                                check(keys.next())
                                keys.getInt(1)
                            }
                        }

                        // Crear perfil del paciente

                        conn.prepareStatement(
                            """
                            INSERT INTO perfiles_pacientes
                            (paciente_id, rango_id)
                            VALUES (?, ?)
                            """.trimIndent()
                        ).use { stmt ->

                            stmt.setInt(1, idMenor)
                            stmt.setInt(2, req.rangoId)
                            stmt.executeUpdate()
                        }

                        // Vincular al menor con su tutor

                        conn.prepareStatement(
                            """
                            INSERT INTO relacion_tutores
                            (tutor_id, paciente_id)
                            VALUES (?, ?)
                            """.trimIndent()
                        ).use { stmt ->

                            stmt.setInt(1, idTutor)
                            stmt.setInt(2, idMenor)
                            stmt.executeUpdate()
                        }

                        idMenor
                    }

                    call.respond(
                        HttpStatusCode.Created,
                        AuthResponse(
                            true,
                            "Perfiles de menor y tutor creados",
                            menorId,
                            1,
                            req.nombreMenor.trim()
                        )
                    )

                } catch (e: Exception) {

                    call.respond(
                        HttpStatusCode.BadRequest,
                        AuthResponse(
                            false,
                            "No se pudo completar el registro"
                        )
                    )
                }
            }

            // INICIO DE SESION CON JWT

            rateLimit(RateLimitName("login")) {
            post("/login") {

                val req = call.receive<LoginRequest>()

                var respuesta = AuthResponse(
                    false,
                    "Usuario o contrasena incorrectos"
                )

                if (req.contrasena.length > 128) {
                    call.respond(
                        HttpStatusCode.Unauthorized,
                        respuesta
                    )
                    return@post
                }

                try {

                    transaction {

                        val conn = TransactionManager.current()
                            .connection.connection as Connection

                        conn.prepareStatement(
                            """
                            SELECT usuario_id, rol_id,
                            nombre_completo, estado_cuenta, contrasena
                            FROM usuarios
                            WHERE nombre_usuario = ?
                            """.trimIndent()
                        ).use { stmt ->

                            stmt.setString(
                                1,
                                req.nombreUsuario.trim()
                            )

                            stmt.executeQuery().use { rs ->

                                if (
                                    rs.next() &&
                                    PasswordUtils.verify(
                                        req.contrasena,
                                        rs.getString("contrasena")
                                    )
                                ) {

                                    if (
                                        rs.getString("estado_cuenta") == "activo"
                                    ) {

                                        val usuarioId = rs.getInt(
                                            "usuario_id"
                                        )

                                        val rolId = rs.getInt(
                                            "rol_id"
                                        )

                                        val token = JwtManager.generateToken(
                                            usuarioId,
                                            rolId
                                        )

                                        respuesta = AuthResponse(
                                            exito = true,
                                            mensaje = "Bienvenido a Klexi",
                                            usuarioId = usuarioId,
                                            rolId = rolId,
                                            nombreCompleto = rs.getString(
                                                "nombre_completo"
                                            ),
                                            token = token
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val status = if (respuesta.exito) {
                        HttpStatusCode.OK
                    } else {
                        HttpStatusCode.Unauthorized
                    }

                    call.respond(status, respuesta)

                } catch (e: Exception) {

                    call.respond(
                        HttpStatusCode.InternalServerError,
                        AuthResponse(
                            false,
                            "Error interno del servidor"
                        )
                    )
                }
            }
            }
        }
    }
}

