package com.meow.gateway

import com.meow.gateway.query.DataQuery
import com.meow.gateway.transaction.DataTransaction
import org.springframework.stereotype.Component

@Component
class DataGateway(
    val query: DataQuery,
    val transaction: DataTransaction,
)
