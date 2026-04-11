package com.meow.common.support

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.stereotype.Component

@Component
class JsonTestUtil(private val objectMapper: ObjectMapper) {
    fun toJson(value: Any): String = objectMapper.writeValueAsString(value)

    fun readTree(json: String): JsonNode = objectMapper.readTree(json)
}
