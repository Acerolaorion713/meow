package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.CommunityMembers
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select

@Mapper
interface CommunityMembersMapper {
    @Select("SELECT id, community_id, user_id, role, status, created_at, updated_at FROM community_members WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): CommunityMembers?

    @Select("SELECT id, community_id, user_id, role, status, created_at, updated_at FROM community_members WHERE community_id = #{communityId} AND user_id = #{userId} LIMIT 1")
    fun findByCommunityIdAndUserId(@Param("communityId") communityId: Long, @Param("userId") userId: Long): CommunityMembers?

    @Insert("INSERT INTO community_members (community_id, user_id, role, status) VALUES (#{communityId}, #{userId}, #{role}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: CommunityMembers): Int
}
