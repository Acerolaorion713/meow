package com.meow.common.api

data class ApiResponse<T>(
    val code: Int,
    val message: String,
    val data: T? = null,
) {
    companion object {
        fun <T> success(data: T): ApiResponse<T> = ApiResponse(0, "success", data)

        fun success(message: String): ApiResponse<Void> = ApiResponse(0, message, null)

        fun fail(code: Int, message: String): ApiResponse<Void> = ApiResponse(code, message, null)
    }
}
