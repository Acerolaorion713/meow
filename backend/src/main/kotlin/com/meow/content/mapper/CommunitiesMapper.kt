package com.meow.content.mapper

import com.meow.content.entity.Communities
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

@Mapper
interface CommunitiesMapper {
    @Select("SELECT id, name, slug, description, cover_url, status, created_by, created_at, updated_at, deleted_at FROM communities WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): Communities?

    @Insert("INSERT INTO communities (name, slug, description, cover_url, status, created_by) VALUES (#{name}, #{slug}, #{description}, #{coverUrl}, #{status}, #{createdBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: Communities): Int
}
