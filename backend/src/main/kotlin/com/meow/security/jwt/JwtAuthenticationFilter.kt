package com.meow.security.jwt

import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.gateway.DataGateway
import com.meow.gateway.query.FindUserByIdQuery
import com.meow.gateway.query.findUserById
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
class JwtAuthenticationFilter(
    private val jwtTokenProvider: JwtTokenProvider,
    private val dataGateway: DataGateway,
) : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        if (isStorageDataPlane(request)) {
            filterChain.doFilter(request, response)
            return
        }
        val authorization = request.getHeader("Authorization")
        val token = jwtTokenProvider.resolveToken(authorization)
        if (!authorization.isNullOrBlank() && token == null) {
            rejectInvalidToken(response)
            return
        }
        if (token != null && SecurityContextHolder.getContext().authentication == null) {
            try {
                val claims = jwtTokenProvider.parseClaims(token)
                if (claims["type", String::class.java] == "ACCESS") {
                    val userId = claims["userId", Number::class.java]?.toLong()
                    val username = claims["username", String::class.java]
                    val role = claims["role", String::class.java]

                    if (userId != null && username != null && role != null) {
                        val user = dataGateway.query.findUserById(FindUserByIdQuery(userId))
                        if (user == null || user.status !in setOf("ACTIVE", "BANNED")) {
                            rejectDisabledUser(response)
                            return
                        }
                        val loginUser = LoginUser(userId, username, role, user.status)
                        val authentication = UsernamePasswordAuthenticationToken(
                            loginUser,
                            null,
                            loginUser.authorities,
                        )
                        authentication.details = WebAuthenticationDetailsSource().buildDetails(request)
                        SecurityContextHolder.getContext().authentication = authentication
                    }
                }
            } catch (ex: BusinessException) {
                SecurityContextHolder.clearContext()
                rejectInvalidToken(response, ex)
                return
            }
        }
        filterChain.doFilter(request, response)
    }

    private fun isStorageDataPlane(request: HttpServletRequest): Boolean {
        val path = request.requestURI ?: return false
        return path.startsWith("/file/") || path.startsWith("/internal/file/")
    }

    private fun rejectInvalidToken(response: HttpServletResponse, ex: BusinessException? = null) {
        val message = ex?.message ?: "unauthorized"
        val code = ex?.code ?: ApiErrorCodes.ACCESS_TOKEN_INVALID
        response.status = HttpServletResponse.SC_UNAUTHORIZED
        response.contentType = "application/json;charset=UTF-8"
        response.writer.write("""{"code":$code,"message":"$message","data":null}""")
    }

    private fun rejectDisabledUser(response: HttpServletResponse) {
        response.status = HttpServletResponse.SC_FORBIDDEN
        response.contentType = "application/json;charset=UTF-8"
        response.writer.write("""{"code":${ApiErrorCodes.STATUS_INVALID},"message":"user status is not active","data":null}""")
    }
}
