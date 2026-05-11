package com.meow.oss.mapper

import com.meow.oss.entity.MultipartUploadPart
import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

@Mapper
interface MultipartUploadPartMapper {
    @Insert(
        """
            INSERT INTO multipart_upload_part (upload_id, part_number, part_hash, size, created_at)
            VALUES (#{uploadId}, #{partNumber}, #{partHash}, #{size}, #{createdAt})
        """,
    )
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(part: MultipartUploadPart): Int

    @Select(
        """
            SELECT id, upload_id, part_number, part_hash, size, created_at
            FROM multipart_upload_part
            WHERE upload_id = #{uploadId} AND part_number = #{partNumber}
            LIMIT 1
        """,
    )
    fun findByUploadIdAndPartNumber(uploadId: String, partNumber: Int): MultipartUploadPart?

    @Select(
        """
            SELECT id, upload_id, part_number, part_hash, size, created_at
            FROM multipart_upload_part
            WHERE upload_id = #{uploadId}
            ORDER BY part_number ASC
        """,
    )
    fun findByUploadId(uploadId: String): List<MultipartUploadPart>

    @Delete(
        """
            DELETE FROM multipart_upload_part
            WHERE upload_id = #{uploadId} AND part_number = #{partNumber}
        """,
    )
    fun deleteByUploadIdAndPartNumber(uploadId: String, partNumber: Int): Int

    @Delete("DELETE FROM multipart_upload_part WHERE upload_id = #{uploadId}")
    fun deleteByUploadId(uploadId: String): Int

    @Select("SELECT COUNT(1) FROM multipart_upload_part WHERE part_hash = #{partHash}")
    fun countByPartHash(partHash: String): Long
}
