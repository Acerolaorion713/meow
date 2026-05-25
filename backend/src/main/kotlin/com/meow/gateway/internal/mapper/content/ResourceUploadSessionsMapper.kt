package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.ResourceUploadSessions
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update

@Mapper
interface ResourceUploadSessionsMapper {
    @Select("SELECT id, resource_id, user_id, resource_type, owner_type, owner_id, purpose, url, file_name, content_type, size_bytes, sha256, status, write_token_expires_at, expires_at, completed_at, canceled_at, failed_reason, created_at, updated_at FROM resource_upload_sessions WHERE id = #{id} LIMIT 1")
    fun findById(id: String): ResourceUploadSessions?

    @Insert("INSERT INTO resource_upload_sessions (id, resource_id, user_id, resource_type, owner_type, owner_id, purpose, url, file_name, content_type, size_bytes, sha256, status, write_token_expires_at, expires_at) VALUES (#{id}, #{resourceId}, #{userId}, #{resourceType}, #{ownerType}, #{ownerId}, #{purpose}, #{url}, #{fileName}, #{contentType}, #{sizeBytes}, #{sha256}, #{status}, #{writeTokenExpiresAt}, #{expiresAt})")
    fun insert(entity: ResourceUploadSessions): Int

    @Select("SELECT COUNT(1) FROM resource_upload_sessions WHERE url = #{url}")
    fun countByUrl(url: String): Int

    @Update("UPDATE resource_upload_sessions SET status = 'COMPLETED', completed_at = #{now}, updated_at = #{now} WHERE id = #{id} AND status = 'CREATED'")
    fun markCompleted(@Param("id") id: String, @Param("now") now: java.time.OffsetDateTime): Int

    @Update("UPDATE resource_upload_sessions SET status = 'CANCELED', canceled_at = #{now}, updated_at = #{now} WHERE id = #{id} AND status = 'CREATED'")
    fun markCanceled(@Param("id") id: String, @Param("now") now: java.time.OffsetDateTime): Int
}
