package com.meow.community.dto.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class CreateCommunityRequest(
    @field:NotBlank
    @field:Size(max = 100)
    val name: String,
    @field:NotBlank
    @field:Size(max = 100)
    val slug: String,
    @field:Size(max = 500)
    val description: String? = null,
)
