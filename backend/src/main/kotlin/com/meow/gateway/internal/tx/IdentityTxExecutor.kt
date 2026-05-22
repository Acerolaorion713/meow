package com.meow.gateway.internal.tx

import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate

@Component
class IdentityTxExecutor(
    @Qualifier("identityTransactionManager") transactionManager: PlatformTransactionManager,
) {
    private val template = TransactionTemplate(transactionManager)

    fun <T> inTransaction(block: () -> T): T = template.execute { block() }
        ?: throw IllegalStateException("identity transaction returned null")
}
