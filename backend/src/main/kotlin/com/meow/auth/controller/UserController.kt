package com.meow.auth.controller

import com.meow.auth.dto.response.UserMeResponse
import com.meow.auth.service.UserService
import com.meow.common.api.ApiResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/users")
class UserController(private val userService: UserService) {

    @GetMapping("/me")
    fun getCurrentUser(): ApiResponse<UserMeResponse> = ApiResponse.success(userService.getCurrentUserInfo())
}
