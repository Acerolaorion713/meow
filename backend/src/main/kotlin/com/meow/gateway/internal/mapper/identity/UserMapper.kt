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
        SELECT id, username, nickname, email, avatar_url, role, status, level, created_at, updated_at
        FROM users
        WHERE id = #{id}
        LIMIT 1
        """
    )
    fun findById(id: Long): User?

    @Select(
        """
        SELECT id, username, nickname, email, avatar_url, role, status, level, created_at, updated_at
        FROM users
        WHERE username = #{username}
        LIMIT 1
        """
    )
    fun findByUsername(username: String): User?

    @Select(
        """
        SELECT id, username, nickname, email, avatar_url, role, status, level, created_at, updated_at
        FROM users
        WHERE email = #{email}
        LIMIT 1
        """
    )
    fun findByEmail(email: String): User?

    @Select(
        """
        SELECT id, username, nickname, email, avatar_url, role, status, level, created_at, updated_at
        FROM users
        WHERE username = #{account} OR email = #{account}
        LIMIT 1
        """
    )
    fun findByAccount(account: String): User?

    @Select(
        """
        <script>
        SELECT id, username, nickname, email, avatar_url, role, status, level, created_at, updated_at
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
        SET nickname = #{nickname}, avatar_url = #{avatarUrl}, updated_at = CURRENT_TIMESTAMP
        WHERE id = #{userId}
        """
    )
    fun updateProfile(@Param("userId") userId: Long, @Param("nickname") nickname: String, @Param("avatarUrl") avatarUrl: String?): Int
}
