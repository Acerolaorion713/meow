package com.meow.gateway.internal.mapper.record

import com.meow.record.entity.UserFollows
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Delete

@Mapper
interface UserFollowsMapper {
    @Select("SELECT id, follower_user_id, target_user_id, created_at FROM user_follows WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): UserFollows?

    @Insert("INSERT INTO user_follows (follower_user_id, target_user_id) VALUES (#{followerUserId}, #{targetUserId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: UserFollows): Int

    @Select("SELECT id, follower_user_id, target_user_id, created_at FROM user_follows WHERE follower_user_id = #{followerUserId} AND target_user_id = #{targetUserId} LIMIT 1")
    fun findByFollowerAndTarget(@Param("followerUserId") followerUserId: Long, @Param("targetUserId") targetUserId: Long): UserFollows?

    @Delete("DELETE FROM user_follows WHERE follower_user_id = #{followerUserId} AND target_user_id = #{targetUserId}")
    fun deleteByFollowerAndTarget(@Param("followerUserId") followerUserId: Long, @Param("targetUserId") targetUserId: Long): Int

    @Select(
        """
        <script>
        SELECT target_user_id AS userId, COUNT(1) AS count
        FROM user_follows
        WHERE target_user_id IN
        <foreach item="userId" collection="userIds" open="(" separator="," close=")">
            #{userId}
        </foreach>
        GROUP BY target_user_id
        </script>
        """
    )
    fun countByTargetUserIds(@Param("userIds") userIds: List<Long>): List<RecordUserCountRow>

    @Select(
        """
        <script>
        SELECT target_user_id
        FROM user_follows
        WHERE follower_user_id = #{viewerUserId}
          AND target_user_id IN
        <foreach item="userId" collection="userIds" open="(" separator="," close=")">
            #{userId}
        </foreach>
        </script>
        """
    )
    fun findFollowedUserIds(@Param("viewerUserId") viewerUserId: Long, @Param("userIds") userIds: List<Long>): List<Long>

    @Select("SELECT id, follower_user_id, target_user_id, created_at FROM user_follows WHERE follower_user_id = #{followerUserId} ORDER BY created_at DESC, id DESC LIMIT #{limit} OFFSET #{offset}")
    fun listByFollowerUserId(@Param("followerUserId") followerUserId: Long, @Param("limit") limit: Int, @Param("offset") offset: Int): List<UserFollows>

    @Select("SELECT COUNT(1) FROM user_follows WHERE follower_user_id = #{followerUserId}")
    fun countByFollowerUserId(followerUserId: Long): Long
}

data class RecordUserCountRow(
    val userId: Long,
    val count: Long,
)
