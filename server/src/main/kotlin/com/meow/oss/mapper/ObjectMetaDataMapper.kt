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
        SELECT id, object_key, physical_path, file_hash, mime_type, size, created_at
        FROM object_meta
        WHERE object_key = #{objectKey}
        LIMIT 1
        """,
    )
    fun findByObjectKey(objectKey: String): ObjectMetaData?

    @Insert(
        """
        INSERT INTO object_meta (object_key, physical_path, file_hash, mime_type, size, created_at)
        VALUES (#{objectKey}, #{physicalPath}, #{fileHash}, #{mimeType}, #{size}, #{createdAt})
        """,
    )
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(metaData: ObjectMetaData): Int

    @Delete("DELETE FROM object_meta WHERE object_key = #{objectKey}")
    fun deleteByObjectKey(objectKey: String): Int
}
