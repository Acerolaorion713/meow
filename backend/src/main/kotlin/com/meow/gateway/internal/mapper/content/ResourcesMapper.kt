package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.Resources
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update

@Mapper
interface ResourcesMapper {
    @Select("SELECT id, url, resource_type, owner_type, owner_id, file_name, content_type, size_bytes, sha256, visibility, status, created_by, created_at, updated_at, deleted_at FROM resources WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): Resources?

    @Select("SELECT id, url, resource_type, owner_type, owner_id, file_name, content_type, size_bytes, sha256, visibility, status, created_by, created_at, updated_at, deleted_at FROM resources WHERE url = #{url} LIMIT 1")
    fun findByUrl(url: String): Resources?

    @Insert("INSERT INTO resources (url, resource_type, owner_type, owner_id, file_name, content_type, size_bytes, sha256, visibility, status, created_by) VALUES (#{url}, #{resourceType}, #{ownerType}, #{ownerId}, #{fileName}, #{contentType}, #{sizeBytes}, #{sha256}, #{visibility}, #{status}, #{createdBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: Resources): Int

    @Update(
        """
        UPDATE resources
        SET resource_type = #{entity.resourceType},
          owner_type = #{entity.ownerType},
          owner_id = #{entity.ownerId},
          content_type = #{entity.contentType},
          visibility = #{entity.visibility},
          status = #{entity.status},
          updated_at = CURRENT_TIMESTAMP,
          deleted_at = NULL
        WHERE url = #{entity.url}
        """
    )
    fun upsertReadyMediaOutputResource(@Param("entity") entity: Resources): Int
}
