package com.meow.gateway.internal.mapper.record

import com.meow.record.entity.UserTutorialProgress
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
}
