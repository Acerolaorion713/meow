package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.Videos
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

@Mapper
interface VideosMapper {
    @Select("SELECT id, tutorial_id, title, role, sort_order, source_url, source_uploaded_at, playback_url, poster_url, playback_type, duration_ms, width, height, media_submitted_at, media_completed_at, status, created_at, updated_at, deleted_at FROM videos WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): Videos?

    @Insert("INSERT INTO videos (tutorial_id, title, role, sort_order, source_url, playback_type, status) VALUES (#{tutorialId}, #{title}, #{role}, #{sortOrder}, #{sourceUrl}, #{playbackType}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: Videos): Int
}
