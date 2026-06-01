package com.meow.gateway.internal.mapper.content

import com.meow.content.entity.Communities
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import java.time.OffsetDateTime

data class SearchCommunityRow(
    val id: Long,
    val slug: String,
    val name: String,
    val description: String?,
    val coverUrl: String?,
    val status: String,
    val createdAt: OffsetDateTime,
    val updatedAt: OffsetDateTime,
)

@Mapper
interface CommunitiesMapper {
    @Select("SELECT id, name, slug, description, cover_url, status, created_by, created_at, updated_at, deleted_at FROM communities WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): Communities?

    @Select("SELECT id, name, slug, description, cover_url, status, created_by, created_at, updated_at, deleted_at FROM communities ORDER BY created_at DESC LIMIT #{limit} OFFSET #{offset}")
    fun listByCreatedAtDesc(@Param("limit") limit: Int, @Param("offset") offset: Int): List<Communities>

    @Select("SELECT COUNT(1) FROM communities")
    fun countAll(): Long

    @Select("SELECT id, name, slug, description, cover_url, status, created_by, created_at, updated_at, deleted_at FROM communities WHERE id = #{id} AND status = 'ACTIVE' AND deleted_at IS NULL LIMIT 1")
    fun findActiveById(id: Long): Communities?

    @Select("SELECT id, name, slug, description, cover_url, status, created_by, created_at, updated_at, deleted_at FROM communities WHERE slug = #{slug} AND status = 'ACTIVE' AND deleted_at IS NULL LIMIT 1")
    fun findActiveBySlug(slug: String): Communities?

    @Select("SELECT id, name, slug, description, cover_url, status, created_by, created_at, updated_at, deleted_at FROM communities WHERE status = 'ACTIVE' AND deleted_at IS NULL ORDER BY created_at DESC, id DESC LIMIT #{limit} OFFSET #{offset}")
    fun listActiveByCreatedAtDesc(@Param("limit") limit: Int, @Param("offset") offset: Int): List<Communities>

    @Select("SELECT id, name, slug, description, cover_url, status, created_by, created_at, updated_at, deleted_at FROM communities WHERE status = 'ACTIVE' AND deleted_at IS NULL ORDER BY created_at DESC, id DESC LIMIT #{limit} OFFSET #{offset}")
    fun listActiveHot(@Param("limit") limit: Int, @Param("offset") offset: Int): List<Communities>

    @Select(
        """
        <script>
        SELECT id, name, slug, description, cover_url, status, created_by, created_at, updated_at, deleted_at
        FROM communities
        WHERE status = 'ACTIVE'
          AND deleted_at IS NULL
          AND id IN
        <foreach item="id" collection="ids" open="(" separator="," close=")">
            #{id}
        </foreach>
        </script>
        """
    )
    fun listActiveByIds(@Param("ids") ids: List<Long>): List<Communities>

    @Select("SELECT id FROM communities WHERE status = 'ACTIVE' AND deleted_at IS NULL")
    fun listActiveIds(): List<Long>

    @Select("SELECT COUNT(1) FROM communities WHERE status = 'ACTIVE' AND deleted_at IS NULL")
    fun countActive(): Long

    @Select("SELECT COUNT(1) FROM communities WHERE slug = #{slug}")
    fun countBySlug(slug: String): Long

    @Select("SELECT COUNT(1) FROM communities WHERE name = #{name}")
    fun countByName(name: String): Long

    @Insert("INSERT INTO communities (name, slug, description, cover_url, status, created_by) VALUES (#{name}, #{slug}, #{description}, #{coverUrl}, #{status}, #{createdBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: Communities): Int

    @Select(
        """
        SELECT id, slug, name, description, cover_url AS coverUrl, status, created_at AS createdAt, updated_at AS updatedAt
        FROM communities
        WHERE status = 'ACTIVE'
          AND deleted_at IS NULL
          AND (
            LOWER(name) LIKE LOWER(CONCAT('%', #{keyword}, '%'))
            OR LOWER(slug) LIKE LOWER(CONCAT('%', #{keyword}, '%'))
            OR LOWER(COALESCE(description, '')) LIKE LOWER(CONCAT('%', #{keyword}, '%'))
          )
        ORDER BY created_at DESC, id DESC
        LIMIT #{limit}
        """
    )
    fun searchActiveCommunities(@Param("keyword") keyword: String, @Param("limit") limit: Int): List<SearchCommunityRow>

    @Select(
        """
        SELECT COUNT(1)
        FROM communities
        WHERE status = 'ACTIVE'
          AND deleted_at IS NULL
          AND (
            LOWER(name) LIKE LOWER(CONCAT('%', #{keyword}, '%'))
            OR LOWER(slug) LIKE LOWER(CONCAT('%', #{keyword}, '%'))
            OR LOWER(COALESCE(description, '')) LIKE LOWER(CONCAT('%', #{keyword}, '%'))
          )
        """
    )
    fun countActiveCommunityMatches(keyword: String): Long
}
