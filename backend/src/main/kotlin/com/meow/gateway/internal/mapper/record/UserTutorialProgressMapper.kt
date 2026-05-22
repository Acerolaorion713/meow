package com.meow.gateway.internal.mapper.record

import com.meow.record.entity.UserTutorialProgress
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

@Mapper
interface UserTutorialProgressMapper {
    @Select("SELECT id, user_id, tutorial_id, last_position_ms, progress_percent, current_step_index, first_viewed_at, last_viewed_at, completed_at, status, created_at, updated_at FROM user_tutorial_progress WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): UserTutorialProgress?

    @Insert("INSERT INTO user_tutorial_progress (user_id, tutorial_id, last_position_ms, progress_percent, current_step_index, first_viewed_at, last_viewed_at, completed_at, status) VALUES (#{userId}, #{tutorialId}, #{lastPositionMs}, #{progressPercent}, #{currentStepIndex}, #{firstViewedAt}, #{lastViewedAt}, #{completedAt}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: UserTutorialProgress): Int
}
