package com.meow.common.util

import com.meow.common.exception.BusinessException
import com.meow.common.exception.ErrorCode
import com.meow.security.LoginUser
import org.springframework.security.core.context.SecurityContextHolder

object SecurityUtil {
    fun getCurrentLoginUser(): LoginUser {
        val authentication = SecurityContextHolder.getContext().authentication
        val principal = authentication?.principal
        if (principal !is LoginUser) {
            throw BusinessException(ErrorCode.UNAUTHORIZED)
        }
        return principal
    }

    fun getCurrentUserId(): Long = getCurrentLoginUser().userId
}
