package com.example

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.sql.Database

object DatabaseFactory {
    fun init() {
        val dbUrl = System.getenv("DB_URL")
            ?: "jdbc:mysql://zk3h5t.h.filess.io:3307/Klexi_db_countcity?useSSL=true&requireSSL=true&serverTimezone=UTC"
        val dbUser = System.getenv("DB_USER") ?: "Klexi_db_countcity"
        val dbPassword = System.getenv("DB_PASSWORD") ?: ""

        val config = HikariConfig().apply {
            driverClassName = "com.mysql.cj.jdbc.Driver"
            jdbcUrl = dbUrl
            username = dbUser
            password = dbPassword
            maximumPoolSize = 5
            isAutoCommit = false
            transactionIsolation = "TRANSACTION_REPEATABLE_READ"
            validate()
        }
        Database.connect(HikariDataSource(config))
    }
}