package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.Comments
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update

@Mapper
interface CommentsMapper {
    @Select("SELECT id, tutorial_id, parent_id, root_id, author_user_id, content, status, created_at, updated_at, deleted_at FROM comments WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): Comments?

    @Select(
        """
        SELECT id, tutorial_id, parent_id, root_id, author_user_id, content, status, created_at, updated_at, deleted_at
        FROM comments
        WHERE tutorial_id = #{tutorialId}
          AND parent_id IS NULL
          AND status = 'NORMAL'
          AND deleted_at IS NULL
        ORDER BY created_at DESC, id DESC
        LIMIT #{limit} OFFSET #{offset}
        """
    )
    fun listTopLevelNormal(@Param("tutorialId") tutorialId: Long, @Param("offset") offset: Int, @Param("limit") limit: Int): List<Comments>

    @Select(
        """
        SELECT COUNT(1)
        FROM comments
        WHERE tutorial_id = #{tutorialId}
          AND parent_id IS NULL
          AND status = 'NORMAL'
          AND deleted_at IS NULL
        """
    )
    fun countTopLevelNormal(@Param("tutorialId") tutorialId: Long): Long

    @Select(
        """
        <script>
        SELECT id, tutorial_id, parent_id, root_id, author_user_id, content, status, created_at, updated_at, deleted_at
        FROM comments
        WHERE status = 'NORMAL'
          AND deleted_at IS NULL
          AND root_id IN
        <foreach item="rootId" collection="rootIds" open="(" separator="," close=")">
            #{rootId}
        </foreach>
        ORDER BY created_at ASC, id ASC
        </script>
        """
    )
    fun listNormalRepliesByRootIds(@Param("rootIds") rootIds: List<Long>): List<Comments>

    @Select(
        """
        <script>
        SELECT root_id AS commentId, COUNT(1) AS count
        FROM comments
        WHERE status = 'NORMAL'
          AND deleted_at IS NULL
          AND root_id IN
        <foreach item="rootId" collection="rootIds" open="(" separator="," close=")">
            #{rootId}
        </foreach>
        GROUP BY root_id
        </script>
        """
    )
    fun countRepliesByRootIds(@Param("rootIds") rootIds: List<Long>): List<CommentCountRow>

    @Select(
        """
        SELECT id, tutorial_id, parent_id, root_id, author_user_id, content, status, created_at, updated_at, deleted_at
        FROM comments
        WHERE tutorial_id = #{tutorialId}
          AND (id = #{rootId} OR root_id = #{rootId})
        ORDER BY created_at ASC, id ASC
        """
    )
    fun listThreadByRootId(@Param("tutorialId") tutorialId: Long, @Param("rootId") rootId: Long): List<Comments>

    @Insert("INSERT INTO comments (tutorial_id, parent_id, root_id, author_user_id, content, status) VALUES (#{tutorialId}, #{parentId}, #{rootId}, #{authorUserId}, #{content}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: Comments): Int

    @Update(
        """
        <script>
        UPDATE comments
        SET deleted_at = #{deletedAt},
            updated_at = #{deletedAt}
        WHERE deleted_at IS NULL
          AND id IN
        <foreach item="commentId" collection="commentIds" open="(" separator="," close=")">
            #{commentId}
        </foreach>
        </script>
        """
    )
    fun softDeleteByIds(@Param("commentIds") commentIds: List<Long>, @Param("deletedAt") deletedAt: java.time.OffsetDateTime): Int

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

data class CommentCountRow(
    val commentId: Long,
    val count: Long,
)
