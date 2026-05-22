package com.meow.gateway.transaction

import com.meow.gateway.internal.tx.IdentityTxExecutor
import com.meow.gateway.repository.IdentityRepository
import org.springframework.stereotype.Component

@Component
class DataTransaction internal constructor(
    internal val identityTxExecutor: IdentityTxExecutor,
    internal val identityRepository: IdentityRepository,
)
