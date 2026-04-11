package com.meow.auth.service

import com.meow.auth.dto.request.LoginRequest
import com.meow.auth.dto.request.LogoutRequest
import com.meow.auth.dto.request.RefreshTokenRequest
import com.meow.auth.dto.request.RegisterRequest
import com.meow.auth.dto.response.LoginResponse
import com.meow.auth.dto.response.RefreshTokenResponse

interface AuthService {
    fun register(request: RegisterRequest)

    fun login(request: LoginRequest): LoginResponse

    fun refreshToken(request: RefreshTokenRequest): RefreshTokenResponse

    fun logout(request: LogoutRequest)
}
