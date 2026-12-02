package com.example

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.sql.Database

object DatabaseFactory {
    fun init() {
        val config = HikariConfig().apply {
            driverClassName = "com.mysql.cj.jdbc.Driver"

            jdbcUrl = System.getenv("DB_URL")
                ?: error("DB_URL no configurada")

            username = System.getenv("DB_USER")
                ?: error("DB_USER no configurado")

            password = System.getenv("DB_PASSWORD")
                ?: error("DB_PASSWORD no configurada")

            maximumPoolSize = 5
            isAutoCommit = false
            transactionIsolation = "TRANSACTION_REPEATABLE_READ"

            validate()
        }

        Database.connect(HikariDataSource(config))
    }
}
