package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.Resources
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update
import org.apache.ibatis.annotations.Param

@Mapper
interface ResourcesMapper {
    @Select("SELECT id, url, resource_type, owner_type, owner_id, file_name, content_type, size_bytes, sha256, visibility, status, created_by, created_at, updated_at, deleted_at FROM resources WHERE id = #{id} AND deleted_at IS NULL AND status != 'DELETED' LIMIT 1")
    fun findById(id: Long): Resources?

    @Select("SELECT id, url, resource_type, owner_type, owner_id, file_name, content_type, size_bytes, sha256, visibility, status, created_by, created_at, updated_at, deleted_at FROM resources WHERE url = #{url} AND deleted_at IS NULL AND status != 'DELETED' LIMIT 1")
    fun findByUrl(url: String): Resources?

    @Select(
        """
        <script>
        SELECT id, url, resource_type, owner_type, owner_id, file_name, content_type, size_bytes, sha256, visibility, status, created_by, created_at, updated_at, deleted_at
        FROM resources
        WHERE deleted_at IS NULL
          AND status != 'DELETED'
          AND url IN
        <foreach item="url" collection="urls" open="(" separator="," close=")">
            #{url}
        </foreach>
        </script>
        """
    )
    fun findByUrls(@Param("urls") urls: List<String>): List<Resources>

