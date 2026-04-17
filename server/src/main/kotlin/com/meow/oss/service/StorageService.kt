package com.meow.oss.service

import com.meow.oss.entity.ObjectMetaData
import java.io.InputStream
import java.nio.file.Path

interface StorageService {
    fun putObject(inputStream: InputStream, originalFilename: String, contentType: String?, size: Long): String

    fun getObjectPath(key: String): Path

    fun getObjectMeta(key: String): ObjectMetaData

    fun deleteObject(key: String)

    fun initiateMultipartUpload(originalFilename: String, contentType: String?): String

    fun uploadPart(uploadId: String, partNumber: Int, inputStream: InputStream)

    fun completeMultipartUpload(uploadId: String): String
}
