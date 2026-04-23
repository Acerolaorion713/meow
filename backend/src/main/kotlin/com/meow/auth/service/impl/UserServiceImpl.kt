package com.meow.auth.service.impl

import com.meow.auth.convert.UserConvert
import com.meow.auth.dto.response.UserMeResponse
import com.meow.auth.entity.User
import com.meow.auth.mapper.UserMapper
import com.meow.auth.service.UserService
import com.meow.common.exception.BusinessException
import com.meow.common.exception.ErrorCode
import com.meow.common.util.SecurityUtil
import org.springframework.stereotype.Service

@Service
class UserServiceImpl(private val userMapper: UserMapper) : UserService {
    override fun findById(userId: Long): User? = userMapper.findById(userId)

    override fun findByUsername(username: String): User? = if (username.isBlank()) null else userMapper.findByUsername(username)

    override fun findByEmail(email: String): User? = if (email.isBlank()) null else userMapper.findByEmail(email)

    override fun findByAccount(account: String): User? = if (account.isBlank()) null else userMapper.findByAccount(account)

    override fun getCurrentUserInfo(): UserMeResponse {
        val user = userMapper.findById(SecurityUtil.getCurrentUserId()) ?: throw BusinessException(ErrorCode.USER_NOT_FOUND)
        return UserConvert.toUserMeResponse(user)
    }
}