    @Insert("INSERT INTO resources (url, resource_type, owner_type, owner_id, file_name, content_type, size_bytes, sha256, visibility, status, created_by) VALUES (#{url}, #{resourceType}, #{ownerType}, #{ownerId}, #{fileName}, #{contentType}, #{sizeBytes}, #{sha256}, #{visibility}, #{status}, #{createdBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: Resources): Int

    @Insert(
        value = [
            """
        INSERT INTO resources (
          url,
          resource_type,
          owner_type,
          owner_id,
          file_name,
          content_type,
          size_bytes,
          sha256,
          visibility,
          status,
          created_by
        )
        VALUES (
          #{url},
          #{resourceType},
          #{ownerType},
          #{ownerId},
          #{fileName},
          #{contentType},
          #{sizeBytes},
          #{sha256},
          #{visibility},
          #{status},
          #{createdBy}
        )
        ON CONFLICT (url) DO UPDATE SET
          resource_type = EXCLUDED.resource_type,
          owner_type = EXCLUDED.owner_type,
          owner_id = EXCLUDED.owner_id,
          file_name = EXCLUDED.file_name,
          content_type = EXCLUDED.content_type,
          size_bytes = EXCLUDED.size_bytes,
          sha256 = EXCLUDED.sha256,
          visibility = EXCLUDED.visibility,
          status = EXCLUDED.status,
          updated_at = CURRENT_TIMESTAMP,
          deleted_at = NULL
            """,
        ],
        databaseId = "postgresql",
    )
    @Insert(
        value = [
            """
        MERGE INTO resources AS target
        USING (
          VALUES (
            #{url},
            #{resourceType},
            #{ownerType},
            #{ownerId},
            #{fileName},
            #{contentType},
            #{sizeBytes},
            #{sha256},
            #{visibility},
            #{status},
            #{createdBy}
          )
        ) AS source (
          url,
          resource_type,
          owner_type,
          owner_id,
          file_name,
          content_type,
          size_bytes,
          sha256,
          visibility,
          status,
          created_by
        )
        ON target.url = source.url
        WHEN MATCHED THEN UPDATE SET
          resource_type = source.resource_type,
          owner_type = source.owner_type,
          owner_id = source.owner_id,
          file_name = source.file_name,
          content_type = source.content_type,
          size_bytes = source.size_bytes,
          sha256 = source.sha256,
          visibility = source.visibility,
          status = source.status,
          updated_at = CURRENT_TIMESTAMP,
          deleted_at = NULL
        WHEN NOT MATCHED THEN INSERT (
          url,
          resource_type,
          owner_type,
          owner_id,
          file_name,
          content_type,
          size_bytes,
          sha256,
          visibility,
          status,
          created_by
        )
        VALUES (
          source.url,
          source.resource_type,
          source.owner_type,
          source.owner_id,
          source.file_name,
          source.content_type,
          source.size_bytes,
          source.sha256,
          source.visibility,
          source.status,
          source.created_by
        )
            """,
        ],
        databaseId = "h2",
    )
    fun upsertReadyMediaOutputResource(entity: Resources): Int

    @Insert(
        value = [
            """
        INSERT INTO resources (
          url,
          resource_type,
          owner_type,
          owner_id,
          file_name,
          content_type,
          size_bytes,
          sha256,
          visibility,
          status,
          created_by
        )
        VALUES (
          #{url},
          #{resourceType},
          #{ownerType},
          #{ownerId},
          #{fileName},
          #{contentType},
          #{sizeBytes},
          #{sha256},
          #{visibility},
          #{status},
          #{createdBy}
        )
        ON CONFLICT (url) DO UPDATE SET
          resource_type = EXCLUDED.resource_type,
          owner_type = EXCLUDED.owner_type,
          owner_id = EXCLUDED.owner_id,
          file_name = COALESCE(resources.file_name, EXCLUDED.file_name),
          content_type = CASE WHEN resources.status = 'CREATED' THEN COALESCE(EXCLUDED.content_type, resources.content_type) ELSE resources.content_type END,
          size_bytes = CASE WHEN resources.status = 'CREATED' THEN COALESCE(EXCLUDED.size_bytes, resources.size_bytes) ELSE resources.size_bytes END,
          sha256 = CASE WHEN resources.status = 'CREATED' THEN COALESCE(EXCLUDED.sha256, resources.sha256) ELSE resources.sha256 END,
          visibility = EXCLUDED.visibility,
          status = CASE WHEN resources.status = 'DELETED' THEN EXCLUDED.status ELSE resources.status END,
          updated_at = CURRENT_TIMESTAMP,
          deleted_at = NULL
            """,
        ],
        databaseId = "postgresql",
    )
    @Insert(
        value = [
            """
        MERGE INTO resources AS target
        USING (
          VALUES (
            #{url},
            #{resourceType},
            #{ownerType},
            #{ownerId},
            #{fileName},
            #{contentType},
            #{sizeBytes},
            #{sha256},
            #{visibility},
            #{status},
            #{createdBy}
          )
        ) AS source (
          url,
          resource_type,
          owner_type,
          owner_id,
          file_name,
          content_type,
          size_bytes,
          sha256,
          visibility,
          status,
          created_by
        )
        ON target.url = source.url
        WHEN MATCHED THEN UPDATE SET
          resource_type = source.resource_type,
          owner_type = source.owner_type,
          owner_id = source.owner_id,
          file_name = COALESCE(target.file_name, source.file_name),
          content_type = CASE WHEN target.status = 'CREATED' THEN COALESCE(source.content_type, target.content_type) ELSE target.content_type END,
          size_bytes = CASE WHEN target.status = 'CREATED' THEN COALESCE(source.size_bytes, target.size_bytes) ELSE target.size_bytes END,
          sha256 = CASE WHEN target.status = 'CREATED' THEN COALESCE(source.sha256, target.sha256) ELSE target.sha256 END,
          visibility = source.visibility,
          status = CASE WHEN target.status = 'DELETED' THEN source.status ELSE target.status END,
          updated_at = CURRENT_TIMESTAMP,
          deleted_at = NULL
        WHEN NOT MATCHED THEN INSERT (
          url,
          resource_type,
          owner_type,
          owner_id,
          file_name,
          content_type,
          size_bytes,
          sha256,
          visibility,
          status,
          created_by
        )
        VALUES (
          source.url,
          source.resource_type,
          source.owner_type,
          source.owner_id,
          source.file_name,
          source.content_type,
          source.size_bytes,
          source.sha256,
          source.visibility,
          source.status,
          source.created_by
        )
            """,
        ],
        databaseId = "h2",
    )
    fun upsertCreatedUploadResource(entity: Resources): Int

    @Select("SELECT COUNT(1) FROM resources WHERE url = #{url}")
    fun countByUrl(url: String): Int

    @Update(
        """
        UPDATE resources
        SET content_type = #{contentType}, size_bytes = #{sizeBytes}, sha256 = #{sha256}, status = 'READY', updated_at = CURRENT_TIMESTAMP, deleted_at = NULL
        WHERE id = #{resourceId}
        """
    )
    fun markReadyFromUpload(
        @Param("resourceId") resourceId: Long,
        @Param("contentType") contentType: String?,
        @Param("sizeBytes") sizeBytes: Long?,
        @Param("sha256") sha256: String?,
    ): Int

    @Update(
        """
        UPDATE resources
        SET status = 'DELETED', deleted_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP
        WHERE id = #{resourceId}
          AND deleted_at IS NULL
          AND status != 'DELETED'
        """
    )
    fun softDelete(@Param("resourceId") resourceId: Long): Int

}
