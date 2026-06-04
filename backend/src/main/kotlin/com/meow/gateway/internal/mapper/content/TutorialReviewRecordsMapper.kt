package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.TutorialReviewRecords
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Param
import java.time.OffsetDateTime

@Mapper
interface TutorialReviewRecordsMapper {
    @Select("SELECT id, tutorial_id, community_id, actor_user_id, action, reason, created_at FROM tutorial_review_records WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): TutorialReviewRecords?

    @Select("SELECT COUNT(1) FROM tutorial_review_records WHERE tutorial_id = #{tutorialId} AND action = #{action}")
    fun countByTutorialIdAndAction(tutorialId: Long, action: String): Int

    @Select("SELECT id, tutorial_id, community_id, actor_user_id, action, reason, created_at FROM tutorial_review_records WHERE tutorial_id = #{tutorialId} ORDER BY created_at ASC, id ASC")
    fun listByTutorialId(tutorialId: Long): List<TutorialReviewRecords>

    @Select(
        """
        <script>
        SELECT tutorial_id AS tutorialId, MAX(created_at) AS createdAt
        FROM tutorial_review_records
        WHERE action = #{action}
          AND tutorial_id IN
        <foreach item="tutorialId" collection="tutorialIds" open="(" separator="," close=")">
            #{tutorialId}
        </foreach>
        GROUP BY tutorial_id
        </script>
        """
    )
    fun latestActionAtByTutorialIds(
        @Param("tutorialIds") tutorialIds: List<Long>,
        @Param("action") action: String,
    ): List<TutorialReviewActionAtRow>

    @Select(
        """
        <script>
        SELECT tutorial_id AS tutorialId, MAX(created_at) AS createdAt
        FROM tutorial_review_records
        WHERE action IN ('APPROVE', 'REJECT')
          AND tutorial_id IN
        <foreach item="tutorialId" collection="tutorialIds" open="(" separator="," close=")">
            #{tutorialId}
        </foreach>
        GROUP BY tutorial_id
        </script>
        """
    )
    fun latestReviewedAtByTutorialIds(@Param("tutorialIds") tutorialIds: List<Long>): List<TutorialReviewActionAtRow>

    @Insert("INSERT INTO tutorial_review_records (tutorial_id, community_id, actor_user_id, action, reason) VALUES (#{tutorialId}, #{communityId}, #{actorUserId}, #{action}, #{reason})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: TutorialReviewRecords): Int
}

data class TutorialReviewActionAtRow(
    val tutorialId: Long,
    val createdAt: OffsetDateTime,
)
