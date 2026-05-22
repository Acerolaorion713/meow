package com.meow.gateway.internal.mapper.identity

import com.meow.auth.entity.Auth
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update

@Mapper
interface AuthMapper {
    @Select(
        """
        SELECT id, user_id, password_hash, password_updated_at, last_login_at, login_fail_count,
               locked_until, created_at, updated_at
        FROM auth
        WHERE user_id = #{userId}
        LIMIT 1
        """
    )
    fun findByUserId(userId: Long): Auth?

    @Insert(
        """
        INSERT INTO auth (user_id, password_hash, password_updated_at, login_fail_count, created_at, updated_at)
        VALUES (#{userId}, #{passwordHash}, #{passwordUpdatedAt}, #{loginFailCount}, #{createdAt}, #{updatedAt})
        """
    )
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(auth: Auth): Int

    @Update(
        """
        UPDATE auth
        SET password_hash = #{passwordHash},
            password_updated_at = #{passwordUpdatedAt},
            last_login_at = #{lastLoginAt},
            login_fail_count = #{loginFailCount},
            locked_until = #{lockedUntil},
            updated_at = #{updatedAt}
        WHERE id = #{id}
        """
    )
    fun updateById(auth: Auth): Int
}
