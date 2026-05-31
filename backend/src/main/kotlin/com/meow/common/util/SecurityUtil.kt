package com.meow.common.util

import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.security.LoginUser
import org.springframework.security.core.context.SecurityContextHolder

object SecurityUtil {
    fun getCurrentLoginUser(): LoginUser {
        val authentication = SecurityContextHolder.getContext().authentication
        val principal = authentication?.principal
        if (principal !is LoginUser) {
            throw BusinessException(ApiErrorCodes.ACCESS_TOKEN_MISSING, "未登录或登录已失效")
        }
        return principal
    }

    fun getCurrentUserId(): Long = getCurrentLoginUser().userId

    fun getCurrentLoginUserOrNull(): LoginUser? {
        val principal = SecurityContextHolder.getContext().authentication?.principal
        return principal as? LoginUser
    }

    fun getCurrentUserIdOrNull(): Long? = getCurrentLoginUserOrNull()?.userId
}
