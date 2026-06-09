package com.meow.security

import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.SecurityUtil
import com.meow.gateway.DataGateway
import com.meow.gateway.query.FindUserByIdQuery
import com.meow.gateway.query.UserAccountSnapshot
import com.meow.gateway.query.findUserById
import org.springframework.stereotype.Component

@Component
class CurrentUserStatusGuard(
    private val dataGateway: DataGateway,
) {
    fun requireCurrentActiveUser(): UserAccountSnapshot {
        val userId = SecurityUtil.getCurrentUserId()
        val user = dataGateway.query.findUserById(FindUserByIdQuery(userId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "请求资源不存在")
        if (user.status != "ACTIVE") {
            throw BusinessException(ApiErrorCodes.USER_STATUS_INVALID, "当前用户状态不可用")
        }
        return user
    }
}
