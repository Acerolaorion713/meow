package com.meow.record.mapper

import com.meow.record.entity.CommunityFollows
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

@Mapper
interface CommunityFollowsMapper {
    @Select("SELECT id, user_id, community_id, created_at FROM community_follows WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): CommunityFollows?

    @Insert("INSERT INTO community_follows (user_id, community_id) VALUES (#{userId}, #{communityId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: CommunityFollows): Int
}
