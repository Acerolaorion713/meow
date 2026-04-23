package com.meow.oss.mapper

import com.meow.oss.entity.ObjectMetaData
import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

@Mapper
interface ObjectMetaDataMapper {
    @Select(
        """
        SELECT id, bucket_name, object_key, physical_path, file_hash, mime_type, size, created_at
        FROM object_meta
        WHERE bucket_name = #{bucketName} AND object_key = #{objectKey}
        LIMIT 1
        """,
    )
    fun findByBucketAndKey(bucketName: String, objectKey: String): ObjectMetaData?

    @Select(
        """
        SELECT physical_path
        FROM object_meta
        WHERE file_hash = #{fileHash}
        LIMIT 1
        """,
    )
    fun findAnyPhysicalPathByFileHash(fileHash: String): String?

    @Select("SELECT COUNT(1) FROM object_meta WHERE file_hash = #{fileHash}")
    fun countByFileHash(fileHash: String): Long

    @Insert(
        """
        INSERT INTO object_meta (bucket_name, object_key, physical_path, file_hash, mime_type, size, created_at)
        VALUES (#{bucketName}, #{objectKey}, #{physicalPath}, #{fileHash}, #{mimeType}, #{size}, #{createdAt})
        """,
    )
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(metaData: ObjectMetaData): Int

    @Delete("DELETE FROM object_meta WHERE bucket_name = #{bucketName} AND object_key = #{objectKey}")
    fun deleteByBucketAndKey(bucketName: String, objectKey: String): Int
}
