package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.Tutorials
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update
import org.apache.ibatis.annotations.Param

@Mapper
interface TutorialsMapper {
    @Select("SELECT id, community_id, author_user_id, title, summary, cover_url, cover_updated_at, source_url, source_updated_at, public_source_url, public_source_updated_at, primary_video_id, primary_video_updated_at, status, review_status, reviewed_by, reviewed_at, rejected_reason, published_at, created_at, updated_at, deleted_at FROM tutorials WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): Tutorials?

    @Insert("INSERT INTO tutorials (community_id, author_user_id, title, summary, status, review_status) VALUES (#{communityId}, #{authorUserId}, #{title}, #{summary}, #{status}, #{reviewStatus})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: Tutorials): Int

    @Update("UPDATE tutorials SET primary_video_id = #{videoId}, primary_video_updated_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP WHERE id = #{tutorialId}")
    fun updatePrimaryVideo(@Param("tutorialId") tutorialId: Long, @Param("videoId") videoId: Long): Int

    @Update("UPDATE tutorials SET review_status = 'APPROVED', reviewed_by = #{actorUserId}, reviewed_at = CURRENT_TIMESTAMP, rejected_reason = NULL, updated_at = CURRENT_TIMESTAMP WHERE id = #{tutorialId}")
    fun approveReview(@Param("tutorialId") tutorialId: Long, @Param("actorUserId") actorUserId: Long): Int
}
