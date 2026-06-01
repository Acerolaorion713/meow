package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.VideoTracks
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update
import java.time.OffsetDateTime

@Mapper
interface VideoTracksMapper {
    @Select("SELECT id, video_id, language, label, kind, is_default, raw_url, raw_uploaded_at, vtt_url, vtt_updated_at, status, created_at, updated_at FROM video_tracks WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): VideoTracks?

    @Select("SELECT id, video_id, language, label, kind, is_default, raw_url, raw_uploaded_at, vtt_url, vtt_updated_at, status, created_at, updated_at FROM video_tracks WHERE video_id = #{videoId} AND language = #{language} AND kind = #{kind} LIMIT 1")
    fun findByVideoLanguageKind(
        @Param("videoId") videoId: Long,
        @Param("language") language: String,
        @Param("kind") kind: String,
    ): VideoTracks?

    @Insert("INSERT INTO video_tracks (video_id, language, label, kind, is_default, raw_url, status) VALUES (#{videoId}, #{language}, #{label}, #{kind}, #{isDefault}, #{rawUrl}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: VideoTracks): Int

    @Select("SELECT id, video_id, language, label, kind, is_default, raw_url, raw_uploaded_at, vtt_url, vtt_updated_at, status, created_at, updated_at FROM video_tracks WHERE video_id = #{videoId} ORDER BY is_default DESC, language ASC, id ASC")
    fun listByVideoId(videoId: Long): List<VideoTracks>

    @Update(
        """
        <script>
        UPDATE video_tracks
        SET status = 'PROCESSING', updated_at = #{now}
        WHERE video_id = #{videoId}
          AND status = 'UPLOADED'
          AND kind = 'SUBTITLE'
          AND language IN
          <foreach collection="languages" item="language" open="(" separator="," close=")">
            #{language}
          </foreach>
        </script>
        """
    )
    fun markProcessingByVideoIdAndLanguages(
        @Param("videoId") videoId: Long,
        @Param("languages") languages: List<String>,
        @Param("now") now: OffsetDateTime,
    ): Int

    @Select(
        """
        <script>
        SELECT COUNT(1)
        FROM video_tracks
        WHERE video_id = #{videoId}
          AND kind = 'SUBTITLE'
          AND status IN ('UPLOADED', 'PROCESSING', 'READY')
          AND language IN
          <foreach collection="languages" item="language" open="(" separator="," close=")">
            #{language}
          </foreach>
        </script>
        """
    )
    fun countReadyableSubtitleTracks(
        @Param("videoId") videoId: Long,
        @Param("languages") languages: List<String>,
    ): Int

    @Update(
        """
        UPDATE video_tracks
        SET vtt_url = #{vttUrl}, status = 'READY', vtt_updated_at = #{now}, updated_at = #{now}
        WHERE video_id = #{videoId} AND language = #{language} AND kind = 'SUBTITLE' AND status IN ('UPLOADED', 'PROCESSING', 'READY')
        """
    )
    fun markSubtitleReady(
        @Param("videoId") videoId: Long,
        @Param("language") language: String,
        @Param("vttUrl") vttUrl: String,
        @Param("now") now: OffsetDateTime,
    ): Int

    @Update(
        """
        UPDATE video_tracks
        SET status = 'FAILED', updated_at = #{now}
        WHERE video_id = #{videoId} AND kind = 'SUBTITLE' AND status IN ('UPLOADED', 'PROCESSING', 'FAILED')
        """
    )
    fun markFailedByVideoId(
        @Param("videoId") videoId: Long,
        @Param("now") now: OffsetDateTime,
    ): Int

    @Update(
        """
        UPDATE video_tracks
        SET raw_url = #{url},
            raw_uploaded_at = #{now},
            vtt_url = #{url},
            vtt_updated_at = #{now},
            status = 'READY',
            updated_at = #{now}
        WHERE video_id = #{videoId} AND language = #{language} AND kind = 'SUBTITLE'
        """
    )
    fun markSubtitleVttUploadedReady(
        @Param("videoId") videoId: Long,
        @Param("language") language: String,
        @Param("url") url: String,
        @Param("now") now: OffsetDateTime,
    ): Int

    @Update(
        """
        UPDATE video_tracks
        SET raw_url = #{rawUrl}, raw_uploaded_at = #{now}, status = 'UPLOADED', updated_at = #{now}
        WHERE video_id = #{videoId} AND language = #{language} AND kind = 'SUBTITLE'
        """
    )
    fun markSubtitleRawUploaded(
        @Param("videoId") videoId: Long,
        @Param("language") language: String,
        @Param("rawUrl") rawUrl: String,
        @Param("now") now: OffsetDateTime,
    ): Int
}
