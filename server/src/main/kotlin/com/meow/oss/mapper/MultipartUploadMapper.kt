package com.meow.oss.mapper

import com.meow.oss.entity.MultipartUpload
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update

@Mapper
interface MultipartUploadMapper {
    @Insert(
        """
        INSERT INTO multipart_upload (original_filename, content_type, status, created_at)
        VALUES (#{originalFilename}, #{contentType}, #{status}, #{createdAt})
        """,
    )
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(upload: MultipartUpload): Int

    @Select(
        """
        SELECT id, original_filename, content_type, status, created_at, completed_at
        FROM multipart_upload
        WHERE id = #{id}
        LIMIT 1
        """,
    )
    fun findById(id: Long): MultipartUpload?

    @Update(
        """
        UPDATE multipart_upload
        SET status = #{status},
            completed_at = #{completedAt}
        WHERE id = #{id}
        """,
    )
    fun updateStatus(upload: MultipartUpload): Int
}
