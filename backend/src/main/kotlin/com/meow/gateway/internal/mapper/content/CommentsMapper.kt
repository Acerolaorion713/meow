package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.Comments
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select

@Mapper
interface CommentsMapper {
    @Select("SELECT id, tutorial_id, parent_id, root_id, author_user_id, content, status, created_at, updated_at, deleted_at FROM comments WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): Comments?

    @Insert("INSERT INTO comments (tutorial_id, parent_id, root_id, author_user_id, content, status) VALUES (#{tutorialId}, #{parentId}, #{rootId}, #{authorUserId}, #{content}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: Comments): Int

    @Select(
        """
        <script>
        SELECT tutorial_id AS tutorialId, COUNT(1) AS count
        FROM comments
        WHERE status = 'NORMAL'
          AND deleted_at IS NULL
          AND tutorial_id IN
        <foreach item="tutorialId" collection="tutorialIds" open="(" separator="," close=")">
            #{tutorialId}
        </foreach>
        GROUP BY tutorial_id
        </script>
        """
    )
    fun countByTutorialIds(@Param("tutorialIds") tutorialIds: List<Long>): List<TutorialCountRow>
}

data class TutorialCountRow(
    val tutorialId: Long,
    val count: Long,
)
