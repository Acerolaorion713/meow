package com.meow.security.jwt

import com.meow.common.exception.BusinessException
import com.meow.security.LoginUser
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
class JwtAuthenticationFilter(private val jwtTokenProvider: JwtTokenProvider) : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val token = jwtTokenProvider.resolveToken(request.getHeader("Authorization"))
        if (token != null && SecurityContextHolder.getContext().authentication == null) {
            try {
                val claims = jwtTokenProvider.parseClaims(token)
                if (claims["type", String::class.java] == "ACCESS") {
                    val userId = claims["userId", Number::class.java]?.toLong()
                    val username = claims["username", String::class.java]
                    val role = claims["role", String::class.java]

                    if (userId != null && username != null && role != null) {
                        val loginUser = LoginUser(userId, username, role)
                        val authentication = UsernamePasswordAuthenticationToken(
                            loginUser,
                            null,
                            loginUser.authorities,
                        )
                        authentication.details = WebAuthenticationDetailsSource().buildDetails(request)
                        SecurityContextHolder.getContext().authentication = authentication
                    }
                }
            } catch (_: BusinessException) {
                SecurityContextHolder.clearContext()
            }
        }
        filterChain.doFilter(request, response)
    }
}
