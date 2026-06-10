package com.meow.gateway.internal.mapper.record

import com.meow.record.entity.Saves
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Delete

@Mapper
interface SavesMapper {
    @Select("SELECT id, user_id, tutorial_id, created_at FROM saves WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): Saves?

    @Insert("INSERT INTO saves (user_id, tutorial_id) VALUES (#{userId}, #{tutorialId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: Saves): Int

    @Select("SELECT id, user_id, tutorial_id, created_at FROM saves WHERE user_id = #{userId} AND tutorial_id = #{tutorialId} LIMIT 1")
    fun findByUserAndTutorial(@Param("userId") userId: Long, @Param("tutorialId") tutorialId: Long): Saves?

    @Delete("DELETE FROM saves WHERE user_id = #{userId} AND tutorial_id = #{tutorialId}")
    fun deleteByUserAndTutorial(@Param("userId") userId: Long, @Param("tutorialId") tutorialId: Long): Int

    @Select(
        """
        <script>
        SELECT tutorial_id AS tutorialId, COUNT(1) AS count
        FROM saves
        WHERE tutorial_id IN
        <foreach item="tutorialId" collection="tutorialIds" open="(" separator="," close=")">
            #{tutorialId}
        </foreach>
        GROUP BY tutorial_id
        </script>
        """
    )
    fun countByTutorialIds(@Param("tutorialIds") tutorialIds: List<Long>): List<RecordTutorialCountRow>

    @Select(
        """
        <script>
        SELECT tutorial_id
        FROM saves
        WHERE user_id = #{userId}
          AND tutorial_id IN
        <foreach item="tutorialId" collection="tutorialIds" open="(" separator="," close=")">
            #{tutorialId}
        </foreach>
        </script>
        """
    )
    fun findSavedTutorialIds(@Param("userId") userId: Long, @Param("tutorialIds") tutorialIds: List<Long>): List<Long>

    @Select(
        """
        <script>
        SELECT id, user_id, tutorial_id, created_at
        FROM saves
        WHERE user_id = #{userId}
          <if test="tutorialIds != null">
            AND tutorial_id IN
            <foreach item="id" collection="tutorialIds" open="(" separator="," close=")">
                #{id}
            </foreach>
          </if>
        ORDER BY
          <choose>
            <when test="sort == 'CREATED_ASC'">created_at ASC, id ASC</when>
            <otherwise>created_at DESC, id DESC</otherwise>
          </choose>
        LIMIT #{limit} OFFSET #{offset}
        </script>
        """
    )
    fun listByUserId(
        @Param("userId") userId: Long,
        @Param("sort") sort: String,
        @Param("tutorialIds") tutorialIds: List<Long>?,
        @Param("limit") limit: Int,
        @Param("offset") offset: Int,
    ): List<Saves>

    @Select(
        """
        <script>
        SELECT COUNT(1) FROM saves WHERE user_id = #{userId}
          <if test="tutorialIds != null">
            AND tutorial_id IN
            <foreach item="id" collection="tutorialIds" open="(" separator="," close=")">
                #{id}
            </foreach>
          </if>
        </script>
        """
    )
    fun countByUserId(@Param("userId") userId: Long, @Param("tutorialIds") tutorialIds: List<Long>?): Long

    @Select(
        "SELECT tutorial_id FROM saves WHERE user_id = #{userId}"
    )
    fun listTutorialIdsByUserId(@Param("userId") userId: Long): List<Long>
}
