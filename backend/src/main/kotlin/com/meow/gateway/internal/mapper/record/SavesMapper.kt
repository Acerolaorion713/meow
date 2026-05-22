package com.meow.gateway.internal.mapper.record

import com.meow.record.entity.Saves
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

@Mapper
interface SavesMapper {
    @Select("SELECT id, user_id, tutorial_id, created_at FROM saves WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): Saves?

    @Insert("INSERT INTO saves (user_id, tutorial_id) VALUES (#{userId}, #{tutorialId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: Saves): Int
}
