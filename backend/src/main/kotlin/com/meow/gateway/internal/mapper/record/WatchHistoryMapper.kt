package com.meow.gateway.internal.mapper.record

import com.meow.record.entity.WatchHistory
import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update

@Mapper
interface WatchHistoryMapper {
    @Select("SELECT id, user_id, tutorial_id, position_ms, current_step_index, visited_at, created_at, updated_at FROM watch_history WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): WatchHistory?

    @Select("SELECT id, user_id, tutorial_id, position_ms, current_step_index, visited_at, created_at, updated_at FROM watch_history WHERE user_id = #{userId} AND tutorial_id = #{tutorialId} LIMIT 1")
    fun findByUserAndTutorial(@Param("userId") userId: Long, @Param("tutorialId") tutorialId: Long): WatchHistory?

    @Insert("INSERT INTO watch_history (user_id, tutorial_id, position_ms, current_step_index, visited_at) VALUES (#{userId}, #{tutorialId}, #{positionMs}, #{currentStepIndex}, #{visitedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: WatchHistory): Int

    @Insert(
        value = [
            """
        INSERT INTO watch_history (
          user_id,
          tutorial_id,
          position_ms,
          current_step_index,
          visited_at
        )
        VALUES (
          #{userId},
          #{tutorialId},
          #{positionMs},
          #{currentStepIndex},
          #{visitedAt}
        )
        ON CONFLICT (user_id, tutorial_id) DO UPDATE SET
          position_ms = EXCLUDED.position_ms,
          current_step_index = EXCLUDED.current_step_index,
          visited_at = EXCLUDED.visited_at,
          updated_at = EXCLUDED.visited_at
            """,
        ],
        databaseId = "postgresql",
    )
    @Insert(
        value = [
            """
        MERGE INTO watch_history AS target
        USING (
          VALUES (
            #{userId},
            #{tutorialId},
            #{positionMs},
            #{currentStepIndex},
            #{visitedAt}
          )
        ) AS source (
          user_id,
          tutorial_id,
          position_ms,
          current_step_index,
          visited_at
        )
        ON target.user_id = source.user_id AND target.tutorial_id = source.tutorial_id
        WHEN MATCHED THEN UPDATE SET
          position_ms = source.position_ms,
          current_step_index = source.current_step_index,
          visited_at = source.visited_at,
          updated_at = source.visited_at
        WHEN NOT MATCHED THEN INSERT (
          user_id,
          tutorial_id,
          position_ms,
          current_step_index,
          visited_at
        )
        VALUES (
          source.user_id,
          source.tutorial_id,
          source.position_ms,
          source.current_step_index,
          source.visited_at
        )
            """,
        ],
        databaseId = "h2",
    )
    fun upsertByUserAndTutorial(entity: WatchHistory): Int

    @Update(
        """
        UPDATE watch_history
        SET position_ms = #{positionMs},
            current_step_index = #{currentStepIndex},
            visited_at = #{visitedAt},
            updated_at = #{visitedAt}
        WHERE user_id = #{userId} AND tutorial_id = #{tutorialId}
        """
    )
    fun updateByUserAndTutorial(entity: WatchHistory): Int

    @Select(
        """
        <script>
        SELECT id, user_id, tutorial_id, position_ms, current_step_index, visited_at, created_at, updated_at
        FROM watch_history
        WHERE user_id = #{userId}
          <if test="tutorialIds != null">
            AND tutorial_id IN
            <foreach item="id" collection="tutorialIds" open="(" separator="," close=")">
                #{id}
            </foreach>
          </if>
        ORDER BY visited_at DESC, id DESC
        LIMIT #{limit} OFFSET #{offset}
        </script>
        """
    )
    fun listByUserId(
        @Param("userId") userId: Long,
        @Param("tutorialIds") tutorialIds: List<Long>?,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<WatchHistory>

    @Select(
        """
        <script>
        SELECT COUNT(1)
        FROM watch_history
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
    fun countByUserId(
        @Param("userId") userId: Long,
        @Param("tutorialIds") tutorialIds: List<Long>?,
    ): Long

    @Select("SELECT tutorial_id FROM watch_history WHERE user_id = #{userId} ORDER BY visited_at DESC, id DESC")
    fun listTutorialIdsByUserId(@Param("userId") userId: Long): List<Long>

    @Delete("DELETE FROM watch_history WHERE user_id = #{userId} AND tutorial_id = #{tutorialId}")
    fun deleteByUserAndTutorial(@Param("userId") userId: Long, @Param("tutorialId") tutorialId: Long): Int

    @Delete(
        """
        <script>
        DELETE FROM watch_history
        WHERE user_id = #{userId}
          AND tutorial_id IN
        <foreach item="tutorialId" collection="tutorialIds" open="(" separator="," close=")">
            #{tutorialId}
        </foreach>
        </script>
        """
    )
    fun deleteByUserIdAndTutorialIds(@Param("userId") userId: Long, @Param("tutorialIds") tutorialIds: List<Long>): Int

    @Delete("DELETE FROM watch_history WHERE user_id = #{userId}")
    fun deleteByUserId(@Param("userId") userId: Long): Int
}
