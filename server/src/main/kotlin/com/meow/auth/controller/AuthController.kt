package com.meow.auth.controller

import com.meow.auth.dto.request.LoginRequest
import com.meow.auth.dto.request.LogoutRequest
import com.meow.auth.dto.request.RefreshTokenRequest
import com.meow.auth.dto.request.RegisterRequest
import com.meow.auth.dto.response.LoginResponse
import com.meow.auth.dto.response.RefreshTokenResponse
import com.meow.auth.service.AuthService
import com.meow.common.api.ApiResponse
import jakarta.validation.Valid
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/auth")
class AuthController(private val authService: AuthService) {

    @PostMapping("/register")
    fun register(@Valid @RequestBody request: RegisterRequest): ApiResponse<Void> {
        authService.register(request)
        return ApiResponse.success("注册成功")
    }

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): ApiResponse<LoginResponse> {
        return ApiResponse.success(authService.login(request))
    }

    @PostMapping("/refresh")
    fun refresh(@Valid @RequestBody request: RefreshTokenRequest): ApiResponse<RefreshTokenResponse> {
        return ApiResponse.success(authService.refreshToken(request))
    }

    @PostMapping("/logout")
    fun logout(@Valid @RequestBody request: LogoutRequest): ApiResponse<Void> {
        authService.logout(request)
        return ApiResponse.success("登出成功")
    }
}
