package com.meow.oss.service

import com.meow.oss.dto.response.MultipartUploadPartsResponse
import com.meow.oss.dto.response.StorageGcResponse
import com.meow.oss.entity.ObjectMetaData
import java.io.InputStream
import java.io.OutputStream

interface StorageService {
    fun putObject(bucketName: String, objectKey: String, inputStream: InputStream, contentType: String?, size: Long): String

    fun getObjectMeta(bucketName: String, objectKey: String): ObjectMetaData

    fun writeObjectRange(bucketName: String, objectKey: String, start: Long, end: Long, outputStream: OutputStream)

    fun deleteObject(bucketName: String, objectKey: String)

    fun initiateMultipartUpload(
        bucketName: String,
        objectKey: String,
        contentType: String?,
        totalSize: Long,
        fileHash: String,
    ): String

    fun uploadPart(bucketName: String, objectKey: String, uploadId: String, partNumber: Int, inputStream: InputStream)

    fun completeMultipartUpload(bucketName: String, objectKey: String, uploadId: String): String

    fun getMultipartUploadParts(
        bucketName: String,
        objectKey: String,
        uploadId: String,
        includePartHash: Boolean,
    ): MultipartUploadPartsResponse

    fun runGarbageCollector(): StorageGcResponse

    fun createWriteToken(bucketName: String, objectKey: String, expireSeconds: Long?): Pair<String, Long>

    fun verifyWriteToken(bucketName: String, objectKey: String, token: String)

    fun createReadSignature(bucketName: String, objectKey: String, expireSeconds: Long?): Pair<String, Long>

    fun verifyReadSignature(bucketName: String, objectKey: String, expires: Long, sign: String)
}
