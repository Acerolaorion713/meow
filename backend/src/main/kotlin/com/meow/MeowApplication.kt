package com.meow

import org.mybatis.spring.annotation.MapperScan
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableScheduling
import io.github.cdimascio.dotenv.Dotenv

@SpringBootApplication
@ConfigurationPropertiesScan
@MapperScan(basePackages = ["com.meow.auth.mapper"])
@EnableScheduling
class MeowApplication

fun main(args: Array<String>) {
    // Try loading .env from two locations:
    // 1) project root (one level up) — useful when module working dir is `server/`
    // 2) current working directory (fallback)
    try {
        val combined = mutableMapOf<String, String>()

        val dotenvParent = Dotenv.configure().directory("..").ignoreIfMissing().load()
        dotenvParent.entries().forEach { (k, v) -> if (!v.isNullOrBlank()) combined[k] = v }

        val dotenvLocal = Dotenv.configure().ignoreIfMissing().load()
        dotenvLocal.entries().forEach { (k, v) -> if (!v.isNullOrBlank()) combined[k] = v }

        combined.forEach { (k, v) -> System.setProperty(k, v) }
    } catch (e: Exception) {
        // ignore any dotenv failures and continue startup
    }

    runApplication<MeowApplication>(*args)
}
