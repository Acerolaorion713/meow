package com.meow.gateway.internal.mapper.record

import com.meow.record.entity.UserNote
import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update

@Mapper
interface UserNotesMapper {
    @Select(
        "SELECT id, user_id, tutorial_id, content, content_type, created_at, updated_at " +
            "FROM user_notes WHERE user_id = #{userId} AND tutorial_id = #{tutorialId} LIMIT 1"
    )
    fun findByUserAndTutorial(@Param("userId") userId: Long, @Param("tutorialId") tutorialId: Long): UserNote?

    @Insert("INSERT INTO user_notes (user_id, tutorial_id, content, content_type) VALUES (#{userId}, #{tutorialId}, #{content}, #{contentType})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: UserNote): Int

    @Insert(
        value = [
            """
        INSERT INTO user_notes (
          user_id,
          tutorial_id,
          content,
          content_type
        )
        VALUES (
          #{userId},
          #{tutorialId},
          #{content},
          #{contentType}
        )
        ON CONFLICT (user_id, tutorial_id) DO UPDATE SET
          content = EXCLUDED.content,
          content_type = EXCLUDED.content_type,
          updated_at = CURRENT_TIMESTAMP
            """,
        ],
        databaseId = "postgresql",
    )
    @Insert(
        value = [
            """
        MERGE INTO user_notes AS target
        USING (
          VALUES (
            #{userId},
            #{tutorialId},
            #{content},
            #{contentType}
          )
        ) AS source (
          user_id,
          tutorial_id,
          content,
          content_type
        )
        ON target.user_id = source.user_id AND target.tutorial_id = source.tutorial_id
        WHEN MATCHED THEN UPDATE SET
          content = source.content,
          content_type = source.content_type,
          updated_at = CURRENT_TIMESTAMP
        WHEN NOT MATCHED THEN INSERT (
          user_id,
          tutorial_id,
          content,
          content_type
        )
        VALUES (
          source.user_id,
          source.tutorial_id,
          source.content,
          source.content_type
        )
            """,
        ],
        databaseId = "h2",
    )
    fun upsertByUserAndTutorial(entity: UserNote): Int

    @Delete("DELETE FROM user_notes WHERE user_id = #{userId} AND tutorial_id = #{tutorialId}")
    fun deleteByUserAndTutorial(@Param("userId") userId: Long, @Param("tutorialId") tutorialId: Long): Int

    @Delete(
        """
        <script>
        DELETE FROM user_notes
        WHERE user_id = #{userId}
          AND tutorial_id IN
        <foreach item="tutorialId" collection="tutorialIds" open="(" separator="," close=")">
            #{tutorialId}
        </foreach>
        </script>
        """
    )
    fun deleteByUserIdAndTutorialIds(@Param("userId") userId: Long, @Param("tutorialIds") tutorialIds: List<Long>): Int

    @Delete("DELETE FROM user_notes WHERE user_id = #{userId}")
    fun deleteByUserId(@Param("userId") userId: Long): Int

    @Select(
        """
        <script>
        SELECT id, user_id, tutorial_id, content, content_type, created_at, updated_at
        FROM user_notes
        WHERE user_id = #{userId}
          <if test="tutorialIds != null">
            AND tutorial_id IN
            <foreach item="id" collection="tutorialIds" open="(" separator="," close=")">
                #{id}
            </foreach>
          </if>
        ORDER BY updated_at DESC, id DESC
        LIMIT #{limit} OFFSET #{offset}
        </script>
        """
    )
    fun listByUserId(
        @Param("userId") userId: Long,
        @Param("tutorialIds") tutorialIds: List<Long>?,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<UserNote>

    @Select(
        """
        <script>
        SELECT COUNT(1)
        FROM user_notes
        WHERE user_id = #{userId}
          <if test="tutorialIds != null">
            AND tutorial_id IN
            <foreach item="id" collection="tutorialIds" open="(" separator="," close=")">
                #{id}
            </foreach>
          </if>
        </script>
        """
    )
    fun countByUserId(@Param("userId") userId: Long, @Param("tutorialIds") tutorialIds: List<Long>?): Long

    @Select("SELECT tutorial_id FROM user_notes WHERE user_id = #{userId} ORDER BY updated_at DESC, id DESC")
    fun listTutorialIdsByUserId(@Param("userId") userId: Long): List<Long>
}
