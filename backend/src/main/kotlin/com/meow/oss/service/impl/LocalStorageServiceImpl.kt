package com.meow.oss.service.impl

import com.meow.common.exception.BusinessException
import com.meow.common.exception.ErrorCode
import com.meow.oss.config.StorageProperties
import com.meow.oss.entity.MultipartUpload
import com.meow.oss.entity.ObjectMetaData
import com.meow.oss.mapper.MultipartUploadMapper
import com.meow.oss.mapper.ObjectMetaDataMapper
import com.meow.oss.service.StorageService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.security.DigestInputStream
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Comparator
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.streams.toList

@Service
class LocalStorageServiceImpl(
    private val storageProperties: StorageProperties,
    private val objectMetaDataMapper: ObjectMetaDataMapper,
    private val multipartUploadMapper: MultipartUploadMapper,
) : StorageService {

    private val basePath: Path = Path.of(storageProperties.basePath).toAbsolutePath().normalize()
    private val tempPath: Path = Path.of(storageProperties.tempPath).toAbsolutePath().normalize()
    private val uploadCompletionLocks = ConcurrentHashMap<String, ReentrantLock>()

    init {
        Files.createDirectories(basePath)
        Files.createDirectories(tempPath)
    }

    @Transactional(transactionManager = "storageTransactionManager")
    override fun putObject(
        bucketName: String,
        objectKey: String,
        inputStream: InputStream,
        contentType: String?,
        size: Long,
    ): String {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        val now = LocalDateTime.now()
        val previousMeta = objectMetaDataMapper.findByBucketAndKey(safeBucket, safeKey)

        val digest = MessageDigest.getInstance("SHA-256")
        val tempFile = Files.createTempFile(tempPath, "obj-", ".tmp")
        var wroteNewFile = false
        var finalPhysicalPath: Path? = null
        try {
            DigestInputStream(inputStream, digest).use { digestStream ->
                Files.newOutputStream(tempFile).use { output ->
                    digestStream.copyTo(output)
                }
            }

            val finalSize = Files.size(tempFile)
            val hash = digest.toHexString()
            val resolvedContentType = resolveContentType(contentType, tempFile)

            val existingPhysicalPath = objectMetaDataMapper.findAnyPhysicalPathByFileHash(hash)
                ?.let { Path.of(it) }
                ?.takeIf { Files.exists(it) }
            val destination = existingPhysicalPath ?: resolveHashedPath(hash)

            if (existingPhysicalPath == null) {
                Files.createDirectories(destination.parent)
                if (Files.exists(destination)) {
                    Files.deleteIfExists(tempFile)
                } else {
                    Files.move(tempFile, destination, StandardCopyOption.ATOMIC_MOVE)
                    wroteNewFile = true
                }
            } else {
                Files.deleteIfExists(tempFile)
            }
            finalPhysicalPath = destination

            objectMetaDataMapper.deleteByBucketAndKey(safeBucket, safeKey)
            objectMetaDataMapper.insert(
                ObjectMetaData(
                    bucketName = safeBucket,
                    objectKey = safeKey,
                    physicalPath = destination.toString(),
                    fileHash = hash,
                    mimeType = resolvedContentType,
                    size = if (size > 0) size else finalSize,
                    createdAt = now,
                ),
            )

            cleanupIfUnreferenced(previousMeta)
            return safeKey
        } catch (ex: Exception) {
            Files.deleteIfExists(tempFile)
            if (wroteNewFile && finalPhysicalPath != null && objectMetaDataMapper.countByFileHash(hashFromPath(finalPhysicalPath)) == 0L) {
                Files.deleteIfExists(finalPhysicalPath)
            }
            throw BusinessException(ErrorCode.STORAGE_IO_ERROR, "文件上传失败: ${ex.message}")
        }
    }

    override fun getObjectPath(bucketName: String, objectKey: String): Path =
        Path.of(getObjectMeta(bucketName, objectKey).physicalPath)

    override fun getObjectMeta(bucketName: String, objectKey: String): ObjectMetaData {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        return objectMetaDataMapper.findByBucketAndKey(safeBucket, safeKey)
            ?: throw BusinessException(ErrorCode.STORAGE_OBJECT_NOT_FOUND)
    }

    @Transactional(transactionManager = "storageTransactionManager")
    override fun deleteObject(bucketName: String, objectKey: String) {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        val metadata = getObjectMeta(safeBucket, safeKey)
        val path = Path.of(metadata.physicalPath)
        try {
            objectMetaDataMapper.deleteByBucketAndKey(safeBucket, safeKey)
            if (objectMetaDataMapper.countByFileHash(metadata.fileHash) == 0L) {
                Files.deleteIfExists(path)
            }
        } catch (ex: Exception) {
            throw BusinessException(ErrorCode.STORAGE_IO_ERROR, "文件删除失败: ${ex.message}")
        }
    }

    override fun initiateMultipartUpload(bucketName: String, objectKey: String, contentType: String?): String {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        val uploadId = UUID.randomUUID().toString()
        val upload = MultipartUpload(
            uploadId = uploadId,
            bucketName = safeBucket,
            objectKey = safeKey,
            contentType = contentType,
            createdAt = LocalDateTime.now(),
            expiresAt = LocalDateTime.now().plusSeconds(storageProperties.writeTokenExpireSeconds),
        )
        try {
            multipartUploadMapper.insert(upload)
            val uploadDir = tempPath.resolve(uploadId)
            Files.createDirectories(uploadDir)
            return uploadId
        } catch (ex: Exception) {
            throw BusinessException(ErrorCode.STORAGE_UPLOAD_INIT_FAILED, "初始化分片上传失败: ${ex.message}")
        }
    }

    override fun uploadPart(bucketName: String, objectKey: String, uploadId: String, partNumber: Int, inputStream: InputStream) {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        val upload = findUpload(uploadId, safeBucket, safeKey)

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

    @Transactional(transactionManager = "storageTransactionManager")
    override fun completeMultipartUpload(bucketName: String, objectKey: String, uploadId: String): String {
        val completionLock = uploadCompletionLocks.computeIfAbsent(uploadId) { ReentrantLock() }
        completionLock.lock()
        try {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        val upload = findUpload(uploadId, safeBucket, safeKey)
        val previousMeta = objectMetaDataMapper.findByBucketAndKey(safeBucket, safeKey)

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
        validateContiguousParts(partFiles)

        val mergedTemp = Files.createTempFile(tempPath, "merge-", ".tmp")
        val digest = MessageDigest.getInstance("SHA-256")
        var wroteNewFile = false
        var finalPhysicalPath: Path? = null
        try {
            Files.newOutputStream(mergedTemp).use { output ->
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

            val size = Files.size(mergedTemp)
            val mergedHash = digest.toHexString()
            val existingPhysicalPath = objectMetaDataMapper.findAnyPhysicalPathByFileHash(mergedHash)
                ?.let { Path.of(it) }
                ?.takeIf { Files.exists(it) }
            val destination = existingPhysicalPath ?: resolveHashedPath(mergedHash)

            if (existingPhysicalPath == null) {
                Files.createDirectories(destination.parent)
                if (Files.exists(destination)) {
                    Files.deleteIfExists(mergedTemp)
                } else {
                    Files.move(mergedTemp, destination, StandardCopyOption.ATOMIC_MOVE)
                    wroteNewFile = true
                }
            } else {
                Files.deleteIfExists(mergedTemp)
            }
            finalPhysicalPath = destination

            objectMetaDataMapper.deleteByBucketAndKey(upload.bucketName, upload.objectKey)
            objectMetaDataMapper.insert(
                ObjectMetaData(
                    bucketName = upload.bucketName,
                    objectKey = upload.objectKey,
                    physicalPath = destination.toString(),
                    fileHash = mergedHash,
                    mimeType = resolveContentType(upload.contentType, destination),
                    size = size,
                    createdAt = LocalDateTime.now(),
                ),
            )

            multipartUploadMapper.deleteByUploadId(upload.uploadId)

            cleanupDirectory(uploadDir)
            cleanupIfUnreferenced(previousMeta)
            return upload.objectKey
        } catch (ex: BusinessException) {
            Files.deleteIfExists(mergedTemp)
            throw ex
        } catch (ex: Exception) {
            Files.deleteIfExists(mergedTemp)
            if (wroteNewFile && finalPhysicalPath != null && objectMetaDataMapper.countByFileHash(hashFromPath(finalPhysicalPath)) == 0L) {
                Files.deleteIfExists(finalPhysicalPath)
            }
            throw BusinessException(ErrorCode.STORAGE_IO_ERROR, "分片合并失败: ${ex.message}")
        }
        } finally {
            completionLock.unlock()
            if (!completionLock.hasQueuedThreads()) {
                uploadCompletionLocks.remove(uploadId, completionLock)
            }
        }
    }

    override fun createWriteToken(bucketName: String, objectKey: String, expireSeconds: Long?): Pair<String, Long> {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        val ttl = (expireSeconds ?: storageProperties.writeTokenExpireSeconds)
            .coerceAtLeast(30)
            .coerceAtMost(7 * 24 * 3600)
        val expires = nowEpochSecond() + ttl
        val signature = signPayload("w:$safeBucket:$safeKey:$expires")
        return "$expires.$signature" to expires
    }

    override fun verifyWriteToken(bucketName: String, objectKey: String, token: String) {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        val parts = token.split('.')
        if (parts.size != 2) {
            throw BusinessException(ErrorCode.TOKEN_INVALID, "写令牌格式非法")
        }
        val expires = parts[0].toLongOrNull() ?: throw BusinessException(ErrorCode.TOKEN_INVALID, "写令牌无效")
        if (expires < nowEpochSecond()) {
            throw BusinessException(ErrorCode.TOKEN_EXPIRED, "写令牌已过期")
        }
        val expected = signPayload("w:$safeBucket:$safeKey:$expires")
        if (!constantTimeEquals(expected, parts[1])) {
            throw BusinessException(ErrorCode.TOKEN_INVALID, "写令牌签名无效")
        }
    }

    override fun createReadSignature(bucketName: String, objectKey: String, expireSeconds: Long?): Pair<String, Long> {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        val ttl = (expireSeconds ?: storageProperties.readSignExpireSeconds)
            .coerceAtLeast(30)
            .coerceAtMost(7 * 24 * 3600)
        val expires = nowEpochSecond() + ttl
        val sign = signPayload("r:$safeBucket:$safeKey:$expires")
        return sign to expires
    }

    override fun verifyReadSignature(bucketName: String, objectKey: String, expires: Long, sign: String) {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        if (expires < nowEpochSecond()) {
            throw BusinessException(ErrorCode.TOKEN_EXPIRED, "下载签名已过期")
        }
        val expected = signPayload("r:$safeBucket:$safeKey:$expires")
        if (!constantTimeEquals(expected, sign)) {
            throw BusinessException(ErrorCode.TOKEN_INVALID, "下载签名无效")
        }
    }

    private fun findUpload(uploadId: String, bucketName: String, objectKey: String): MultipartUpload {
        val upload = multipartUploadMapper.findByUploadId(uploadId) ?: throw BusinessException(ErrorCode.STORAGE_UPLOAD_NOT_FOUND)
        if (upload.bucketName != bucketName || upload.objectKey != objectKey) {
            throw BusinessException(ErrorCode.STORAGE_UPLOAD_NOT_FOUND)
        }
        if (upload.expiresAt.isBefore(LocalDateTime.now())) {
            throw BusinessException(ErrorCode.STORAGE_UPLOAD_NOT_FOUND, "上传任务已过期")
        }
        return upload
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

    private fun normalizeBucket(bucketName: String): String {
        val normalized = bucketName.trim().lowercase()
        if (normalized != "public" && normalized != "private") {
            throw BusinessException(ErrorCode.BAD_REQUEST, "bucket 仅支持 public/private")
        }
        return normalized
    }

    private fun normalizeObjectKey(objectKey: String): String {
        val normalized = objectKey.trim().trim('/')
        if (normalized.isBlank()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "对象 key 不能为空")
        }
        if (Regex("(?i)%2e|%2f|%5c").containsMatchIn(normalized)) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "对象 key 含有危险编码")
        }
        if (normalized.contains('\\')) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "对象 key 不允许包含反斜杠")
        }
        val segments = normalized.split('/')
        if (segments.any { it.isBlank() || it == "." || it == ".." }) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "对象 key 非法")
        }
        return normalized
    }

    private fun validateContiguousParts(partFiles: List<Path>) {
        val partNumbers = partFiles.map { parsePartNumber(it.fileName.toString()) }.sorted()
        if (partNumbers.first() != 1) {
            throw BusinessException(ErrorCode.STORAGE_MULTIPART_INCOMPLETE, "分片不完整，必须从 part 1 开始")
        }
        val hasGap = partNumbers.zipWithNext().any { (left, right) -> right != left + 1 }
        if (hasGap) {
            throw BusinessException(ErrorCode.STORAGE_MULTIPART_INCOMPLETE, "分片不完整，存在缺失分片")
        }
    }

    private fun parsePartNumber(fileName: String): Int {
        val number = fileName.removePrefix("part-").toIntOrNull()
            ?: throw BusinessException(ErrorCode.STORAGE_PART_INVALID, "分片文件名非法: $fileName")
        if (number <= 0) {
            throw BusinessException(ErrorCode.STORAGE_PART_INVALID, "分片编号无效: $fileName")
        }
        return number
    }

    private fun cleanupIfUnreferenced(previousMeta: ObjectMetaData?) {
        if (previousMeta == null) {
            return
        }
        if (objectMetaDataMapper.countByFileHash(previousMeta.fileHash) == 0L) {
            Files.deleteIfExists(Path.of(previousMeta.physicalPath))
        }
    }

    private fun resolveHashedPath(fileHash: String): Path {
        val level1 = fileHash.substring(0, 2)
        val level2 = fileHash.substring(2, 4)
        val path = basePath.resolve(level1).resolve(level2).resolve(fileHash)
        path.parent?.let { Files.createDirectories(it) }
        return path
    }

    private fun hashFromPath(path: Path): String = path.fileName.toString()

    private fun partFileName(partNumber: Int): String = "part-${partNumber.toString().padStart(6, '0')}"

    private fun resolveContentType(contentType: String?, path: Path): String {
        if (!contentType.isNullOrBlank()) {
            return contentType
        }
        return Files.probeContentType(path) ?: "application/octet-stream"
    }

    private fun signPayload(payload: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(storageProperties.tokenSecret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        return base64Url(mac.doFinal(payload.toByteArray(StandardCharsets.UTF_8)))
    }

    private fun constantTimeEquals(left: String, right: String): Boolean {
        val leftBytes = left.toByteArray(StandardCharsets.UTF_8)
        val rightBytes = right.toByteArray(StandardCharsets.UTF_8)
        return MessageDigest.isEqual(leftBytes, rightBytes)
    }

    private fun base64Url(bytes: ByteArray): String =
        java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private fun nowEpochSecond(): Long = LocalDateTime.now().toEpochSecond(ZoneOffset.UTC)

    private fun MessageDigest.toHexString(): String = digest().joinToString("") { "%02x".format(it) }
}
