package com.example

import io.ktor.server.application.*
import io.ktor.http.*
import io.ktor.server.plugins.cors.routing.*

fun Application.configureHttp() {

    install(CORS) {

        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Options)

        allowHeader(HttpHeaders.Authorization)
        allowHeader(HttpHeaders.ContentType)

        allowNonSimpleContentTypes = true

        if (System.getenv("ENABLE_LOCAL_CORS") == "true") {
            allowHost("localhost:8080", schemes = listOf("http"))
            allowHost("localhost:8081", schemes = listOf("http"))
            allowHost("127.0.0.1:8080", schemes = listOf("http"))
            allowHost("127.0.0.1:8081", schemes = listOf("http"))
        }

        val frontendHost = System.getenv("FRONTEND_HOST")

        if (!frontendHost.isNullOrBlank()) {
            allowHost(frontendHost, schemes = listOf("https"))
        }

        maxAgeInSeconds = 3600
    }
}
