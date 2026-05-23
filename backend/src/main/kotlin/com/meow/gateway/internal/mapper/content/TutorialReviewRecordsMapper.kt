package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.TutorialReviewRecords
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

@Mapper
interface TutorialReviewRecordsMapper {
    @Select("SELECT id, tutorial_id, community_id, actor_user_id, action, reason, created_at FROM tutorial_review_records WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): TutorialReviewRecords?

    @Select("SELECT COUNT(1) FROM tutorial_review_records WHERE tutorial_id = #{tutorialId} AND action = #{action}")
    fun countByTutorialIdAndAction(tutorialId: Long, action: String): Int

    @Insert("INSERT INTO tutorial_review_records (tutorial_id, community_id, actor_user_id, action, reason) VALUES (#{tutorialId}, #{communityId}, #{actorUserId}, #{action}, #{reason})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: TutorialReviewRecords): Int
}
