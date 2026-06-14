package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.Tutorials
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update
import org.apache.ibatis.annotations.Param
import java.time.OffsetDateTime

data class CommunityTutorialCountRow(
    val communityId: Long,
    val count: Long,
)

data class CommunityLatestPublishedAtRow(
    val communityId: Long,
    val latestPublishedAt: OffsetDateTime,
)

data class SearchTutorialRow(
    val tutorialId: Long,
    val authorUserId: Long,
    val title: String,
    val summary: String?,
    val coverUrl: String?,
    val communityName: String,
    val communityId: Long,
    val communitySlug: String,
    val durationMs: Long?,
    val publishedAt: OffsetDateTime?,
    val createdAt: OffsetDateTime,
)

@Mapper
interface TutorialsMapper {
    @Select("SELECT id, community_id, author_user_id, title, summary, cover_url, cover_updated_at, source_url, source_updated_at, public_source_url, public_source_updated_at, primary_video_id, primary_video_updated_at, status, review_status, reviewed_by, reviewed_at, rejected_reason, published_at, created_at, updated_at, deleted_at FROM tutorials WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): Tutorials?

    @Select(
        """
        <script>
        SELECT id, community_id, author_user_id, title, summary, cover_url, cover_updated_at, source_url, source_updated_at,
               public_source_url, public_source_updated_at, primary_video_id, primary_video_updated_at,
               status, review_status, reviewed_by, reviewed_at, rejected_reason, published_at, created_at, updated_at, deleted_at
        FROM tutorials
        WHERE id IN
        <foreach item="id" collection="ids" open="(" separator="," close=")">
            #{id}
        </foreach>
        </script>
        """
    )
    fun findByIds(@Param("ids") ids: List<Long>): List<Tutorials>

    @Select(
        """
        <script>
        SELECT id, community_id, author_user_id, title, summary, cover_url, cover_updated_at, source_url, source_updated_at, public_source_url, public_source_updated_at, primary_video_id, primary_video_updated_at, status, review_status, reviewed_by, reviewed_at, rejected_reason, published_at, created_at, updated_at, deleted_at
        FROM tutorials
        WHERE deleted_at IS NULL
          AND status != 'DELETED'
          <if test="authorUserId != null">
            AND author_user_id = #{authorUserId}
          </if>
          <if test="status != null and status != ''">
            AND status = #{status}
          </if>
          <if test="reviewStatus != null and reviewStatus != ''">
            AND review_status = #{reviewStatus}
          </if>
          <if test="keyword != null and keyword != ''">
            AND (LOWER(title) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(summary) LIKE LOWER(CONCAT('%', #{keyword}, '%')))
          </if>
        ORDER BY
          <choose>
            <when test="sort == 'CREATED_DESC'">created_at DESC, id DESC</when>
            <when test="sort == 'PUBLISHED_DESC'">published_at DESC NULLS LAST, id DESC</when>
            <otherwise>updated_at DESC, id DESC</otherwise>
          </choose>
        LIMIT #{limit} OFFSET #{offset}
        </script>
        """
    )
    fun listAuthoringTutorials(
        @Param("authorUserId") authorUserId: Long?,
        @Param("status") status: String?,
        @Param("reviewStatus") reviewStatus: String?,
        @Param("keyword") keyword: String?,
        @Param("includeAdminDelisted") includeAdminDelisted: Boolean,
        @Param("sort") sort: String,
        @Param("offset") offset: Int,
        @Param("limit") limit: Int,
    ): List<Tutorials>

    @Select(
        """
        <script>
        SELECT COUNT(1)
        FROM tutorials
        WHERE deleted_at IS NULL
          AND status != 'DELETED'
          <if test="authorUserId != null">
            AND author_user_id = #{authorUserId}
          </if>
          <if test="status != null and status != ''">
            AND status = #{status}
          </if>
          <if test="reviewStatus != null and reviewStatus != ''">
            AND review_status = #{reviewStatus}
          </if>
          <if test="keyword != null and keyword != ''">
            AND (LOWER(title) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(summary) LIKE LOWER(CONCAT('%', #{keyword}, '%')))
          </if>
        </script>
        """
    )
    fun countAuthoringTutorials(
        @Param("authorUserId") authorUserId: Long?,
        @Param("status") status: String?,
        @Param("reviewStatus") reviewStatus: String?,
        @Param("keyword") keyword: String?,
        @Param("includeAdminDelisted") includeAdminDelisted: Boolean,
    ): Long

    @Insert("INSERT INTO tutorials (community_id, author_user_id, title, summary, status, review_status) VALUES (#{communityId}, #{authorUserId}, #{title}, #{summary}, #{status}, #{reviewStatus})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: Tutorials): Int

    @Update("UPDATE tutorials SET primary_video_id = #{videoId}, primary_video_updated_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP WHERE id = #{tutorialId}")
    fun updatePrimaryVideo(@Param("tutorialId") tutorialId: Long, @Param("videoId") videoId: Long): Int

    @Update("UPDATE tutorials SET review_status = 'APPROVED', status = 'PUBLISHED', published_at = COALESCE(published_at, CURRENT_TIMESTAMP), reviewed_by = #{actorUserId}, reviewed_at = CURRENT_TIMESTAMP, rejected_reason = NULL, updated_at = CURRENT_TIMESTAMP WHERE id = #{tutorialId}")
    fun approveReview(@Param("tutorialId") tutorialId: Long, @Param("actorUserId") actorUserId: Long): Int

    @Update(
        """
        <script>
        UPDATE tutorials
        SET
          <if test="communityId != null">community_id = #{communityId},</if>
          <if test="title != null">title = #{title},</if>
          <if test="summaryPresent">summary = #{summary},</if>
          updated_at = #{now}
        WHERE id = #{tutorialId}
        </script>
        """
    )
    fun updateDraftFields(
        @Param("tutorialId") tutorialId: Long,
        @Param("communityId") communityId: Long?,
        @Param("title") title: String?,
        @Param("summary") summary: String?,
        @Param("summaryPresent") summaryPresent: Boolean,
        @Param("now") now: OffsetDateTime,
    ): Int

    @Update("UPDATE tutorials SET review_status = 'PENDING_REVIEW', rejected_reason = NULL, updated_at = #{now} WHERE id = #{tutorialId}")
    fun markPendingReview(@Param("tutorialId") tutorialId: Long, @Param("now") now: OffsetDateTime): Int

    @Update(
        """
        UPDATE tutorials
        SET status = 'DRAFT',
            review_status = 'WITHDRAWN',
            updated_at = #{now}
        WHERE id = #{tutorialId}
          AND deleted_at IS NULL
          AND status = 'PUBLISHED'
          AND review_status = 'APPROVED'
        """
    )
    fun markPublishedAsDraftForEdit(@Param("tutorialId") tutorialId: Long, @Param("now") now: OffsetDateTime): Int

    @Update("UPDATE tutorials SET review_status = 'WITHDRAWN', updated_at = #{now} WHERE id = #{tutorialId}")
    fun markReviewWithdrawn(@Param("tutorialId") tutorialId: Long, @Param("now") now: OffsetDateTime): Int

    @Update(
        """
        UPDATE tutorials
        SET status = 'DRAFT',
            review_status = 'DRAFT',
            deleted_at = NULL,
            published_at = NULL,
            updated_at = #{now}
        WHERE id = #{tutorialId}
          AND (
            (status = 'DRAFT' AND review_status IN ('DRAFT', 'REJECTED', 'WITHDRAWN', 'PENDING_REVIEW'))
            OR (status = 'PUBLISHED' AND review_status = 'APPROVED')
          )
        """
    )
    fun withdrawToDraft(@Param("tutorialId") tutorialId: Long, @Param("now") now: OffsetDateTime): Int

    @Update(
        """
        UPDATE tutorials
        SET status = 'DRAFT',
            review_status = 'WITHDRAWN',
            deleted_at = NULL,
            published_at = NULL,
            updated_at = #{now}
        WHERE id = #{tutorialId}
          AND (
            (status = 'DRAFT' AND review_status IN ('PENDING_REVIEW', 'REJECTED', 'APPROVED'))
            OR (status = 'PUBLISHED' AND review_status = 'APPROVED')
          )
        """
    )
    fun withdrawReviewToDraft(@Param("tutorialId") tutorialId: Long, @Param("now") now: OffsetDateTime): Int

    @Update("UPDATE tutorials SET review_status = 'REJECTED', rejected_reason = #{reason}, reviewed_by = #{actorUserId}, reviewed_at = #{now}, updated_at = #{now} WHERE id = #{tutorialId}")
    fun rejectReview(
        @Param("tutorialId") tutorialId: Long,
        @Param("actorUserId") actorUserId: Long,
        @Param("reason") reason: String,
        @Param("now") now: OffsetDateTime,
    ): Int

    @Update("UPDATE tutorials SET status = 'DELETED', deleted_at = #{now}, updated_at = #{now} WHERE id = #{tutorialId}")
    fun softDelete(@Param("tutorialId") tutorialId: Long, @Param("now") now: OffsetDateTime): Int

    @Update(
        """
        UPDATE tutorials
        SET status = 'DELETED',
            review_status = 'APPROVED',
            deleted_at = #{now},
            updated_at = #{now}
        WHERE id = #{tutorialId}
          AND status = 'PUBLISHED'
          AND review_status = 'APPROVED'
          AND deleted_at IS NULL
        """
    )
    fun adminDelist(@Param("tutorialId") tutorialId: Long, @Param("now") now: OffsetDateTime): Int

    @Update(
        """
        UPDATE tutorials
        SET status = 'PUBLISHED',
            review_status = 'APPROVED',
            deleted_at = NULL,
            updated_at = #{now}
        WHERE id = #{tutorialId}
          AND status = 'DELETED'
          AND review_status = 'APPROVED'
          AND deleted_at IS NOT NULL
        """
    )
    fun adminRestore(@Param("tutorialId") tutorialId: Long, @Param("now") now: OffsetDateTime): Int

    @Update("UPDATE tutorials SET source_url = #{sourceUrl}, source_updated_at = #{now}, public_source_url = #{publicSourceUrl}, public_source_updated_at = NULL, updated_at = #{now} WHERE id = #{tutorialId}")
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
        SET cover_url = #{coverUrl},
            cover_updated_at = #{now},
            updated_at = #{now}
        WHERE id = #{tutorialId}
          AND deleted_at IS NULL
          AND (cover_url IS NULL OR cover_url = '')
        """
    )
    fun updateCoverIfEmpty(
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
          AND review_status = 'APPROVED'
          AND deleted_at IS NULL
          AND primary_video_id IS NOT NULL
          AND EXISTS (
            SELECT 1 FROM videos v
            WHERE v.tutorial_id = tutorials.id
              AND v.id = tutorials.primary_video_id
              AND v.role = 'PRIMARY'
              AND v.status = 'READY'
              AND v.playback_url IS NOT NULL
              AND TRIM(v.playback_url) != ''
              AND v.deleted_at IS NULL
          )
          <if test="keyword != null and keyword != ''">
            AND (LOWER(title) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(summary) LIKE LOWER(CONCAT('%', #{keyword}, '%')))
          </if>
        ORDER BY
          <choose>
            <when test="sort == 'LATEST'">published_at DESC NULLS LAST, id DESC</when>
            <when test="sort == 'HOT'">
              (SELECT COUNT(1) FROM comments cm WHERE cm.tutorial_id = tutorials.id AND cm.status = 'NORMAL') DESC,
              published_at DESC NULLS LAST,
              id DESC
            </when>
            <otherwise>
              (SELECT COUNT(1) FROM comments cm WHERE cm.tutorial_id = tutorials.id AND cm.status = 'NORMAL') DESC,
              MOD(id, 7) ASC,
              published_at DESC NULLS LAST,
              id DESC
            </otherwise>
          </choose>
        LIMIT #{limit} OFFSET #{offset}
        </script>
        """
    )
    fun listPublishedPlayableCandidates(
        @Param("keyword") keyword: String?,
        @Param("sort") sort: String,
        @Param("offset") offset: Int,
        @Param("limit") limit: Int,
    ): List<Tutorials>

    @Select(
        """
        <script>
        SELECT id, community_id, author_user_id, title, summary, cover_url, cover_updated_at, source_url, source_updated_at, public_source_url, public_source_updated_at, primary_video_id, primary_video_updated_at, status, review_status, reviewed_by, reviewed_at, rejected_reason, published_at, created_at, updated_at, deleted_at
        FROM tutorials
        WHERE status = 'PUBLISHED'
          AND review_status = 'APPROVED'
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
              AND v.playback_url IS NOT NULL
              AND TRIM(v.playback_url) != ''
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
          AND review_status = 'APPROVED'
          AND deleted_at IS NULL
          AND primary_video_id IS NOT NULL
          AND EXISTS (
            SELECT 1 FROM videos v
            WHERE v.tutorial_id = tutorials.id
              AND v.id = tutorials.primary_video_id
              AND v.role = 'PRIMARY'
              AND v.status = 'READY'
              AND v.playback_url IS NOT NULL
              AND TRIM(v.playback_url) != ''
              AND v.deleted_at IS NULL
          )
          <if test="keyword != null and keyword != ''">
            AND (LOWER(title) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(summary) LIKE LOWER(CONCAT('%', #{keyword}, '%')))
          </if>
        </script>
        """
    )
    fun countPublishedCandidates(@Param("keyword") keyword: String?): Long

    @Select(
        """
        <script>
        SELECT community_id AS communityId, COUNT(1) AS count
        FROM tutorials
        WHERE status = 'PUBLISHED'
          AND review_status = 'APPROVED'
          AND deleted_at IS NULL
          AND primary_video_id IS NOT NULL
          AND EXISTS (
            SELECT 1 FROM videos v
            WHERE v.tutorial_id = tutorials.id
              AND v.id = tutorials.primary_video_id
              AND v.role = 'PRIMARY'
              AND v.status = 'READY'
              AND v.playback_url IS NOT NULL
              AND TRIM(v.playback_url) != ''
              AND v.deleted_at IS NULL
          )
          AND community_id IN
        <foreach item="communityId" collection="communityIds" open="(" separator="," close=")">
            #{communityId}
        </foreach>
        GROUP BY community_id
        </script>
        """
    )
    fun countPublishedApprovedByCommunityIds(@Param("communityIds") communityIds: List<Long>): List<CommunityTutorialCountRow>

    @Select(
        """
        <script>
        SELECT community_id AS communityId, MAX(published_at) AS latestPublishedAt
        FROM tutorials
        WHERE status = 'PUBLISHED'
          AND review_status = 'APPROVED'
          AND published_at IS NOT NULL
          AND deleted_at IS NULL
          AND primary_video_id IS NOT NULL
          AND EXISTS (
            SELECT 1 FROM videos v
            WHERE v.tutorial_id = tutorials.id
              AND v.id = tutorials.primary_video_id
              AND v.role = 'PRIMARY'
              AND v.status = 'READY'
              AND v.playback_url IS NOT NULL
              AND TRIM(v.playback_url) != ''
              AND v.deleted_at IS NULL
          )
          AND community_id IN
        <foreach item="communityId" collection="communityIds" open="(" separator="," close=")">
            #{communityId}
        </foreach>
        GROUP BY community_id
        </script>
        """
    )
    fun latestPublishedAtByCommunityIds(@Param("communityIds") communityIds: List<Long>): List<CommunityLatestPublishedAtRow>

    @Select(
        """
        SELECT COUNT(1)
        FROM tutorials t
        INNER JOIN communities c ON c.id = t.community_id
        WHERE t.status = 'PUBLISHED'
          AND t.review_status = 'APPROVED'
          AND t.deleted_at IS NULL
          AND c.status = 'ACTIVE'
          AND c.deleted_at IS NULL
          AND t.primary_video_id IS NOT NULL
          AND EXISTS (
            SELECT 1 FROM videos v
            WHERE v.tutorial_id = t.id
              AND v.id = t.primary_video_id
              AND v.role = 'PRIMARY'
              AND v.status = 'READY'
              AND v.playback_url IS NOT NULL
              AND TRIM(v.playback_url) != ''
              AND v.deleted_at IS NULL
          )
        """
    )
    fun countPublishedApprovedAllActiveCommunities(): Long

    @Select(
        """
        SELECT t.id, t.community_id, t.author_user_id, t.title, t.summary, t.cover_url, t.cover_updated_at, t.source_url, t.source_updated_at, t.public_source_url, t.public_source_updated_at, t.primary_video_id, t.primary_video_updated_at, t.status, t.review_status, t.reviewed_by, t.reviewed_at, t.rejected_reason, t.published_at, t.created_at, t.updated_at, t.deleted_at
        FROM tutorials t
        INNER JOIN communities c ON c.id = t.community_id
        WHERE t.community_id = #{communityId}
          AND t.status = 'PUBLISHED'
          AND t.review_status = 'APPROVED'
          AND t.deleted_at IS NULL
          AND c.status = 'ACTIVE'
          AND c.deleted_at IS NULL
          AND t.primary_video_id IS NOT NULL
          AND EXISTS (
            SELECT 1 FROM videos v
            WHERE v.id = t.primary_video_id
              AND v.tutorial_id = t.id
              AND v.role = 'PRIMARY'
              AND v.status = 'READY'
              AND v.playback_url IS NOT NULL
              AND TRIM(v.playback_url) != ''
              AND v.deleted_at IS NULL
          )
        ORDER BY t.published_at DESC, t.id DESC
        LIMIT #{limit} OFFSET #{offset}
        """
    )
    fun listPublishedApprovedByCommunityId(
        @Param("communityId") communityId: Long,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<Tutorials>

    @Select(
        """
        SELECT COUNT(1)
        FROM tutorials t
        INNER JOIN communities c ON c.id = t.community_id
        WHERE t.community_id = #{communityId}
          AND t.status = 'PUBLISHED'
          AND t.review_status = 'APPROVED'
          AND t.deleted_at IS NULL
          AND c.status = 'ACTIVE'
          AND c.deleted_at IS NULL
          AND t.primary_video_id IS NOT NULL
          AND EXISTS (
            SELECT 1 FROM videos v
            WHERE v.id = t.primary_video_id
              AND v.tutorial_id = t.id
              AND v.role = 'PRIMARY'
              AND v.status = 'READY'
              AND v.playback_url IS NOT NULL
              AND TRIM(v.playback_url) != ''
              AND v.deleted_at IS NULL
          )
        """
    )
    fun countPublishedApprovedByCommunityId(communityId: Long): Long

    @Select(
        """
        <script>
        SELECT id, community_id, author_user_id, title, summary, cover_url, cover_updated_at, source_url, source_updated_at,
               public_source_url, public_source_updated_at, primary_video_id, primary_video_updated_at,
               status, review_status, reviewed_by, reviewed_at, rejected_reason, published_at, created_at, updated_at, deleted_at
        FROM tutorials
        WHERE author_user_id = #{authorUserId}
          AND status = 'PUBLISHED'
          AND review_status = 'APPROVED'
          AND deleted_at IS NULL
          AND primary_video_id IS NOT NULL
          AND EXISTS (
            SELECT 1 FROM videos v
            WHERE v.id = tutorials.primary_video_id
              AND v.tutorial_id = tutorials.id
              AND v.role = 'PRIMARY'
              AND v.status = 'READY'
              AND v.playback_url IS NOT NULL
              AND TRIM(v.playback_url) != ''
              AND v.deleted_at IS NULL
          )
          <if test="keyword != null and keyword != ''">
            AND (LOWER(title) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(summary) LIKE LOWER(CONCAT('%', #{keyword}, '%')))
          </if>
        ORDER BY
          <choose>
            <when test="sort == 'UPDATED_DESC'">updated_at DESC, id DESC</when>
            <otherwise>published_at DESC NULLS LAST, id DESC</otherwise>
          </choose>
        LIMIT #{limit} OFFSET #{offset}
        </script>
        """
    )
    fun listPublishedByAuthorUserId(
        @Param("authorUserId") authorUserId: Long,
        @Param("keyword") keyword: String?,
        @Param("sort") sort: String,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<Tutorials>

    @Select(
        """
        <script>
        SELECT COUNT(1)
        FROM tutorials
        WHERE author_user_id = #{authorUserId}
          AND status = 'PUBLISHED'
          AND review_status = 'APPROVED'
          AND deleted_at IS NULL
          AND primary_video_id IS NOT NULL
          AND EXISTS (
            SELECT 1 FROM videos v
            WHERE v.id = tutorials.primary_video_id
              AND v.tutorial_id = tutorials.id
              AND v.role = 'PRIMARY'
              AND v.status = 'READY'
              AND v.playback_url IS NOT NULL
              AND TRIM(v.playback_url) != ''
              AND v.deleted_at IS NULL
          )
          <if test="keyword != null and keyword != ''">
            AND (LOWER(title) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(summary) LIKE LOWER(CONCAT('%', #{keyword}, '%')))
          </if>
        </script>
        """
    )
    fun countPublishedByAuthorUserId(
        @Param("authorUserId") authorUserId: Long,
        @Param("keyword") keyword: String?,
    ): Long

    @Select(
        """
        SELECT id
        FROM tutorials
        WHERE deleted_at IS NULL
          AND status != 'DELETED'
          AND (LOWER(title) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(summary) LIKE LOWER(CONCAT('%', #{keyword}, '%')))
        """
    )
    fun findIdsByKeyword(keyword: String): List<Long>

    @Select(
        """
        <script>
        SELECT t.id AS tutorialId, t.author_user_id AS authorUserId, t.title, t.summary,
               t.cover_url AS coverUrl,
               c.name AS communityName, c.id AS communityId, c.slug AS communitySlug,
               v.duration_ms AS durationMs,
               t.published_at AS publishedAt, t.created_at AS createdAt
        FROM tutorials t
        INNER JOIN communities c ON c.id = t.community_id
        LEFT JOIN videos v ON v.id = t.primary_video_id AND v.deleted_at IS NULL
        WHERE t.status = 'PUBLISHED' AND t.review_status = 'APPROVED' AND t.deleted_at IS NULL
          AND t.primary_video_id IS NOT NULL
          AND EXISTS (
            SELECT 1 FROM videos v
            WHERE v.id = t.primary_video_id
              AND v.tutorial_id = t.id
              AND v.role = 'PRIMARY'
              AND v.status = 'READY'
              AND v.playback_url IS NOT NULL
              AND TRIM(v.playback_url) != ''
              AND v.deleted_at IS NULL
          )
          AND (LOWER(t.title) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(t.summary) LIKE LOWER(CONCAT('%', #{keyword}, '%')))
          <if test="authorUserIds != null and !authorUserIds.isEmpty()">
            AND t.author_user_id IN
            <foreach item="id" collection="authorUserIds" open="(" separator="," close=")">
                #{id}
            </foreach>
          </if>
        ORDER BY t.published_at DESC NULLS LAST, t.id DESC
        LIMIT #{limit}
        </script>
        """
    )
    fun searchPublishedTutorialCandidates(
        @Param("keyword") keyword: String,
        @Param("authorUserIds") authorUserIds: List<Long>?,
        @Param("limit") limit: Int,
    ): List<SearchTutorialRow>

    @Select(
        """
        <script>
        SELECT COUNT(1)
        FROM tutorials t
        WHERE t.status = 'PUBLISHED' AND t.review_status = 'APPROVED' AND t.deleted_at IS NULL
          AND t.primary_video_id IS NOT NULL
          AND EXISTS (
            SELECT 1 FROM videos v
            WHERE v.id = t.primary_video_id
              AND v.tutorial_id = t.id
              AND v.role = 'PRIMARY'
              AND v.status = 'READY'
              AND v.playback_url IS NOT NULL
              AND TRIM(v.playback_url) != ''
              AND v.deleted_at IS NULL
          )
          AND (LOWER(t.title) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(t.summary) LIKE LOWER(CONCAT('%', #{keyword}, '%')))
          <if test="authorUserIds != null and !authorUserIds.isEmpty()">
            AND t.author_user_id IN
            <foreach item="id" collection="authorUserIds" open="(" separator="," close=")">
                #{id}
            </foreach>
          </if>
        </script>
        """
    )
    fun countPublishedTutorialMatches(
        @Param("keyword") keyword: String,
        @Param("authorUserIds") authorUserIds: List<Long>?,
    ): Long

    @Select(
        """
        <script>
        SELECT t.author_user_id AS authorUserId, COUNT(1) AS tutorialCount
        FROM tutorials t
        WHERE t.status = 'PUBLISHED' AND t.review_status = 'APPROVED' AND t.deleted_at IS NULL
          AND t.primary_video_id IS NOT NULL
          AND EXISTS (
            SELECT 1 FROM videos v
            WHERE v.id = t.primary_video_id
              AND v.tutorial_id = t.id
              AND v.role = 'PRIMARY'
              AND v.status = 'READY'
              AND v.playback_url IS NOT NULL
              AND TRIM(v.playback_url) != ''
              AND v.deleted_at IS NULL
          )
          AND t.author_user_id IN
        <foreach item="id" collection="authorUserIds" open="(" separator="," close=")">
            #{id}
        </foreach>
        GROUP BY t.author_user_id
        </script>
        """
    )
    fun countPublishedTutorialsByAuthorIds(@Param("authorUserIds") authorUserIds: List<Long>): List<AuthorTutorialCountRow>

    @Select(
        """
        <script>
        SELECT id, community_id, author_user_id, title, summary, cover_url, cover_updated_at, source_url, source_updated_at,
               public_source_url, public_source_updated_at, primary_video_id, primary_video_updated_at,
               status, review_status, reviewed_by, reviewed_at, rejected_reason, published_at, created_at, updated_at, deleted_at
        FROM tutorials
        WHERE
          <choose>
            <when test="view == 'DELISTED'">
              status = 'DELETED'
              AND review_status = 'APPROVED'
              AND deleted_at IS NOT NULL
            </when>
            <otherwise>
              deleted_at IS NULL
              AND status != 'DELETED'
              AND review_status IN ('PENDING_REVIEW', 'APPROVED', 'REJECTED')
              AND primary_video_id IS NOT NULL
              AND EXISTS (
                SELECT 1 FROM videos v
                WHERE v.id = tutorials.primary_video_id
                  AND v.tutorial_id = tutorials.id
                  AND v.role = 'PRIMARY'
                  AND v.status = 'READY'
                  AND v.playback_url IS NOT NULL
                  AND v.duration_ms IS NOT NULL
                  AND v.duration_ms > 0
                  AND v.deleted_at IS NULL
              )
              AND source_url IS NOT NULL
              AND EXISTS (
                SELECT 1 FROM resources r
                WHERE r.url = tutorials.source_url
                  AND r.status = 'READY'
                  AND r.deleted_at IS NULL
              )
            </otherwise>
          </choose>
          <if test="reviewStatus != null and reviewStatus != ''">
            AND review_status = #{reviewStatus}
          </if>
          <if test="keyword != null and keyword != ''">
            AND (LOWER(title) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(summary) LIKE LOWER(CONCAT('%', #{keyword}, '%')))
          </if>
          <if test="authorUserIds != null and !authorUserIds.isEmpty()">
            AND author_user_id IN
            <foreach item="id" collection="authorUserIds" open="(" separator="," close=")">
                #{id}
            </foreach>
          </if>
        ORDER BY
          <choose>
            <when test="sort == 'SUBMITTED_DESC'">created_at DESC, id DESC</when>
            <when test="sort == 'UPDATED_DESC'">updated_at DESC, id DESC</when>
            <otherwise>created_at DESC, id DESC</otherwise>
          </choose>
        LIMIT #{limit} OFFSET #{offset}
        </script>
        """
    )
    fun listAdminReviews(
        @Param("reviewStatus") reviewStatus: String?,
        @Param("view") view: String?,
        @Param("keyword") keyword: String?,
        @Param("authorUserIds") authorUserIds: List<Long>,
        @Param("sort") sort: String?,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<Tutorials>

    @Select(
        """
        <script>
        SELECT COUNT(1)
        FROM tutorials
        WHERE
          <choose>
            <when test="view == 'DELISTED'">
              status = 'DELETED'
              AND review_status = 'APPROVED'
              AND deleted_at IS NOT NULL
            </when>
            <otherwise>
              deleted_at IS NULL
              AND status != 'DELETED'
              AND review_status IN ('PENDING_REVIEW', 'APPROVED', 'REJECTED')
              AND primary_video_id IS NOT NULL
              AND EXISTS (
                SELECT 1 FROM videos v
                WHERE v.id = tutorials.primary_video_id
                  AND v.tutorial_id = tutorials.id
                  AND v.role = 'PRIMARY'
                  AND v.status = 'READY'
                  AND v.playback_url IS NOT NULL
                  AND v.duration_ms IS NOT NULL
                  AND v.duration_ms > 0
                  AND v.deleted_at IS NULL
              )
              AND source_url IS NOT NULL
              AND EXISTS (
                SELECT 1 FROM resources r
                WHERE r.url = tutorials.source_url
                  AND r.status = 'READY'
                  AND r.deleted_at IS NULL
              )
            </otherwise>
          </choose>
          <if test="reviewStatus != null and reviewStatus != ''">
            AND review_status = #{reviewStatus}
          </if>
          <if test="keyword != null and keyword != ''">
            AND (LOWER(title) LIKE LOWER(CONCAT('%', #{keyword}, '%')) OR LOWER(summary) LIKE LOWER(CONCAT('%', #{keyword}, '%')))
          </if>
          <if test="authorUserIds != null and !authorUserIds.isEmpty()">
            AND author_user_id IN
            <foreach item="id" collection="authorUserIds" open="(" separator="," close=")">
                #{id}
            </foreach>
          </if>
        </script>
        """
    )
    fun countAdminReviews(
        @Param("reviewStatus") reviewStatus: String?,
        @Param("view") view: String?,
        @Param("keyword") keyword: String?,
        @Param("authorUserIds") authorUserIds: List<Long>,
    ): Long

    @Select(
        """
        SELECT
          COALESCE(SUM(CASE WHEN deleted_at IS NULL AND status != 'DELETED' AND review_status = 'PENDING_REVIEW' THEN 1 ELSE 0 END), 0) AS pendingCount,
          COALESCE(SUM(CASE WHEN deleted_at IS NULL AND status != 'DELETED' AND review_status = 'APPROVED' THEN 1 ELSE 0 END), 0) AS approvedCount,
          COALESCE(SUM(CASE WHEN deleted_at IS NULL AND status != 'DELETED' AND review_status = 'REJECTED' THEN 1 ELSE 0 END), 0) AS rejectedCount,
          COALESCE(SUM(CASE WHEN status = 'DELETED' AND review_status = 'APPROVED' AND deleted_at IS NOT NULL THEN 1 ELSE 0 END), 0) AS delistedCount
        FROM tutorials
        WHERE (
            (
              deleted_at IS NULL
              AND status != 'DELETED'
              AND review_status IN ('PENDING_REVIEW', 'APPROVED', 'REJECTED')
              AND primary_video_id IS NOT NULL
              AND EXISTS (
                SELECT 1 FROM videos v
                WHERE v.id = tutorials.primary_video_id
                  AND v.tutorial_id = tutorials.id
                  AND v.role = 'PRIMARY'
                  AND v.status = 'READY'
                  AND v.playback_url IS NOT NULL
                  AND v.duration_ms IS NOT NULL
                  AND v.duration_ms > 0
                  AND v.deleted_at IS NULL
              )
              AND source_url IS NOT NULL
              AND EXISTS (
                SELECT 1 FROM resources r
                WHERE r.url = tutorials.source_url
                  AND r.status = 'READY'
                  AND r.deleted_at IS NULL
              )
            )
            OR (status = 'DELETED' AND review_status = 'APPROVED' AND deleted_at IS NOT NULL)
          )
        """
    )
    fun adminReviewOverview(): AdminReviewOverviewRow
}

data class AuthorTutorialCountRow(
    val authorUserId: Long,
    val tutorialCount: Long,
)

data class AdminReviewOverviewRow(
    val pendingCount: Long,
    val approvedCount: Long,
    val rejectedCount: Long,
    val delistedCount: Long,
)
