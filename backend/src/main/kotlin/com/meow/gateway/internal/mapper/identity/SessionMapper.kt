package com.meow.gateway.internal.mapper.identity

import com.meow.auth.entity.Session
import com.meow.common.mybatis.UUIDTypeHandler
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Result
import org.apache.ibatis.annotations.Results
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update
import java.time.LocalDateTime
import java.util.UUID

@Mapper
interface SessionMapper {
    @Results(
        id = "sessionMap",
        value = [
            Result(column = "jti", property = "jti", javaType = UUID::class, typeHandler = UUIDTypeHandler::class),
        ],
    )
    @Select(
        """
        SELECT id, user_id, refresh_token_hash, jti, revoked, revoked_at,
               expires_at, last_used_at, created_at, updated_at
        FROM sessions
        WHERE refresh_token_hash = #{refreshTokenHash}
        LIMIT 1
        """
    )
    fun findByRefreshTokenHash(refreshTokenHash: String): Session?

    @Results(
        id = "sessionMapById",
        value = [
            Result(column = "jti", property = "jti", javaType = UUID::class, typeHandler = UUIDTypeHandler::class),
        ],
    )
    @Select(
        """
        SELECT id, user_id, refresh_token_hash, jti, revoked, revoked_at,
               expires_at, last_used_at, created_at, updated_at
        FROM sessions
        WHERE id = #{id}
        LIMIT 1
        """
    )
    fun findById(id: Long): Session?

    @Select("SELECT COUNT(*) FROM sessions")
    fun countAll(): Long

    @Insert(
        """
        INSERT INTO sessions (user_id, refresh_token_hash, jti, revoked, expires_at, created_at, updated_at)
        VALUES (#{userId}, #{refreshTokenHash}, #{jti,typeHandler=com.meow.common.mybatis.UUIDTypeHandler,jdbcType=OTHER}, #{revoked}, #{expiresAt}, #{createdAt}, #{updatedAt})
        """
    )
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(session: Session): Int

    @Update(
        """
        UPDATE sessions
        SET revoked = #{revoked},
            revoked_at = #{revokedAt},
            last_used_at = #{lastUsedAt},
            updated_at = #{updatedAt}
        WHERE id = #{id}
        """
    )
    fun updateById(session: Session): Int

    @Update(
        """
        UPDATE sessions
        SET revoked = TRUE,
            revoked_at = #{revokedAt},
            updated_at = #{revokedAt}
        WHERE user_id = #{userId}
          AND revoked = FALSE
        """
    )
    fun revokeActiveByUserId(
        @Param("userId") userId: Long,
        @Param("revokedAt") revokedAt: LocalDateTime,
    ): Int
}
