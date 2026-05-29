package com.meow.oss.security

import com.meow.common.exception.BusinessException
import com.meow.common.exception.ApiErrorCodes
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import java.nio.charset.StandardCharsets
import org.springframework.stereotype.Component
import org.springframework.web.servlet.HandlerExceptionResolver
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.util.UriUtils

@Component
class OssInternalAccessFilter(
    private val mediaInternalTokenVerifier: MediaInternalTokenVerifier,
    private val handlerExceptionResolver: HandlerExceptionResolver,
) : OncePerRequestFilter() {

    override fun shouldNotFilter(request: HttpServletRequest): Boolean {
        val requestUri = request.requestURI
        val prefix = "${request.contextPath.orEmpty()}$INTERNAL_FILE_PATH_PREFIX"
        return !requestUri.startsWith(prefix)
    }

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        try {
            val bucket = extractBucket(request)
            val key = extractObjectKey(request)
            val token = resolveBearerToken(request)
            val expectedAction = resolveExpectedAction(request)

            mediaInternalTokenVerifier.verifyToken(bucket, key, token, expectedAction)
            request.setAttribute(MEOW_OSS_INTERNAL_ACCESS, true)
            filterChain.doFilter(request, response)
        } catch (ex: BusinessException) {
            handlerExceptionResolver.resolveException(request, response, null, ex)
        }
    }

    private fun resolveBearerToken(request: HttpServletRequest): String {
        val authorization = request.getHeader("Authorization")?.trim().orEmpty()
        if (!authorization.startsWith("Bearer ")) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_MISSING, "缺少 Media internal Bearer token")
        }
        val token = authorization.removePrefix("Bearer ").trim()
        if (token.isBlank()) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_MISSING, "缺少 Media internal Bearer token")
        }
        return token
    }

    private fun resolveExpectedAction(request: HttpServletRequest): String {
        val method = request.method.uppercase()
        return when {
            method == "PUT" -> OSS_PUT_OBJECT
            method == "POST" && request.getParameter("uploads") != null -> OSS_PUT_OBJECT
            method == "POST" && request.getParameter("uploadId") != null && request.getParameter("complete") != null -> OSS_PUT_OBJECT
            method == "GET" && request.getParameter("uploadId") != null && request.getParameter("parts") != null -> OSS_PUT_OBJECT
            method == "GET" -> OSS_GET_OBJECT
            method == "HEAD" -> OSS_GET_OBJECT
            method == "DELETE" -> OSS_DELETE_OBJECT
            else -> throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_INVALID, "internal file action is not allowed")
        }
    }

    private fun extractBucket(request: HttpServletRequest): String {
        val requestUri = request.requestURI
        val prefix = "${request.contextPath.orEmpty()}$INTERNAL_FILE_PATH_PREFIX"
        val rest = requestUri.removePrefix(prefix)
        val slashIndex = rest.indexOf('/')
        if (slashIndex <= 0) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "无法解析对象路径")
        }
        return rest.substring(0, slashIndex)
    }

    private fun extractObjectKey(request: HttpServletRequest): String {
        val requestUri = request.requestURI
        val prefix = "${request.contextPath.orEmpty()}$INTERNAL_FILE_PATH_PREFIX"
        val rest = requestUri.removePrefix(prefix)
        val slashIndex = rest.indexOf('/')
        if (slashIndex < 0 || slashIndex + 1 >= rest.length) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "无法解析对象路径")
        }
        val key = rest.substring(slashIndex + 1)
        if (RAW_DANGEROUS_KEY_ENCODING.containsMatchIn(key)) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "对象 key 含有危险编码")
        }
        val decodedKey = try {
            UriUtils.decode(key, StandardCharsets.UTF_8)
        } catch (_: IllegalArgumentException) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "对象 key 编码非法")
        }
        if (decodedKey.isBlank()) {
            throw BusinessException(ApiErrorCodes.PARAM_INVALID, "对象 key 不能为空")
        }
        return decodedKey
    }

    companion object {
        const val MEOW_OSS_INTERNAL_ACCESS = "MEOW_OSS_INTERNAL_ACCESS"
        private const val INTERNAL_FILE_PATH_PREFIX = "/internal/file/"
        private const val OSS_PUT_OBJECT = "oss:PutObject"
        private const val OSS_GET_OBJECT = "oss:GetObject"
        private const val OSS_DELETE_OBJECT = "oss:DeleteObject"
        private val RAW_DANGEROUS_KEY_ENCODING = Regex("(?i)%2e|%2f|%5c")
    }
}
