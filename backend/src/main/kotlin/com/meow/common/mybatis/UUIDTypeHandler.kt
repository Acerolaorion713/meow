package com.meow.common.mybatis

import org.apache.ibatis.type.BaseTypeHandler
import org.apache.ibatis.type.JdbcType
import org.apache.ibatis.type.MappedJdbcTypes
import org.apache.ibatis.type.MappedTypes
import java.sql.CallableStatement
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.util.UUID

@MappedTypes(UUID::class)
@MappedJdbcTypes(JdbcType.OTHER)
class UUIDTypeHandler : BaseTypeHandler<UUID>() {
    override fun setNonNullParameter(ps: PreparedStatement, i: Int, parameter: UUID, jdbcType: JdbcType?) {
        ps.setObject(i, parameter)
    }

    override fun getNullableResult(rs: ResultSet, columnName: String): UUID? {
        val value = rs.getObject(columnName) ?: return null
        return toUuid(value)
    }

    override fun getNullableResult(rs: ResultSet, columnIndex: Int): UUID? {
        val value = rs.getObject(columnIndex) ?: return null
        return toUuid(value)
    }

    override fun getNullableResult(cs: CallableStatement, columnIndex: Int): UUID? {
        val value = cs.getObject(columnIndex) ?: return null
        return toUuid(value)
    }

    private fun toUuid(value: Any): UUID {
        if (value is UUID) {
            return value
        }
        return UUID.fromString(value.toString())
    }
}
