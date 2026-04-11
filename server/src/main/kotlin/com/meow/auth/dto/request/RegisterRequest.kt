package com.meow.auth.dto.request

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class RegisterRequest(
    @field:NotBlank(message = "用户名不能为空")
    @field:Size(min = 4, max = 50, message = "用户名长度需在 4-50 个字符之间")
    val username: String,

    @field:NotBlank(message = "昵称不能为空")
    @field:Size(min = 2, max = 50, message = "昵称长度需在 2-50 个字符之间")
    val nickname: String,

    @field:NotBlank(message = "邮箱不能为空")
    @field:Email(message = "邮箱格式不正确")
    @field:Size(max = 100, message = "邮箱长度不能超过 100 个字符")
    val email: String,

    @field:NotBlank(message = "密码不能为空")
    @field:Size(min = 6, max = 20, message = "密码长度需在 6-20 个字符之间")
    val password: String,
)
