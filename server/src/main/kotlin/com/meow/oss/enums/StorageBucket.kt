package com.meow.oss.enums

enum class StorageBucket(val bucketName: String) {
    PUBLIC("public"),
    PRIVATE("private"),
    ;

    companion object {
        fun from(bucket: String): StorageBucket? = entries.firstOrNull { it.bucketName == bucket.lowercase() }
    }
}
