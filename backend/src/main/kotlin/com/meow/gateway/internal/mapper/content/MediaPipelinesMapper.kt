package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.MediaPipelines
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

@Mapper
interface MediaPipelinesMapper {
    @Select("SELECT id, pipeline_id, tutorial_id, video_id, source_url, output_prefix_url, status, submitted_by, submitted_at, completed_at, error_message, review_record_id, created_at, updated_at FROM media_pipelines WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): MediaPipelines?

    @Select("SELECT id, pipeline_id, tutorial_id, video_id, source_url, output_prefix_url, status, submitted_by, submitted_at, completed_at, error_message, review_record_id, created_at, updated_at FROM media_pipelines WHERE pipeline_id = #{pipelineId} LIMIT 1")
    fun findByPipelineId(pipelineId: String): MediaPipelines?

    @Insert("INSERT INTO media_pipelines (pipeline_id, tutorial_id, video_id, source_url, output_prefix_url, status, submitted_by, review_record_id) VALUES (#{pipelineId}, #{tutorialId}, #{videoId}, #{sourceUrl}, #{outputPrefixUrl}, #{status}, #{submittedBy}, #{reviewRecordId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: MediaPipelines): Int
}
