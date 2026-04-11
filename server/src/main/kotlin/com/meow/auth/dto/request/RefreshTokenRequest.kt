package com.meow.auth.dto.request

import jakarta.validation.constraints.NotBlank

data class RefreshTokenRequest(
    @field:NotBlank(message = "refreshToken 不能为空")
    val refreshToken: String,
)
