package com.meow.common.exception

import com.meow.common.api.ApiResponse
import com.meow.media.client.exception.MediaClientException
import jakarta.validation.ConstraintViolationException
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.security.authorization.AuthorizationDeniedException
import org.springframework.validation.BindException
import org.springframework.validation.FieldError
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.UnsatisfiedServletRequestParameterException
import org.springframework.web.servlet.resource.NoResourceFoundException

@RestControllerAdvice
class GlobalExceptionHandler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleMethodArgumentNotValidException(ex: MethodArgumentNotValidException): ResponseEntity<ApiResponse<Void>> {
        val message = ex.bindingResult.fieldErrors.joinToString("; ") { formatFieldError(it) }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.fail(ErrorCode.BAD_REQUEST.code, message))
    }

    @ExceptionHandler(BindException::class)
    fun handleBindException(ex: BindException): ResponseEntity<ApiResponse<Void>> {
        val message = ex.bindingResult.fieldErrors.joinToString("; ") { formatFieldError(it) }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.fail(ErrorCode.BAD_REQUEST.code, message))
    }

    @ExceptionHandler(ConstraintViolationException::class)
    fun handleConstraintViolationException(ex: ConstraintViolationException): ResponseEntity<ApiResponse<Void>> {
        val message = ex.constraintViolations.joinToString("; ") { it.message }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.fail(ErrorCode.BAD_REQUEST.code, message))
    }

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleHttpMessageNotReadableException(): ResponseEntity<ApiResponse<Void>> {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.fail(ErrorCode.BAD_REQUEST.code, "请求体格式错误"))
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun handleMethodArgumentTypeMismatchException(ex: MethodArgumentTypeMismatchException): ResponseEntity<ApiResponse<Void>> {
        val message = "参数 ${ex.name} 类型错误"
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.fail(ErrorCode.BAD_REQUEST.code, message))
    }

    @ExceptionHandler(BusinessException::class)
    fun handleBusinessException(ex: BusinessException): ResponseEntity<ApiResponse<Void>> {
        return ResponseEntity.status(resolveHttpStatus(ex.code))
            .body(ApiResponse.fail(ex.code, ex.message))
    }

    @ExceptionHandler(MediaClientException::class)
    fun handleMediaClientException(ex: MediaClientException): ResponseEntity<ApiResponse<Void>> {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse.fail(40937, ex.message ?: "media service unavailable"))
    }

    @ExceptionHandler(AuthorizationDeniedException::class)
    fun handleAuthorizationDeniedException(): ResponseEntity<ApiResponse<Void>> {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(ApiResponse.fail(ErrorCode.FORBIDDEN.code, ErrorCode.FORBIDDEN.message))
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun handleHttpRequestMethodNotSupportedException(): ResponseEntity<ApiResponse<Void>> {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
            .body(ApiResponse.fail(HttpStatus.METHOD_NOT_ALLOWED.value(), "method not allowed"))
    }

    @ExceptionHandler(UnsatisfiedServletRequestParameterException::class)
    fun handleUnsatisfiedServletRequestParameterException(): ResponseEntity<ApiResponse<Void>> {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.fail(HttpStatus.NOT_FOUND.value(), "not found"))
    }

    @ExceptionHandler(NoResourceFoundException::class)
    fun handleNoResourceFoundException(): ResponseEntity<ApiResponse<Void>> {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.fail(HttpStatus.NOT_FOUND.value(), "not found"))
    }

    @ExceptionHandler(Exception::class)
    fun handleException(ex: Exception): ResponseEntity<ApiResponse<Void>> {
        logger.error("Unhandled exception", ex)
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse.fail(ErrorCode.INTERNAL_SERVER_ERROR.code, ErrorCode.INTERNAL_SERVER_ERROR.message))
    }

    private fun formatFieldError(fieldError: FieldError): String = "${fieldError.field}: ${fieldError.defaultMessage}"

    private fun resolveHttpStatus(code: Int): HttpStatus = when (code) {
        40002 -> HttpStatus.BAD_REQUEST
        40300 -> HttpStatus.FORBIDDEN
        40400 -> HttpStatus.NOT_FOUND
        40920, 40930, 40931, 40932, 40934, 40935, 40937 -> HttpStatus.CONFLICT

        ErrorCode.UNAUTHORIZED.code,
        ErrorCode.TOKEN_INVALID.code,
        ErrorCode.TOKEN_EXPIRED.code -> HttpStatus.UNAUTHORIZED
        ErrorCode.FORBIDDEN.code -> HttpStatus.FORBIDDEN

        // Storage module status mappings
        ErrorCode.STORAGE_OBJECT_NOT_FOUND.code,
        ErrorCode.STORAGE_UPLOAD_NOT_FOUND.code -> HttpStatus.NOT_FOUND

        ErrorCode.STORAGE_PART_INVALID.code,
        ErrorCode.STORAGE_MULTIPART_INCOMPLETE.code,
        ErrorCode.STORAGE_PART_TOO_SMALL.code,
        ErrorCode.STORAGE_SIZE_MISMATCH.code,
        ErrorCode.STORAGE_HASH_MISMATCH.code -> HttpStatus.BAD_REQUEST

        ErrorCode.STORAGE_IO_ERROR.code,
        ErrorCode.STORAGE_UPLOAD_INIT_FAILED.code -> HttpStatus.INTERNAL_SERVER_ERROR

        ErrorCode.INTERNAL_SERVER_ERROR.code -> HttpStatus.INTERNAL_SERVER_ERROR
        else -> HttpStatus.BAD_REQUEST
    }
}
