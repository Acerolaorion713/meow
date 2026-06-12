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
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.UnsatisfiedServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.servlet.resource.NoResourceFoundException

@RestControllerAdvice
class GlobalExceptionHandler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleMethodArgumentNotValidException(ex: MethodArgumentNotValidException): ResponseEntity<ApiResponse<Void>> {
        val message = ex.bindingResult.fieldErrors.joinToString("; ") { formatFieldError(it) }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.fail(ApiErrorCodes.PARAM_INVALID, message))
    }

    @ExceptionHandler(BindException::class)
    fun handleBindException(ex: BindException): ResponseEntity<ApiResponse<Void>> {
        val message = ex.bindingResult.fieldErrors.joinToString("; ") { formatFieldError(it) }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.fail(ApiErrorCodes.PARAM_INVALID, message))
    }

    @ExceptionHandler(ConstraintViolationException::class)
    fun handleConstraintViolationException(ex: ConstraintViolationException): ResponseEntity<ApiResponse<Void>> {
        val message = ex.constraintViolations.joinToString("; ") { it.message }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.fail(ApiErrorCodes.PARAM_INVALID, message))
    }

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleHttpMessageNotReadableException(): ResponseEntity<ApiResponse<Void>> {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.fail(ApiErrorCodes.REQUEST_BODY_INVALID, "request body invalid"))
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun handleMethodArgumentTypeMismatchException(ex: MethodArgumentTypeMismatchException): ResponseEntity<ApiResponse<Void>> {
        val message = "parameter ${ex.name} type mismatch"
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.fail(ApiErrorCodes.PARAM_INVALID, message))
    }

    @ExceptionHandler(BusinessException::class)
    fun handleBusinessException(ex: BusinessException): ResponseEntity<ApiResponse<Void>> {
        return ResponseEntity.status(resolveHttpStatus(ex.code))
            .body(ApiResponse.fail(ex.code, ex.message))
    }

    @ExceptionHandler(MediaClientException::class)
    fun handleMediaClientException(ex: MediaClientException): ResponseEntity<ApiResponse<Void>> {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse.fail(ApiErrorCodes.RESOURCE_PROCESSING, ex.message ?: "media service unavailable"))
    }

    @ExceptionHandler(AuthorizationDeniedException::class)
    fun handleAuthorizationDeniedException(): ResponseEntity<ApiResponse<Void>> {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(ApiResponse.fail(ApiErrorCodes.FORBIDDEN, "forbidden"))
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun handleHttpRequestMethodNotSupportedException(): ResponseEntity<ApiResponse<Void>> {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
            .body(ApiResponse.fail(ApiErrorCodes.METHOD_NOT_ALLOWED, "method not allowed"))
    }

    @ExceptionHandler(UnsatisfiedServletRequestParameterException::class)
    fun handleUnsatisfiedServletRequestParameterException(): ResponseEntity<ApiResponse<Void>> {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.fail(ApiErrorCodes.NOT_FOUND, "not found"))
    }

    @ExceptionHandler(NoResourceFoundException::class)
    fun handleNoResourceFoundException(): ResponseEntity<ApiResponse<Void>> {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.fail(ApiErrorCodes.NOT_FOUND, "not found"))
    }

    @ExceptionHandler(Exception::class)
    fun handleException(ex: Exception): ResponseEntity<ApiResponse<Void>> {
        logger.error("Unhandled exception", ex)
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse.fail(ApiErrorCodes.INTERNAL_SERVER_ERROR, "internal server error"))
    }

    private fun formatFieldError(fieldError: FieldError): String = "${fieldError.field}: ${fieldError.defaultMessage}"

    private fun resolveHttpStatus(code: Int): HttpStatus = when (code) {
        ApiErrorCodes.BAD_REQUEST,
        ApiErrorCodes.PARAM_MISSING,
        ApiErrorCodes.PARAM_INVALID,
        ApiErrorCodes.REQUEST_BODY_INVALID,
        ApiErrorCodes.PART_INVALID,
        ApiErrorCodes.PART_TOO_SMALL,
        ApiErrorCodes.COMMENT_CONTENT_INVALID,
        ApiErrorCodes.COMMENT_PARENT_INVALID,
        ApiErrorCodes.SELF_OPERATION_NOT_ALLOWED,
        ApiErrorCodes.PROGRESS_PAYLOAD_INVALID,
        ApiErrorCodes.NOTE_CONTENT_INVALID -> HttpStatus.BAD_REQUEST

        ApiErrorCodes.UNAUTHORIZED,
        ApiErrorCodes.ACCESS_TOKEN_MISSING,
        ApiErrorCodes.ACCESS_TOKEN_INVALID,
        ApiErrorCodes.ACCESS_TOKEN_EXPIRED,
        ApiErrorCodes.ACCOUNT_OR_PASSWORD_ERROR,
        ApiErrorCodes.SESSION_INVALID -> HttpStatus.UNAUTHORIZED

        ApiErrorCodes.FORBIDDEN,
        ApiErrorCodes.USER_STATUS_INVALID,
        40303 -> HttpStatus.FORBIDDEN

        ApiErrorCodes.NOT_FOUND -> HttpStatus.NOT_FOUND
        ApiErrorCodes.METHOD_NOT_ALLOWED -> HttpStatus.METHOD_NOT_ALLOWED

        ApiErrorCodes.CONFLICT,
        ApiErrorCodes.USERNAME_ALREADY_EXISTS,
        ApiErrorCodes.EMAIL_ALREADY_EXISTS,
        ApiErrorCodes.ACCOUNT_LOCKED,
        ApiErrorCodes.MULTIPART_INCOMPLETE,
        ApiErrorCodes.SIZE_MISMATCH,
        ApiErrorCodes.HASH_MISMATCH,
        ApiErrorCodes.STATUS_INVALID,
        ApiErrorCodes.COMMUNITY_NAME_EXISTS,
        ApiErrorCodes.COMMUNITY_SLUG_EXISTS,
        ApiErrorCodes.UPLOAD_SESSION_EXPIRED,
        ApiErrorCodes.UPLOAD_SESSION_INVALID,
        ApiErrorCodes.UPLOAD_VERIFY_FAILED,
        ApiErrorCodes.RESOURCE_SIZE_MISMATCH,
        ApiErrorCodes.RESOURCE_SHA256_MISMATCH,
        ApiErrorCodes.RESOURCE_NOT_READY,
        ApiErrorCodes.RESOURCE_PROCESSING,
        ApiErrorCodes.UPLOAD_NOT_COMPLETED,
        ApiErrorCodes.PROGRESS_STATE_INVALID -> HttpStatus.CONFLICT

        ApiErrorCodes.INTERNAL_SERVER_ERROR,
        ApiErrorCodes.UPLOAD_INIT_FAILED,
        ApiErrorCodes.IO_ERROR -> HttpStatus.INTERNAL_SERVER_ERROR

        ErrorCode.UNAUTHORIZED.code,
        ErrorCode.TOKEN_INVALID.code,
        ErrorCode.TOKEN_EXPIRED.code -> HttpStatus.UNAUTHORIZED
        ErrorCode.FORBIDDEN.code -> HttpStatus.FORBIDDEN

        // Keep legacy storage body codes compatible in this branch.
        ErrorCode.STORAGE_OBJECT_NOT_FOUND.code,
        ErrorCode.STORAGE_UPLOAD_NOT_FOUND.code -> HttpStatus.NOT_FOUND

        ErrorCode.STORAGE_PART_INVALID.code,
        ErrorCode.STORAGE_PART_TOO_SMALL.code -> HttpStatus.BAD_REQUEST

        ErrorCode.STORAGE_MULTIPART_INCOMPLETE.code,
        ErrorCode.STORAGE_SIZE_MISMATCH.code,
        ErrorCode.STORAGE_HASH_MISMATCH.code -> HttpStatus.CONFLICT

        ErrorCode.STORAGE_IO_ERROR.code,
        ErrorCode.STORAGE_UPLOAD_INIT_FAILED.code -> HttpStatus.INTERNAL_SERVER_ERROR

        ErrorCode.INTERNAL_SERVER_ERROR.code -> HttpStatus.INTERNAL_SERVER_ERROR
        else -> HttpStatus.BAD_REQUEST
    }
}
