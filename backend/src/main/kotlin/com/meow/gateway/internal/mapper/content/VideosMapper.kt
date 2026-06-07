package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.Videos
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update
import java.time.OffsetDateTime

@Mapper
interface VideosMapper {
    @Select("SELECT id, tutorial_id, title, role, sort_order, source_url, source_uploaded_at, playback_url, poster_url, playback_type, duration_ms, width, height, media_submitted_at, media_completed_at, status, created_at, updated_at, deleted_at FROM videos WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): Videos?

    @Select("SELECT id, tutorial_id, title, role, sort_order, source_url, source_uploaded_at, playback_url, poster_url, playback_type, duration_ms, width, height, media_submitted_at, media_completed_at, status, created_at, updated_at, deleted_at FROM videos WHERE tutorial_id = #{tutorialId} AND role = 'PRIMARY' AND deleted_at IS NULL ORDER BY sort_order ASC, id ASC LIMIT 1")
    fun findPrimaryByTutorialId(tutorialId: Long): Videos?

    @Select(
        """
        <script>
        SELECT id, tutorial_id, title, role, sort_order, source_url, source_uploaded_at, playback_url, poster_url, playback_type, duration_ms, width, height, media_submitted_at, media_completed_at, status, created_at, updated_at, deleted_at
        FROM videos
        WHERE role = 'PRIMARY'
          AND status = 'READY'
          AND playback_url IS NOT NULL
          AND TRIM(playback_url) != ''
          AND duration_ms IS NOT NULL
          AND duration_ms > 0
          AND deleted_at IS NULL
          AND tutorial_id IN
        <foreach item="tutorialId" collection="tutorialIds" open="(" separator="," close=")">
            #{tutorialId}
        </foreach>
        </script>
        """
    )
    fun findReadyPrimaryByTutorialIds(@Param("tutorialIds") tutorialIds: List<Long>): List<Videos>

    @Insert("INSERT INTO videos (tutorial_id, title, role, sort_order, source_url, playback_type, status) VALUES (#{tutorialId}, #{title}, #{role}, #{sortOrder}, #{sourceUrl}, #{playbackType}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: Videos): Int

    @Update(
        """
        UPDATE videos
        SET status = 'PROCESSING', media_submitted_at = #{now}, updated_at = #{now}
        WHERE id = #{videoId} AND status IN ('UPLOADED', 'FAILED', 'PROCESSING')
        """
    )
    fun markProcessingIfUploadedFailedOrProcessing(
        @Param("videoId") videoId: Long,
        @Param("now") now: OffsetDateTime,
    ): Int

    @Update(
        """
        UPDATE videos
        SET playback_url = #{playbackUrl},
            poster_url = #{posterUrl},
            duration_ms = #{durationMs},
            width = #{width},
            height = #{height},
            status = 'READY',
            media_completed_at = #{now},
            updated_at = #{now}
        WHERE id = #{videoId}
        """
    )
    fun markReady(
        @Param("videoId") videoId: Long,
        @Param("playbackUrl") playbackUrl: String,
        @Param("posterUrl") posterUrl: String?,
        @Param("durationMs") durationMs: Long,
        @Param("width") width: Int?,
        @Param("height") height: Int?,
        @Param("now") now: OffsetDateTime,
    ): Int

    @Update(
        """
        UPDATE videos
        SET status = 'FAILED', media_completed_at = #{now}, updated_at = #{now}
        WHERE id = #{videoId} AND status IN ('UPLOADED', 'PROCESSING', 'FAILED')
        """
    )
    fun markFailed(
        @Param("videoId") videoId: Long,
        @Param("reason") reason: String?,
        @Param("now") now: OffsetDateTime,
    ): Int

    @Update(
        """
        UPDATE videos
        SET source_url = #{sourceUrl},
            source_uploaded_at = #{now},
            playback_url = NULL,
            poster_url = NULL,
            duration_ms = NULL,
            width = NULL,
            height = NULL,
            media_completed_at = NULL,
            status = 'UPLOADED',
            updated_at = #{now}
        WHERE id = #{videoId}
        """
    )
    fun markSourceUploaded(
        @Param("videoId") videoId: Long,
        @Param("sourceUrl") sourceUrl: String,
        @Param("now") now: OffsetDateTime,
    ): Int

    @Select(
        """
        <script>
        SELECT id, tutorial_id, title, role, sort_order, source_url, source_uploaded_at, playback_url, poster_url,
               playback_type, duration_ms, width, height, media_submitted_at, media_completed_at,
               status, created_at, updated_at, deleted_at
        FROM videos
        WHERE id IN
        <foreach item="id" collection="ids" open="(" separator="," close=")">
            #{id}
        </foreach>
        </script>
        """
    )
    fun findByIds(@Param("ids") ids: List<Long>): List<Videos>
}
