package com.meow.oss.mapper

import com.meow.oss.entity.MultipartUpload
import java.time.LocalDateTime
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update

@Mapper
interface MultipartUploadMapper {
    @Insert(
        """
            INSERT INTO multipart_upload (upload_id, bucket_name, object_key, file_hash, total_size, total_parts, uploaded_parts, created_at, expires_at)
            VALUES (#{uploadId}, #{bucketName}, #{objectKey}, #{fileHash}, #{totalSize}, #{totalParts}, #{uploadedParts}, #{createdAt}, #{expiresAt})
        """,
    )
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(upload: MultipartUpload): Int

    @Select(
        """
            SELECT id, upload_id, bucket_name, object_key, file_hash, total_size, total_parts, uploaded_parts, created_at, expires_at
        FROM multipart_upload
        WHERE upload_id = #{uploadId}
        LIMIT 1
        """,
    )
    fun findByUploadId(uploadId: String): MultipartUpload?

    @Select(
        """
            SELECT id, upload_id, bucket_name, object_key, file_hash, total_size, total_parts, uploaded_parts, created_at, expires_at
        FROM multipart_upload
        WHERE expires_at < #{expiresAt}
        """,
    )
    fun findExpiredBefore(expiresAt: LocalDateTime): List<MultipartUpload>

    @Update("UPDATE multipart_upload SET expires_at = #{expiresAt} WHERE upload_id = #{uploadId}")
    fun updateExpiresAt(uploadId: String, expiresAt: LocalDateTime): Int

    @Delete("DELETE FROM multipart_upload WHERE upload_id = #{uploadId}")
    fun deleteByUploadId(uploadId: String): Int
}
