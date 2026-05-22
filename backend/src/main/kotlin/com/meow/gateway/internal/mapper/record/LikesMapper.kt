package com.meow.gateway.internal.mapper.record

import com.meow.record.entity.Likes
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

@Mapper
interface LikesMapper {
    @Select("SELECT id, user_id, tutorial_id, created_at FROM likes WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): Likes?

    @Insert("INSERT INTO likes (user_id, tutorial_id) VALUES (#{userId}, #{tutorialId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: Likes): Int
}
