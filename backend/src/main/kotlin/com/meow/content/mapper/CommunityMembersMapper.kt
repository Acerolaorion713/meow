package com.meow.content.mapper

import com.meow.content.entity.CommunityMembers
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

@Mapper
interface CommunityMembersMapper {
    @Select("SELECT id, community_id, user_id, role, status, created_at, updated_at FROM community_members WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): CommunityMembers?

    @Insert("INSERT INTO community_members (community_id, user_id, role, status) VALUES (#{communityId}, #{userId}, #{role}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: CommunityMembers): Int
}
