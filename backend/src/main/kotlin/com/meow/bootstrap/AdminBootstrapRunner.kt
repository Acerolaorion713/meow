package com.meow.bootstrap

import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component

@Component
@ConditionalOnProperty(prefix = "meow.bootstrap.admin", name = ["enabled"], havingValue = "true")
class AdminBootstrapRunner(
    private val adminBootstrapService: AdminBootstrapService,
) : ApplicationRunner {
    override fun run(args: ApplicationArguments) {
        when (val result = adminBootstrapService.ensureAdminUser()) {
            AdminBootstrapResult.Disabled -> logger.info("Admin bootstrap disabled")
            is AdminBootstrapResult.Created -> logger.info("Admin user created: username={}", result.username)
            is AdminBootstrapResult.AlreadyExists -> logger.info("Admin user already exists: username={}", result.username)
            is AdminBootstrapResult.PasswordReset -> logger.info("Admin user password reset from environment: username={}", result.username)
        }
    }

    companion object {
        private val logger = LoggerFactory.getLogger(AdminBootstrapRunner::class.java)
    }
}
