package com.meow.gateway.internal.mapper.record

import com.meow.record.entity.Saves
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select

@Mapper
interface SavesMapper {
    @Select("SELECT id, user_id, tutorial_id, created_at FROM saves WHERE id = #{id} LIMIT 1")
    fun findById(id: Long): Saves?

    @Insert("INSERT INTO saves (user_id, tutorial_id) VALUES (#{userId}, #{tutorialId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(entity: Saves): Int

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
}
