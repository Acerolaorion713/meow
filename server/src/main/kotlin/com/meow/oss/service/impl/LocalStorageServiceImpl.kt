package com.meow.oss.service.impl

import com.meow.common.exception.BusinessException
import com.meow.common.exception.ErrorCode
import com.meow.oss.entity.MultipartUpload
import com.meow.oss.config.StorageProperties
import com.meow.oss.entity.ObjectMetaData
import com.meow.oss.mapper.MultipartUploadMapper
import com.meow.oss.mapper.ObjectMetaDataMapper
import com.meow.oss.service.StorageService
import org.springframework.stereotype.Service
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.DigestInputStream
import java.security.MessageDigest
import java.time.LocalDateTime
import java.util.Comparator
import java.util.UUID
import kotlin.streams.toList

@Service
class LocalStorageServiceImpl(
    private val storageProperties: StorageProperties,
    private val objectMetaDataMapper: ObjectMetaDataMapper,
    private val multipartUploadMapper: MultipartUploadMapper,
) : StorageService {

    private val basePath: Path = Path.of(storageProperties.basePath).toAbsolutePath().normalize()
    private val tempPath: Path = Path.of(storageProperties.tempPath).toAbsolutePath().normalize()

    init {
        Files.createDirectories(basePath)
        Files.createDirectories(tempPath)
    }

    override fun putObject(inputStream: InputStream, originalFilename: String, contentType: String?, size: Long): String {
        val key = generateObjectKey(originalFilename)
        val destination = basePath.resolve(key)
        val now = LocalDateTime.now()

        val digest = MessageDigest.getInstance("SHA-256")
        val tempFile = Files.createTempFile(tempPath, "obj-", ".tmp")
        try {
            DigestInputStream(inputStream, digest).use { digestStream ->
                Files.newOutputStream(tempFile).use { output ->
                    digestStream.copyTo(output)
                }
            }

            Files.move(tempFile, destination, StandardCopyOption.REPLACE_EXISTING)
            val finalSize = Files.size(destination)
            val hash = digest.toHexString()
            val resolvedContentType = resolveContentType(contentType, destination)

            objectMetaDataMapper.insert(
                ObjectMetaData(
                    objectKey = key,
                    physicalPath = destination.toString(),
                    fileHash = hash,
                    mimeType = resolvedContentType,
                    size = if (size > 0) size else finalSize,
                    createdAt = now,
                ),
            )
            return key
        } catch (ex: Exception) {
            Files.deleteIfExists(tempFile)
            Files.deleteIfExists(destination)
            throw BusinessException(ErrorCode.STORAGE_IO_ERROR, "文件上传失败: ${ex.message}")
        }
    }

    override fun getObjectPath(key: String): Path = Path.of(getObjectMeta(key).physicalPath)

    override fun getObjectMeta(key: String): ObjectMetaData {
        return objectMetaDataMapper.findByObjectKey(key)
            ?: throw BusinessException(ErrorCode.STORAGE_OBJECT_NOT_FOUND)
    }

    override fun deleteObject(key: String) {
        val metadata = getObjectMeta(key)
        val path = Path.of(metadata.physicalPath)
        try {
            Files.deleteIfExists(path)
            objectMetaDataMapper.deleteByObjectKey(key)
        } catch (ex: Exception) {
            throw BusinessException(ErrorCode.STORAGE_IO_ERROR, "文件删除失败: ${ex.message}")
        }
    }

    override fun initiateMultipartUpload(originalFilename: String, contentType: String?): String {
        val upload = MultipartUpload(
            originalFilename = originalFilename,
            contentType = contentType,
            status = "INITIATED",
            createdAt = LocalDateTime.now(),
        )
        try {
            multipartUploadMapper.insert(upload)
            val uploadId = upload.id?.toString()
                ?: throw BusinessException(ErrorCode.STORAGE_UPLOAD_INIT_FAILED, "未获取到上传任务 ID")

            val uploadDir = tempPath.resolve(uploadId)
            Files.createDirectories(uploadDir)
            return uploadId
        } catch (ex: Exception) {
            throw BusinessException(ErrorCode.STORAGE_UPLOAD_INIT_FAILED, "初始化分片上传失败: ${ex.message}")
        }
    }

    override fun uploadPart(uploadId: String, partNumber: Int, inputStream: InputStream) {
        val upload = findUpload(uploadId)
        if (upload.status != "INITIATED") {
            throw BusinessException(ErrorCode.STORAGE_UPLOAD_NOT_FOUND, "上传任务状态异常")
        }

        if (partNumber <= 0) {
            throw BusinessException(ErrorCode.STORAGE_PART_INVALID)
        }
        val uploadDir = tempPath.resolve(uploadId)
        if (!Files.isDirectory(uploadDir)) {
            throw BusinessException(ErrorCode.STORAGE_UPLOAD_NOT_FOUND)
        }

        val partPath = uploadDir.resolve(partFileName(partNumber))
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            DigestInputStream(inputStream, digest).use { digestStream ->
                Files.newOutputStream(partPath).use { output ->
                    digestStream.copyTo(output)
                }
            }
            Files.writeString(uploadDir.resolve("${partFileName(partNumber)}.sha256"), digest.toHexString())
        } catch (ex: Exception) {
            Files.deleteIfExists(partPath)
            throw BusinessException(ErrorCode.STORAGE_IO_ERROR, "分片上传失败: ${ex.message}")
        }
    }

    override fun completeMultipartUpload(uploadId: String): String {
        val upload = findUpload(uploadId)
        if (upload.status != "INITIATED") {
            throw BusinessException(ErrorCode.STORAGE_UPLOAD_NOT_FOUND, "上传任务状态异常")
        }

        val uploadDir = tempPath.resolve(uploadId)
        if (!Files.isDirectory(uploadDir)) {
            throw BusinessException(ErrorCode.STORAGE_UPLOAD_NOT_FOUND)
        }

        val partFiles = Files.list(uploadDir).use { stream ->
            stream
                .filter { Files.isRegularFile(it) && it.fileName.toString().startsWith("part-") && !it.fileName.toString().endsWith(".sha256") }
                .sorted()
                .toList()
        }
        if (partFiles.isEmpty()) {
            throw BusinessException(ErrorCode.STORAGE_MULTIPART_INCOMPLETE)
        }

        val key = generateObjectKey(upload.originalFilename)
        val destination = basePath.resolve(key)
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            Files.newOutputStream(destination).use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                for (part in partFiles) {
                    val expectedHash = readExpectedPartHash(uploadDir, part)
                    val partDigest = MessageDigest.getInstance("SHA-256")

                    Files.newInputStream(part).use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) {
                                break
                            }
                            partDigest.update(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                        }
                    }

                    val actualHash = partDigest.toHexString()
                    if (actualHash != expectedHash) {
                        throw BusinessException(
                            ErrorCode.STORAGE_MULTIPART_INCOMPLETE,
                            "分片校验失败: ${part.fileName}",
                        )
                    }
                }
            }

            val size = Files.size(destination)
            objectMetaDataMapper.insert(
                ObjectMetaData(
                    objectKey = key,
                    physicalPath = destination.toString(),
                    fileHash = digest.toHexString(),
                    mimeType = resolveContentType(upload.contentType, destination),
                    size = size,
                    createdAt = LocalDateTime.now(),
                ),
            )

            multipartUploadMapper.updateStatus(
                upload.copy(
                    status = "COMPLETED",
                    completedAt = LocalDateTime.now(),
                ),
            )

            cleanupDirectory(uploadDir)
            return key
        } catch (ex: BusinessException) {
            Files.deleteIfExists(destination)
            throw ex
        } catch (ex: Exception) {
            Files.deleteIfExists(destination)
            throw BusinessException(ErrorCode.STORAGE_IO_ERROR, "分片合并失败: ${ex.message}")
        }
    }

    private fun findUpload(uploadId: String): MultipartUpload {
        val id = uploadId.toLongOrNull() ?: throw BusinessException(ErrorCode.STORAGE_UPLOAD_NOT_FOUND)
        return multipartUploadMapper.findById(id) ?: throw BusinessException(ErrorCode.STORAGE_UPLOAD_NOT_FOUND)
    }

    private fun cleanupDirectory(dir: Path) {
        Files.walk(dir).use { stream ->
            stream
                .sorted(Comparator.reverseOrder())
                .forEach { Files.deleteIfExists(it) }
        }
    }

    private fun readExpectedPartHash(uploadDir: Path, part: Path): String {
        val checksumFile = uploadDir.resolve("${part.fileName}.sha256")
        if (!Files.exists(checksumFile)) {
            throw BusinessException(
                ErrorCode.STORAGE_MULTIPART_INCOMPLETE,
                "分片校验文件缺失: ${checksumFile.fileName}",
            )
        }

        val checksum = Files.readString(checksumFile).trim().lowercase()
        if (!checksum.matches(Regex("^[a-f0-9]{64}$"))) {
            throw BusinessException(
                ErrorCode.STORAGE_MULTIPART_INCOMPLETE,
                "分片校验值非法: ${checksumFile.fileName}",
            )
        }
        return checksum
    }

    private fun generateObjectKey(originalFilename: String): String {
        val extension = originalFilename.substringAfterLast('.', "")
            .trim()
            .lowercase()
            .replace(Regex("[^a-z0-9]"), "")
            .takeIf { it.isNotBlank() }
            ?.let { ".${it}" }
            ?: ""
        return "${UUID.randomUUID()}$extension"
    }

    private fun partFileName(partNumber: Int): String = "part-${partNumber.toString().padStart(6, '0')}"

    private fun resolveContentType(contentType: String?, path: Path): String {
        if (!contentType.isNullOrBlank()) {
            return contentType
        }
        return Files.probeContentType(path) ?: "application/octet-stream"
    }

    private fun MessageDigest.toHexString(): String = digest().joinToString("") { "%02x".format(it) }
}
