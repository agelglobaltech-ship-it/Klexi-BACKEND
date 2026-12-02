package com.example

import io.ktor.server.application.*
import io.ktor.server.plugins.*
import io.ktor.server.plugins.ratelimit.*
import kotlin.time.Duration.Companion.seconds

fun Application.configureRateLimit() {

    install(RateLimit) {

        register(RateLimitName("login")) {

            rateLimiter(
                limit = 5,
                refillPeriod = 60.seconds
            )

            requestKey { call ->
                call.request.origin.remoteHost
            }
        }
    }
}