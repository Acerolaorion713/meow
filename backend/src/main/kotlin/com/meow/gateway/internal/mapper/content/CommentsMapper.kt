package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.Comments
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

@Mapper
interface CommentsMapper {
    @Select("SELECT id, tutorial_id, parent_id, root_id, author_user_id, content, status, created_at, updated_at, deleted_at FROM comments WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): Comments?

    @Insert("INSERT INTO comments (tutorial_id, parent_id, root_id, author_user_id, content, status) VALUES (#{tutorialId}, #{parentId}, #{rootId}, #{authorUserId}, #{content}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: Comments): Int
}
