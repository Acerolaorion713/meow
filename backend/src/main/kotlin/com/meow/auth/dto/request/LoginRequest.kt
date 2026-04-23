package com.meow.auth.dto.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class LoginRequest(
    @field:NotBlank(message = "账号不能为空")
    @field:Size(max = 100, message = "账号长度不能超过 100 个字符")
    val account: String,

    @field:NotBlank(message = "密码不能为空")
    @field:Size(min = 6, max = 20, message = "密码长度需在 6-20 个字符之间")
    val password: String,
)
