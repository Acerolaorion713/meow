package com.meow.gateway.internal.mapper.record

import com.meow.record.entity.CommunityFollows
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Delete

data class CommunityFollowerCountRow(
    val communityId: Long,
    val followerCount: Long,
)

@Mapper
interface CommunityFollowsMapper {
    @Select("SELECT id, user_id, community_id, created_at FROM community_follows WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): CommunityFollows?

    @Select("SELECT id, user_id, community_id, created_at FROM community_follows WHERE user_id = #{userId} AND community_id = #{communityId} LIMIT 1")
    fun findByUserIdAndCommunityId(@Param("userId") userId: Long, @Param("communityId") communityId: Long): CommunityFollows?

    @Select("SELECT COUNT(1) FROM community_follows WHERE community_id = #{communityId}")
    fun countByCommunityId(communityId: Long): Long

    @Select(
        """
        <script>
        SELECT community_id AS communityId, COUNT(1) AS followerCount
        FROM community_follows
        WHERE community_id IN
        <foreach item="communityId" collection="communityIds" open="(" separator="," close=")">
            #{communityId}
        </foreach>
        GROUP BY community_id
        </script>
        """
    )
    fun countByCommunityIds(@Param("communityIds") communityIds: List<Long>): List<CommunityFollowerCountRow>

    @Select("SELECT EXISTS(SELECT 1 FROM community_follows WHERE user_id = #{userId} AND community_id = #{communityId})")
    fun existsByUserIdAndCommunityId(@Param("userId") userId: Long, @Param("communityId") communityId: Long): Boolean

    @Delete("DELETE FROM community_follows WHERE user_id = #{userId} AND community_id = #{communityId}")
    fun deleteByUserIdAndCommunityId(@Param("userId") userId: Long, @Param("communityId") communityId: Long): Int

    @Insert("INSERT INTO community_follows (user_id, community_id) VALUES (#{userId}, #{communityId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: CommunityFollows): Int
}
