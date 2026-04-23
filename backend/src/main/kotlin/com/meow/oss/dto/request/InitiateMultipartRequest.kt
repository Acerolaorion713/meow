package com.meow.oss.dto.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class InitiateMultipartRequest(
    @field:NotBlank(message = "文件名不能为空")
    @field:Size(max = 255, message = "文件名长度不能超过 255 个字符")
    val originalFilename: String,

    @field:Size(max = 100, message = "MIME 类型长度不能超过 100 个字符")
    val contentType: String? = null,
)
