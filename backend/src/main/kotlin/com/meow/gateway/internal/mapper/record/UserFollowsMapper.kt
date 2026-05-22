package com.meow.gateway.internal.mapper.record

import com.meow.record.entity.UserFollows
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

@Mapper
interface UserFollowsMapper {
    @Select("SELECT id, follower_user_id, target_user_id, created_at FROM user_follows WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): UserFollows?

    @Insert("INSERT INTO user_follows (follower_user_id, target_user_id) VALUES (#{followerUserId}, #{targetUserId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: UserFollows): Int
}
