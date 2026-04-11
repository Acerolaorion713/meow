package com.meow.common.exception

class BusinessException(
    val code: Int,
    override val message: String,
) : RuntimeException(message) {
    constructor(errorCode: ErrorCode) : this(errorCode.code, errorCode.message)
    constructor(errorCode: ErrorCode, customMessage: String) : this(errorCode.code, customMessage)
}
