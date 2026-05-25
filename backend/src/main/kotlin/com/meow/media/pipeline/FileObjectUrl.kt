package com.meow.media.pipeline

data class FileObjectUrl(
    val bucket: String,
    val key: String,
) {
    fun toPath(): String = "$FILE_PREFIX$bucket/$key"

    companion object {
        private const val FILE_PREFIX = "/file/"
        private const val INTERNAL_FILE_PREFIX = "/internal/file/"

        fun parse(url: String): FileObjectUrl {
            val value = url.trim()
            require(value.isNotBlank()) { "file object url must not be blank" }
            require(!value.startsWith("http://") && !value.startsWith("https://") && !value.startsWith("file://")) {
                "file object url must be a site-local /file/{bucket}/{key} path"
            }
            require(!value.startsWith(INTERNAL_FILE_PREFIX)) {
                "internal file url must not be stored or used as a business file object url"
            }
            require(value.startsWith(FILE_PREFIX)) {
                "file object url must start with /file/"
            }

            val remainder = value.removePrefix(FILE_PREFIX)
            val slashIndex = remainder.indexOf('/')
            require(slashIndex > 0) { "file object url must include bucket and key" }

            val bucket = remainder.substring(0, slashIndex)
            val key = remainder.substring(slashIndex + 1)
            require(bucket.isNotBlank()) { "file object url bucket must not be blank" }
            require(key.isNotBlank()) { "file object url key must not be blank" }
            require(key != "/") { "file object url key must not be blank" }

            return FileObjectUrl(bucket = bucket, key = key)
        }
    }
}
