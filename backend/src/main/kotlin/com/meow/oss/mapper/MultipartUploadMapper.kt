package com.meow.oss.mapper

import com.meow.oss.entity.MultipartUpload
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Select

@Mapper
interface MultipartUploadMapper {
    @Insert(
        """
            INSERT INTO multipart_upload (upload_id, bucket_name, object_key, file_hash, total_parts, uploaded_parts, created_at, expires_at)
            VALUES (#{uploadId}, #{bucketName}, #{objectKey}, #{fileHash}, #{totalParts}, #{uploadedParts}, #{createdAt}, #{expiresAt})
        """,
    )
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(upload: MultipartUpload): Int

    @Select(
        """
            SELECT id, upload_id, bucket_name, object_key, file_hash, total_parts, uploaded_parts, created_at, expires_at
        FROM multipart_upload
        WHERE upload_id = #{uploadId}
        LIMIT 1
        """,
    )
    fun findByUploadId(uploadId: String): MultipartUpload?

    @Delete("DELETE FROM multipart_upload WHERE upload_id = #{uploadId}")
    fun deleteByUploadId(uploadId: String): Int
}
