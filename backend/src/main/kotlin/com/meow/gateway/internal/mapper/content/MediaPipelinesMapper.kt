package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.MediaPipelines
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update
import java.time.OffsetDateTime

@Mapper
interface MediaPipelinesMapper {
    @Select("SELECT id, pipeline_id, tutorial_id, video_id, source_url, output_prefix_url, status, submitted_by, submitted_at, completed_at, error_message, review_record_id, created_at, updated_at FROM media_pipelines WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): MediaPipelines?

    @Select("SELECT id, pipeline_id, tutorial_id, video_id, source_url, output_prefix_url, status, submitted_by, submitted_at, completed_at, error_message, review_record_id, created_at, updated_at FROM media_pipelines WHERE pipeline_id = #{pipelineId} LIMIT 1")
    fun findByPipelineId(pipelineId: String): MediaPipelines?

    @Select("SELECT id, pipeline_id, tutorial_id, video_id, source_url, output_prefix_url, status, submitted_by, submitted_at, completed_at, error_message, review_record_id, created_at, updated_at FROM media_pipelines WHERE video_id = #{videoId} ORDER BY created_at DESC, id DESC LIMIT 1")
    fun findLatestByVideoId(videoId: Long): MediaPipelines?

    @Select(
        """
        SELECT id, pipeline_id, tutorial_id, video_id, source_url, output_prefix_url, status, submitted_by, submitted_at, completed_at, error_message, review_record_id, created_at, updated_at
        FROM media_pipelines
        WHERE status IN ('CREATED', 'QUEUED', 'RUNNING')
        ORDER BY updated_at ASC, id ASC
        LIMIT #{limit}
        """
    )
    fun listActive(@Param("limit") limit: Int): List<MediaPipelines>

    @Insert("INSERT INTO media_pipelines (pipeline_id, tutorial_id, video_id, source_url, output_prefix_url, status, submitted_by, review_record_id) VALUES (#{pipelineId}, #{tutorialId}, #{videoId}, #{sourceUrl}, #{outputPrefixUrl}, #{status}, #{submittedBy}, #{reviewRecordId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: MediaPipelines): Int

    @Select("SELECT COUNT(1) FROM media_pipelines WHERE pipeline_id = #{pipelineId}")
    fun countByPipelineId(pipelineId: String): Int

    @Select("SELECT COUNT(1) FROM media_pipelines WHERE video_id = #{videoId} AND status IN ('CREATED', 'QUEUED', 'RUNNING')")
    fun countActiveByVideoId(videoId: Long): Int

    @Update(
        """
        UPDATE media_pipelines
        SET status = 'QUEUED', submitted_at = #{now}, updated_at = #{now}
        WHERE pipeline_id = #{pipelineId} AND status IN ('CREATED', 'QUEUED')
        """
    )
    fun markQueued(@Param("pipelineId") pipelineId: String, @Param("now") now: OffsetDateTime): Int

    @Update(
        """
        UPDATE media_pipelines
        SET status = 'RUNNING', updated_at = #{now}
        WHERE pipeline_id = #{pipelineId} AND status IN ('CREATED', 'QUEUED', 'RUNNING')
        """
    )
    fun markRunning(@Param("pipelineId") pipelineId: String, @Param("now") now: OffsetDateTime): Int

    @Update(
        """
        UPDATE media_pipelines
        SET status = 'SUCCEEDED', completed_at = #{now}, error_message = NULL, updated_at = #{now}
        WHERE pipeline_id = #{pipelineId} AND status IN ('QUEUED', 'RUNNING', 'SUCCEEDED')
        """
    )
    fun markSucceeded(@Param("pipelineId") pipelineId: String, @Param("now") now: OffsetDateTime): Int

    @Update(
        """
        UPDATE media_pipelines
        SET status = 'FAILED', completed_at = #{now}, error_message = #{reason}, updated_at = #{now}
        WHERE pipeline_id = #{pipelineId} AND status IN ('CREATED', 'QUEUED', 'RUNNING', 'FAILED')
        """
    )
    fun markFailed(
        @Param("pipelineId") pipelineId: String,
        @Param("reason") reason: String?,
        @Param("now") now: OffsetDateTime,
    ): Int

    @Update(
        """
        UPDATE media_pipelines
        SET status = 'CANCELED', completed_at = #{now}, error_message = #{reason}, updated_at = #{now}
        WHERE pipeline_id = #{pipelineId} AND status IN ('CREATED', 'QUEUED', 'RUNNING', 'CANCELED')
        """
    )
    fun markCanceled(
        @Param("pipelineId") pipelineId: String,
        @Param("reason") reason: String?,
        @Param("now") now: OffsetDateTime,
    ): Int
}
