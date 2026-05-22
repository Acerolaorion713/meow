package com.meow.gateway.query

import com.meow.gateway.internal.reader.IdentityReader
import org.springframework.stereotype.Component

@Component
class DataQuery internal constructor(
    internal val identityReader: IdentityReader,
)
