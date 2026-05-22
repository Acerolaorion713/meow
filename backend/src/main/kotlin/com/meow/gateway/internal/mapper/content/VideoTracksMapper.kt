package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.VideoTracks
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

@Mapper
interface VideoTracksMapper {
    @Select("SELECT id, video_id, language, label, kind, is_default, raw_url, raw_uploaded_at, vtt_url, vtt_updated_at, status, created_at, updated_at FROM video_tracks WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): VideoTracks?

    @Insert("INSERT INTO video_tracks (video_id, language, label, kind, is_default, raw_url, status) VALUES (#{videoId}, #{language}, #{label}, #{kind}, #{isDefault}, #{rawUrl}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: VideoTracks): Int
}
