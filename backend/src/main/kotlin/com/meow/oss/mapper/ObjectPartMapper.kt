package com.meow.oss.mapper

import com.meow.oss.entity.ObjectPart
import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

@Mapper
interface ObjectPartMapper {
    @Insert(
        """
            INSERT INTO object_part (file_hash, part_number, part_hash, size, created_at)
            VALUES (#{fileHash}, #{partNumber}, #{partHash}, #{size}, #{createdAt})
        """,
    )
    @Options(useGeneratedKeys = true, keyProperty = "id")
    fun insert(part: ObjectPart): Int

    @Select(
        """
            SELECT id, file_hash, part_number, part_hash, size, created_at
            FROM object_part
            WHERE file_hash = #{fileHash}
            ORDER BY part_number ASC
        """,
    )
    fun findByFileHash(fileHash: String): List<ObjectPart>

    @Select("SELECT COUNT(1) FROM object_part WHERE file_hash = #{fileHash}")
    fun countByFileHash(fileHash: String): Long

    @Select("SELECT COUNT(1) FROM object_part WHERE part_hash = #{partHash}")
    fun countByPartHash(partHash: String): Long

    @Delete("DELETE FROM object_part WHERE file_hash = #{fileHash}")
    fun deleteByFileHash(fileHash: String): Int
}
