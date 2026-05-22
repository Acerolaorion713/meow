package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.ResourceUploadSessions
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Select

@Mapper
interface ResourceUploadSessionsMapper {
    @Select("SELECT id, resource_id, user_id, resource_type, owner_type, owner_id, purpose, url, file_name, content_type, size_bytes, sha256, status, write_token_expires_at, expires_at, completed_at, canceled_at, failed_reason, created_at, updated_at FROM resource_upload_sessions WHERE id = #{id} LIMIT 1")
    fun findById(id: String): ResourceUploadSessions?

    @Insert("INSERT INTO resource_upload_sessions (id, resource_id, user_id, resource_type, owner_type, owner_id, purpose, url, file_name, content_type, size_bytes, sha256, status, write_token_expires_at, expires_at) VALUES (#{id}, #{resourceId}, #{userId}, #{resourceType}, #{ownerType}, #{ownerId}, #{purpose}, #{url}, #{fileName}, #{contentType}, #{sizeBytes}, #{sha256}, #{status}, #{writeTokenExpiresAt}, #{expiresAt})")
    fun insert(entity: ResourceUploadSessions): Int
}
