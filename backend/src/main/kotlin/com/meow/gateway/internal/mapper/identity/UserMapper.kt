package com.meow.gateway.internal.mapper.identity

import com.meow.auth.entity.User
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update

@Mapper
interface UserMapper {
    @Select(
        """
        SELECT id, username, nickname, email, avatar_url, profile_background_url, role, status, level, created_at, updated_at
        FROM users
        WHERE id = #{id}
        LIMIT 1
        """
    )
    fun findById(id: Long): User?

    @Select(
        """
        SELECT id, username, nickname, email, avatar_url, profile_background_url, role, status, level, created_at, updated_at
        FROM users
        WHERE username = #{username}
        LIMIT 1
        """
    )
    fun findByUsername(username: String): User?

    @Select(
        """
        SELECT id, username, nickname, email, avatar_url, profile_background_url, role, status, level, created_at, updated_at
        FROM users
        WHERE email = #{email}
        LIMIT 1
        """
    )
    fun findByEmail(email: String): User?

    @Select(
        """
        SELECT id, username, nickname, email, avatar_url, profile_background_url, role, status, level, created_at, updated_at
        FROM users
        WHERE username = #{account} OR email = #{account}
        LIMIT 1
        """
    )
    fun findByAccount(account: String): User?

    @Select(
        """
        <script>
        SELECT id, username, nickname, email, avatar_url, profile_background_url, role, status, level, created_at, updated_at
        FROM users
        WHERE id IN
        <foreach item="id" collection="userIds" open="(" separator="," close=")">
            #{id}
        </foreach>
        </script>
        """
    )
    fun findByIds(@Param("userIds") userIds: List<Long>): List<User>

    @Insert(
        """
        INSERT INTO users (username, nickname, email, role, status, level, created_at, updated_at)
        VALUES (#{username}, #{nickname}, #{email}, #{role}, #{status}, #{level}, #{createdAt}, #{updatedAt})
        """
    )
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(user: User): Int

    @Update("UPDATE users SET avatar_url = #{avatarUrl}, updated_at = CURRENT_TIMESTAMP WHERE id = #{userId}")
    fun updateAvatar(@Param("userId") userId: Long, @Param("avatarUrl") avatarUrl: String): Int

    @Update("UPDATE users SET nickname = #{nickname}, updated_at = CURRENT_TIMESTAMP WHERE id = #{userId}")
    fun updateNickname(@Param("userId") userId: Long, @Param("nickname") nickname: String): Int

    @Update("UPDATE users SET status = #{status}, updated_at = CURRENT_TIMESTAMP WHERE id = #{userId}")
    fun updateStatus(@Param("userId") userId: Long, @Param("status") status: String): Int

    @Update(
        """
        UPDATE users
        SET nickname = #{nickname},
            avatar_url = #{avatarUrl},
            profile_background_url = CASE
                WHEN #{hasProfileBackgroundUrl} THEN #{profileBackgroundUrl}
                ELSE profile_background_url
            END,
            updated_at = CURRENT_TIMESTAMP
        WHERE id = #{userId}
        """
    )
    fun updateProfile(
        @Param("userId") userId: Long,
        @Param("nickname") nickname: String,
        @Param("avatarUrl") avatarUrl: String?,
        @Param("hasProfileBackgroundUrl") hasProfileBackgroundUrl: Boolean,
        @Param("profileBackgroundUrl") profileBackgroundUrl: String?,
    ): Int

    @Select("SELECT id, username, nickname, avatar_url, level, created_at FROM users WHERE status = 'ACTIVE' AND (LOWER(username) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(nickname) LIKE LOWER(CONCAT('%', #{keyword}, '%'))) ORDER BY created_at DESC LIMIT #{limit}")
    fun searchActiveUsers(@Param("keyword") keyword: String, @Param("limit") limit: Int): List<SearchUserRow>

    @Select("SELECT id, username, nickname, avatar_url, level, created_at FROM users WHERE status = 'ACTIVE' AND (LOWER(nickname) LIKE LOWER(CONCAT('%', #{keyword}, '%')))")
    fun searchActiveUserNicknameMatches(keyword: String): List<SearchUserRow>

    @Select("SELECT COUNT(1) FROM users WHERE status = 'ACTIVE' AND (LOWER(username) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(nickname) LIKE LOWER(CONCAT('%', #{keyword}, '%')))")
    fun countActiveUserMatches(keyword: String): Long

    @Select("SELECT id FROM users WHERE status = 'ACTIVE' AND (LOWER(username) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(nickname) LIKE LOWER(CONCAT('%', #{keyword}, '%'))) LIMIT #{limit}")
    fun searchByUsernameOrNickname(@Param("keyword") keyword: String, @Param("limit") limit: Int): List<UserIdRow>
}

data class SearchUserRow(
    val id: Long,
    val username: String,
    val nickname: String,
    val avatarUrl: String?,
    val level: Int,
    val createdAt: java.time.LocalDateTime?,
)

data class UserIdRow(val id: Long)
