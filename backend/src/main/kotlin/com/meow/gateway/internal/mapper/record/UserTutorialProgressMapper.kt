package com.meow.gateway.internal.mapper.record

import com.meow.record.entity.UserTutorialProgress
import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update

@Mapper
interface UserTutorialProgressMapper {
    @Select("SELECT id, user_id, tutorial_id, last_position_ms, progress_percent, current_step_index, first_viewed_at, last_viewed_at, completed_at, status, created_at, updated_at FROM user_tutorial_progress WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): UserTutorialProgress?

    @Insert("INSERT INTO user_tutorial_progress (user_id, tutorial_id, last_position_ms, progress_percent, current_step_index, first_viewed_at, last_viewed_at, completed_at, status) VALUES (#{userId}, #{tutorialId}, #{lastPositionMs}, #{progressPercent}, #{currentStepIndex}, #{firstViewedAt}, #{lastViewedAt}, #{completedAt}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: UserTutorialProgress): Int

    @Insert(
        value = [
            """
        INSERT INTO user_tutorial_progress (
          user_id,
          tutorial_id,
          last_position_ms,
          progress_percent,
          current_step_index,
          first_viewed_at,
          last_viewed_at,
          completed_at,
          status
        )
        VALUES (
          #{userId},
          #{tutorialId},
          #{lastPositionMs},
          #{progressPercent},
          #{currentStepIndex},
          #{firstViewedAt},
          #{lastViewedAt},
          #{completedAt},
          #{status}
        )
        ON CONFLICT (user_id, tutorial_id) DO UPDATE SET
          last_position_ms = EXCLUDED.last_position_ms,
          progress_percent = EXCLUDED.progress_percent,
          current_step_index = EXCLUDED.current_step_index,
          last_viewed_at = EXCLUDED.last_viewed_at,
          completed_at = EXCLUDED.completed_at,
          status = EXCLUDED.status,
          updated_at = EXCLUDED.last_viewed_at
            """,
        ],
        databaseId = "postgresql",
    )
    @Insert(
        value = [
            """
        MERGE INTO user_tutorial_progress AS target
        USING (
          VALUES (
            #{userId},
            #{tutorialId},
            #{lastPositionMs},
            #{progressPercent},
            #{currentStepIndex},
            #{firstViewedAt},
            #{lastViewedAt},
            #{completedAt},
            #{status}
          )
        ) AS source (
          user_id,
          tutorial_id,
          last_position_ms,
          progress_percent,
          current_step_index,
          first_viewed_at,
          last_viewed_at,
          completed_at,
          status
        )
        ON target.user_id = source.user_id AND target.tutorial_id = source.tutorial_id
        WHEN MATCHED THEN UPDATE SET
          last_position_ms = source.last_position_ms,
          progress_percent = source.progress_percent,
          current_step_index = source.current_step_index,
          last_viewed_at = source.last_viewed_at,
          completed_at = source.completed_at,
          status = source.status,
          updated_at = source.last_viewed_at
        WHEN NOT MATCHED THEN INSERT (
          user_id,
          tutorial_id,
          last_position_ms,
          progress_percent,
          current_step_index,
          first_viewed_at,
          last_viewed_at,
          completed_at,
          status
        )
        VALUES (
          source.user_id,
          source.tutorial_id,
          source.last_position_ms,
          source.progress_percent,
          source.current_step_index,
          source.first_viewed_at,
          source.last_viewed_at,
          source.completed_at,
          source.status
        )
            """,
        ],
        databaseId = "h2",
    )
    fun upsertByUserAndTutorial(entity: UserTutorialProgress): Int

    @Select("SELECT id, user_id, tutorial_id, last_position_ms, progress_percent, current_step_index, first_viewed_at, last_viewed_at, completed_at, status, created_at, updated_at FROM user_tutorial_progress WHERE user_id = #{userId} AND tutorial_id = #{tutorialId} LIMIT 1")
    fun findByUserAndTutorial(@Param("userId") userId: Long, @Param("tutorialId") tutorialId: Long): UserTutorialProgress?

    @Select(
        """
        <script>
        SELECT id, user_id, tutorial_id, last_position_ms, progress_percent, current_step_index, first_viewed_at, last_viewed_at, completed_at, status, created_at, updated_at
        FROM user_tutorial_progress
        WHERE user_id = #{userId}
          AND tutorial_id IN
        <foreach item="tutorialId" collection="tutorialIds" open="(" separator="," close=")">
            #{tutorialId}
        </foreach>
        </script>
        """
    )
    fun findByUserAndTutorialIds(@Param("userId") userId: Long, @Param("tutorialIds") tutorialIds: List<Long>): List<UserTutorialProgress>

    @Select("SELECT id, user_id, tutorial_id, last_position_ms, progress_percent, current_step_index, first_viewed_at, last_viewed_at, completed_at, status, created_at, updated_at FROM user_tutorial_progress WHERE user_id = #{userId} ORDER BY COALESCE(last_viewed_at, updated_at) DESC, id DESC LIMIT #{limit}")
    fun listRecentByUser(@Param("userId") userId: Long, @Param("limit") limit: Int): List<UserTutorialProgress>

    @Update(
        """
        UPDATE user_tutorial_progress
        SET last_position_ms = #{lastPositionMs},
            progress_percent = #{progressPercent},
            current_step_index = #{currentStepIndex},
            last_viewed_at = #{lastViewedAt},
            completed_at = #{completedAt},
            status = #{status},
            updated_at = #{lastViewedAt}
        WHERE user_id = #{userId} AND tutorial_id = #{tutorialId}
        """
    )
    fun updateByUserAndTutorial(entity: UserTutorialProgress): Int

    @Select(
        """
        <script>
        SELECT id, user_id, tutorial_id, last_position_ms, progress_percent, current_step_index,
               first_viewed_at, last_viewed_at, completed_at, status, created_at, updated_at
        FROM user_tutorial_progress
        WHERE user_id = #{userId}
          <if test="status != null and status != ''">
            AND status = #{status}
          </if>
          <if test="tutorialIds != null">
            AND tutorial_id IN
            <foreach item="id" collection="tutorialIds" open="(" separator="," close=")">
                #{id}
            </foreach>
          </if>
        ORDER BY
          <choose>
            <when test="sort == 'FIRST_VIEWED_DESC'">first_viewed_at DESC NULLS LAST, id DESC</when>
            <when test="sort == 'PROGRESS_DESC'">progress_percent DESC, id DESC</when>
            <otherwise>COALESCE(last_viewed_at, updated_at) DESC, id DESC</otherwise>
          </choose>
        LIMIT #{limit} OFFSET #{offset}
        </script>
        """
    )
    fun listByUserId(
        @Param("userId") userId: Long,
        @Param("status") status: String?,
        @Param("sort") sort: String?,
        @Param("tutorialIds") tutorialIds: List<Long>?,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<UserTutorialProgress>

    @Select(
        """
        <script>
        SELECT COUNT(1)
        FROM user_tutorial_progress
        WHERE user_id = #{userId}
          <if test="status != null and status != ''">
            AND status = #{status}
          </if>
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
        @Param("status") status: String?,
        @Param("tutorialIds") tutorialIds: List<Long>?,
    ): Long

    @Select(
        """
        <script>
        SELECT tutorial_id
        FROM user_tutorial_progress
        WHERE user_id = #{userId}
          <if test="status != null and status != ''">
            AND status = #{status}
          </if>
        </script>
        """
    )
    fun listTutorialIdsByUserId(@Param("userId") userId: Long, @Param("status") status: String?): List<Long>

    @Delete("DELETE FROM user_tutorial_progress WHERE user_id = #{userId} AND tutorial_id = #{tutorialId}")
    fun deleteByUserAndTutorial(@Param("userId") userId: Long, @Param("tutorialId") tutorialId: Long): Int

    @Delete(
        """
        <script>
        DELETE FROM user_tutorial_progress
        WHERE user_id = #{userId}
          AND tutorial_id IN
        <foreach item="tutorialId" collection="tutorialIds" open="(" separator="," close=")">
            #{tutorialId}
        </foreach>
        </script>
        """
    )
    fun deleteByUserIdAndTutorialIds(@Param("userId") userId: Long, @Param("tutorialIds") tutorialIds: List<Long>): Int

    @Delete("DELETE FROM user_tutorial_progress WHERE user_id = #{userId}")
    fun deleteByUserId(userId: Long): Int
}
