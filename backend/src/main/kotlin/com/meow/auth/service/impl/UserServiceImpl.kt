package com.meow.auth.service.impl

import com.meow.auth.convert.UserConvert
import com.meow.auth.dto.response.UserMeResponse
import com.meow.auth.entity.User
import com.meow.auth.service.UserService
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.SecurityUtil
import com.meow.gateway.DataGateway
import com.meow.gateway.query.FindUserByAccountQuery
import com.meow.gateway.query.FindUserByEmailQuery
import com.meow.gateway.query.FindUserByIdQuery
import com.meow.gateway.query.FindUserByUsernameQuery
import com.meow.gateway.query.UserAccountSnapshot
import com.meow.gateway.query.findUserByAccount
import com.meow.gateway.query.findUserByEmail
import com.meow.gateway.query.findUserById
import com.meow.gateway.query.findUserByUsername
import org.springframework.stereotype.Service

@Service
class UserServiceImpl(private val dataGateway: DataGateway) : UserService {
    override fun findById(userId: Long): User? = dataGateway.query.findUserById(FindUserByIdQuery(userId))?.toUserEntity()

    override fun findByUsername(username: String): User? =
        if (username.isBlank()) null else dataGateway.query.findUserByUsername(FindUserByUsernameQuery(username))?.toUserEntity()

    override fun findByEmail(email: String): User? =
        if (email.isBlank()) null else dataGateway.query.findUserByEmail(FindUserByEmailQuery(email))?.toUserEntity()

    override fun findByAccount(account: String): User? =
        if (account.isBlank()) null else dataGateway.query.findUserByAccount(FindUserByAccountQuery(account))?.toUserEntity()

    override fun getCurrentUserInfo(): UserMeResponse {
        val user = dataGateway.query.findUserById(FindUserByIdQuery(SecurityUtil.getCurrentUserId()))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "用户不存在")
        return UserConvert.toUserMeResponse(user.toUserEntity())
    }

    private fun UserAccountSnapshot.toUserEntity(): User = User(
        id = userId,
        username = username,
        nickname = nickname,
        email = email,
        avatarUrl = avatarUrl,
        profileBackgroundUrl = profileBackgroundUrl,
        role = role,
        status = status,
        level = 1,
    )
}
