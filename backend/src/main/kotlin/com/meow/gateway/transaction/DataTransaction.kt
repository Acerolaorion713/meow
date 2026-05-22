package com.meow.gateway.transaction

import com.meow.gateway.internal.tx.IdentityTxExecutor
import org.springframework.stereotype.Component

@Component
class DataTransaction internal constructor(
    internal val identityTxExecutor: IdentityTxExecutor,
)
