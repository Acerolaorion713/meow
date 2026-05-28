package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.Tutorials
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update
import org.apache.ibatis.annotations.Param
import java.time.OffsetDateTime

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

    @Update("UPDATE tutorials SET source_url = #{sourceUrl}, source_updated_at = #{now}, public_source_url = #{publicSourceUrl}, public_source_updated_at = #{now}, updated_at = #{now} WHERE id = #{tutorialId}")
    fun updateSource(
        @Param("tutorialId") tutorialId: Long,
        @Param("sourceUrl") sourceUrl: String,
        @Param("publicSourceUrl") publicSourceUrl: String?,
        @Param("now") now: OffsetDateTime,
    ): Int

    @Update("UPDATE tutorials SET cover_url = #{coverUrl}, cover_updated_at = #{now}, updated_at = #{now} WHERE id = #{tutorialId}")
    fun updateCover(
        @Param("tutorialId") tutorialId: Long,
        @Param("coverUrl") coverUrl: String,
        @Param("now") now: OffsetDateTime,
    ): Int

    @Update(
        """
        UPDATE tutorials
        SET status = 'PUBLISHED',
            published_at = COALESCE(published_at, #{now}),
            updated_at = #{now}
        WHERE id = #{tutorialId}
          AND primary_video_id = #{videoId}
          AND review_status = 'APPROVED'
          AND status <> 'PUBLISHED'
        """
    )
    fun publishIfApprovedPrimaryReady(
        @Param("tutorialId") tutorialId: Long,
        @Param("videoId") videoId: Long,
        @Param("now") now: OffsetDateTime,
    ): Int

    @Select(
        """
        <script>
        SELECT id, community_id, author_user_id, title, summary, cover_url, cover_updated_at, source_url, source_updated_at, public_source_url, public_source_updated_at, primary_video_id, primary_video_updated_at, status, review_status, reviewed_by, reviewed_at, rejected_reason, published_at, created_at, updated_at, deleted_at
        FROM tutorials
        WHERE status = 'PUBLISHED'
          AND deleted_at IS NULL
          AND EXISTS (
            SELECT 1 FROM videos v
            WHERE v.tutorial_id = tutorials.id
              AND v.id = tutorials.primary_video_id
              AND v.role = 'PRIMARY'
              AND v.status = 'READY'
              AND v.deleted_at IS NULL
          )
          <if test="keyword != null and keyword != ''">
            AND (LOWER(title) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(summary) LIKE LOWER(CONCAT('%', #{keyword}, '%')))
          </if>
        ORDER BY published_at DESC NULLS LAST, id DESC
        LIMIT #{limit} OFFSET #{offset}
        </script>
        """
    )
    fun listPublishedPlayableCandidates(
        @Param("keyword") keyword: String?,
        @Param("offset") offset: Int,
        @Param("limit") limit: Int,
    ): List<Tutorials>

    @Select(
        """
        <script>
        SELECT id, community_id, author_user_id, title, summary, cover_url, cover_updated_at, source_url, source_updated_at, public_source_url, public_source_updated_at, primary_video_id, primary_video_updated_at, status, review_status, reviewed_by, reviewed_at, rejected_reason, published_at, created_at, updated_at, deleted_at
        FROM tutorials
        WHERE status = 'PUBLISHED'
          AND deleted_at IS NULL
          AND id IN
        <foreach item="tutorialId" collection="tutorialIds" open="(" separator="," close=")">
            #{tutorialId}
        </foreach>
          AND EXISTS (
            SELECT 1 FROM videos v
            WHERE v.tutorial_id = tutorials.id
              AND v.id = tutorials.primary_video_id
              AND v.role = 'PRIMARY'
              AND v.status = 'READY'
              AND v.deleted_at IS NULL
          )
        </script>
        """
    )
    fun findPublishedPlayableByIds(@Param("tutorialIds") tutorialIds: List<Long>): List<Tutorials>

    @Select(
        """
        <script>
        SELECT COUNT(1)
        FROM tutorials
        WHERE status = 'PUBLISHED'
          AND deleted_at IS NULL
          AND EXISTS (
            SELECT 1 FROM videos v
            WHERE v.tutorial_id = tutorials.id
              AND v.id = tutorials.primary_video_id
              AND v.role = 'PRIMARY'
              AND v.status = 'READY'
              AND v.deleted_at IS NULL
          )
          <if test="keyword != null and keyword != ''">
            AND (LOWER(title) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(summary) LIKE LOWER(CONCAT('%', #{keyword}, '%')))
          </if>
        </script>
        """
    )
    fun countPublishedCandidates(@Param("keyword") keyword: String?): Long
}
