package com.meow.oss.service.impl

import com.meow.common.exception.BusinessException
import com.meow.common.exception.ErrorCode
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.service.CredentialService
import com.meow.oss.config.StorageProperties
import com.meow.oss.dto.response.MultipartUploadPartItem
import com.meow.oss.dto.response.MultipartUploadPartsResponse
import com.meow.oss.dto.response.StorageGcResponse
import com.meow.oss.entity.MultipartUpload
import com.meow.oss.entity.MultipartUploadPart
import com.meow.oss.entity.ObjectMetaData
import com.meow.oss.entity.ObjectPart
import com.meow.oss.mapper.MultipartUploadMapper
import com.meow.oss.mapper.MultipartUploadPartMapper
import com.meow.oss.mapper.ObjectMetaDataMapper
import com.meow.oss.mapper.ObjectPartMapper
import com.meow.oss.security.OssWriteTokenVerifier
import com.meow.oss.service.StorageService
import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.security.DigestInputStream
import java.time.Instant
import java.time.LocalDateTime
import java.util.Comparator
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@Service
class LocalStorageServiceImpl(
    private val storageProperties: StorageProperties,
    private val objectMetaDataMapper: ObjectMetaDataMapper,
    private val multipartUploadMapper: MultipartUploadMapper,
    private val multipartUploadPartMapper: MultipartUploadPartMapper,
    private val objectPartMapper: ObjectPartMapper,
    private val objectMapper: ObjectMapper,
    private val credentialService: CredentialService,
    private val writeTokenVerifier: OssWriteTokenVerifier,
) : StorageService {

    private val basePath: Path = Path.of(storageProperties.basePath).toAbsolutePath().normalize()
    private val tempPath: Path = Path.of(storageProperties.tempPath).toAbsolutePath().normalize()
    private val partsPath: Path = basePath.resolve("parts").toAbsolutePath().normalize()
    private val manifestPath: Path = basePath.resolve("manifest").toAbsolutePath().normalize()
    private val uploadCompletionLocks = ConcurrentHashMap<String, ReentrantLock>()

    init {
        Files.createDirectories(basePath)
        Files.createDirectories(tempPath)
        Files.createDirectories(partsPath)
        Files.createDirectories(manifestPath)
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
        objectMetaDataMapper.lockObjectKey(safeBucket, safeKey)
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

            val existingMeta = objectMetaDataMapper.findAnyByFileHashAndStorageType(hash, STORAGE_TYPE_FILE)
            val existingPhysicalPath = existingMeta?.physicalPath?.let { Path.of(it) }?.takeIf { Files.exists(it) }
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

            objectMetaDataMapper.upsert(
                ObjectMetaData(
                    bucketName = safeBucket,
                    objectKey = safeKey,
                    physicalPath = destination.toString(),
                    fileHash = hash,
                    storageType = STORAGE_TYPE_FILE,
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

    override fun getObjectMeta(bucketName: String, objectKey: String): ObjectMetaData {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        return objectMetaDataMapper.findByBucketAndKey(safeBucket, safeKey)
            ?: throw BusinessException(ErrorCode.STORAGE_OBJECT_NOT_FOUND)
    }

    override fun writeObjectRange(bucketName: String, objectKey: String, start: Long, end: Long, outputStream: OutputStream) {
        val meta = getObjectMeta(bucketName, objectKey)
        when (meta.storageType) {
            STORAGE_TYPE_FILE -> {
                val path = Path.of(meta.physicalPath)
                if (!Files.exists(path)) {
                    throw BusinessException(ErrorCode.STORAGE_OBJECT_NOT_FOUND)
                }
                Files.newInputStream(path).use { input ->
                    copyRange(input, outputStream, start, end)
                }
            }
            STORAGE_TYPE_MANIFEST -> {
                val parts = resolveManifestParts(meta)
                streamParts(parts, start, end, outputStream)
            }
            else -> throw BusinessException(ErrorCode.STORAGE_IO_ERROR, "未知存储类型")
        }
    }

    @Transactional(transactionManager = "storageTransactionManager")
    override fun deleteObject(bucketName: String, objectKey: String) {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        objectMetaDataMapper.lockObjectKey(safeBucket, safeKey)
        val metadata = objectMetaDataMapper.findByBucketAndKey(safeBucket, safeKey)
            ?: throw BusinessException(ErrorCode.STORAGE_OBJECT_NOT_FOUND)
        try {
            objectMetaDataMapper.deleteByBucketAndKey(safeBucket, safeKey)
            if (objectMetaDataMapper.countByFileHash(metadata.fileHash) == 0L) {
                when (metadata.storageType) {
                    STORAGE_TYPE_FILE -> {
                        Files.deleteIfExists(Path.of(metadata.physicalPath))
                    }
                    STORAGE_TYPE_MANIFEST -> {
                        Files.deleteIfExists(Path.of(metadata.physicalPath))
                        val parts = objectPartMapper.findByFileHash(metadata.fileHash)
                        objectPartMapper.deleteByFileHash(metadata.fileHash)
                        cleanupObjectPartsIfUnreferenced(parts)
                    }
                }
            }
        } catch (ex: Exception) {
            throw BusinessException(ErrorCode.STORAGE_IO_ERROR, "文件删除失败: ${ex.message}")
        }
    }

    override fun initiateMultipartUpload(
        bucketName: String,
        objectKey: String,
        contentType: String?,
        totalSize: Long,
        fileHash: String,
    ): String {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        if (totalSize < 0) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "文件总大小不能为负数")
        }
        val normalizedHash = normalizeSha256(fileHash)
        val partSize = storageProperties.multipartPartSize
        val totalParts = calculateTotalParts(totalSize, partSize)
        if (totalParts > storageProperties.multipartMaxPartCount) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "分片数量超过最大限制: ${storageProperties.multipartMaxPartCount}")
        }
        val uploadId = UUID.randomUUID().toString()
        val upload = MultipartUpload(
            uploadId = uploadId,
            bucketName = safeBucket,
            objectKey = safeKey,
            contentType = contentType,
            fileHash = normalizedHash,
            totalSize = totalSize,
            totalParts = totalParts,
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

        if (partNumber <= 0 || partNumber > storageProperties.multipartMaxPartCount) {
            throw BusinessException(ErrorCode.STORAGE_PART_INVALID)
        }
        if (upload.totalParts <= 0) {
            throw BusinessException(ErrorCode.STORAGE_UPLOAD_NOT_FOUND, "上传任务未初始化完整")
        }
        if (partNumber > upload.totalParts) {
            throw BusinessException(ErrorCode.STORAGE_PART_INVALID, "分片编号超过声明的分片总数")
        }

        val uploadDir = tempPath.resolve(uploadId)
        if (!Files.isDirectory(uploadDir)) {
            throw BusinessException(ErrorCode.STORAGE_UPLOAD_NOT_FOUND)
        }

        val tempFile = Files.createTempFile(tempPath, "chunk-", ".tmp")
        val digest = MessageDigest.getInstance("SHA-256")
        var size = 0L
        try {
            Files.newOutputStream(tempFile).use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val read = inputStream.read(buffer)
                    if (read == -1) {
                        break
                    }
                    digest.update(buffer, 0, read)
                    output.write(buffer, 0, read)
                    size += read.toLong()
                }
            }

            val minPartSize = storageProperties.multipartMinPartSize
            if (partNumber < upload.totalParts && size < minPartSize) {
                Files.deleteIfExists(tempFile)
                throw BusinessException(
                    ErrorCode.STORAGE_PART_TOO_SMALL,
                    "分片大小未达到最小阈值(${minPartSize} bytes)",
                )
            }

            val partHash = digest.toHexString()
            val partPath = resolvePartPath(partHash)
            if (Files.exists(partPath)) {
                Files.deleteIfExists(tempFile)
            } else {
                Files.createDirectories(partPath.parent)
                Files.move(tempFile, partPath, StandardCopyOption.ATOMIC_MOVE)
            }

            val previousPart = multipartUploadPartMapper.findByUploadIdAndPartNumber(uploadId, partNumber)
            if (previousPart != null) {
                multipartUploadPartMapper.deleteByUploadIdAndPartNumber(uploadId, partNumber)
            }
            multipartUploadPartMapper.insert(
                MultipartUploadPart(
                    uploadId = uploadId,
                    partNumber = partNumber,
                    partHash = partHash,
                    size = size,
                    createdAt = LocalDateTime.now(),
                ),
            )

            if (previousPart != null && previousPart.partHash != partHash) {
                cleanupPartIfUnreferenced(previousPart.partHash)
            }
        } catch (ex: BusinessException) {
            Files.deleteIfExists(tempFile)
            throw ex
        } catch (ex: Exception) {
            Files.deleteIfExists(tempFile)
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
        objectMetaDataMapper.lockObjectKey(safeBucket, safeKey)
        val previousMeta = objectMetaDataMapper.findByBucketAndKey(safeBucket, safeKey)

        val uploadDir = tempPath.resolve(uploadId)
        if (!Files.isDirectory(uploadDir)) {
            throw BusinessException(ErrorCode.STORAGE_UPLOAD_NOT_FOUND)
        }

        val partRecords = multipartUploadPartMapper.findByUploadId(uploadId).sortedBy { it.partNumber }
        if (partRecords.isEmpty()) {
            throw BusinessException(ErrorCode.STORAGE_MULTIPART_INCOMPLETE)
        }
        if (upload.totalParts <= 0 || upload.fileHash.isNullOrBlank()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "上传任务缺少完整校验信息")
        }
        validateContiguousParts(partRecords.map { it.partNumber }, upload.totalParts)
        if (partRecords.size != upload.totalParts) {
            throw BusinessException(ErrorCode.STORAGE_MULTIPART_INCOMPLETE, "分片数量与声明不一致")
        }
        val minPartSize = storageProperties.multipartMinPartSize
        for (i in 0 until partRecords.size - 1) {
            val part = partRecords[i]
            if (part.size < minPartSize) {
                throw BusinessException(
                    ErrorCode.STORAGE_PART_TOO_SMALL,
                    "分片大小未达到最小阈值(${minPartSize} bytes): part-${part.partNumber}",
                )
            }
        }
        val digest = MessageDigest.getInstance("SHA-256")
        var totalBytes = 0L
        try {
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            for (part in partRecords) {
                val partPath = resolvePartPath(part.partHash)
                if (!Files.exists(partPath)) {
                    throw BusinessException(
                        ErrorCode.STORAGE_MULTIPART_INCOMPLETE,
                        "分片缺失: part-${part.partNumber}",
                    )
                }

                val partDigest = MessageDigest.getInstance("SHA-256")
                Files.newInputStream(partPath).use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) {
                            break
                        }
                        partDigest.update(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        totalBytes += read.toLong()
                    }
                }

                val actualHash = partDigest.toHexString()
                if (actualHash != part.partHash) {
                    throw BusinessException(
                        ErrorCode.STORAGE_MULTIPART_INCOMPLETE,
                        "分片校验失败: part-${part.partNumber}",
                    )
                }
            }

            if (upload.totalSize != totalBytes) {
                throw BusinessException(ErrorCode.STORAGE_SIZE_MISMATCH, "文件总大小与声明不符")
            }
            val mergedHash = digest.toHexString()
            if (!constantTimeEquals(mergedHash, upload.fileHash!!.lowercase())) {
                throw BusinessException(ErrorCode.STORAGE_HASH_MISMATCH, "文件哈希校验失败")
            }

            val manifest = Manifest(
                fileHash = mergedHash,
                totalSize = totalBytes,
                partSize = storageProperties.multipartPartSize,
                parts = partRecords.map { ManifestPart(it.partNumber, it.partHash, it.size) },
            )

            val existingManifest = objectMetaDataMapper.findAnyByFileHashAndStorageType(mergedHash, STORAGE_TYPE_MANIFEST)
            val destination = existingManifest?.physicalPath?.let { Path.of(it) } ?: resolveManifestPath(mergedHash)

            if (existingManifest == null || !Files.exists(destination)) {
                val tempManifest = Files.createTempFile(tempPath, "manifest-", ".json")
                objectMapper.writeValue(tempManifest.toFile(), manifest)
                Files.createDirectories(destination.parent)
                moveAtomicallyOrReplace(tempManifest, destination)
            }

            objectMetaDataMapper.upsert(
                ObjectMetaData(
                    bucketName = upload.bucketName,
                    objectKey = upload.objectKey,
                    physicalPath = destination.toString(),
                    fileHash = mergedHash,
                    storageType = STORAGE_TYPE_MANIFEST,
                    mimeType = resolveManifestContentType(upload.contentType),
                    size = totalBytes,
                    createdAt = LocalDateTime.now(),
                ),
            )

            if (objectPartMapper.countByFileHash(mergedHash) == 0L) {
                partRecords.forEach { part ->
                    objectPartMapper.insert(
                        ObjectPart(
                            fileHash = mergedHash,
                            partNumber = part.partNumber,
                            partHash = part.partHash,
                            size = part.size,
                            createdAt = LocalDateTime.now(),
                        ),
                    )
                }
            }

            multipartUploadPartMapper.deleteByUploadId(upload.uploadId)
            multipartUploadMapper.deleteByUploadId(upload.uploadId)

            cleanupDirectory(uploadDir)
            cleanupIfUnreferenced(previousMeta)
            return upload.objectKey
        } catch (ex: BusinessException) {
            throw ex
        } catch (ex: Exception) {
            throw BusinessException(ErrorCode.STORAGE_IO_ERROR, "分片合并失败: ${ex.message}")
        }
        } finally {
            completionLock.unlock()
            if (!completionLock.hasQueuedThreads()) {
                uploadCompletionLocks.remove(uploadId, completionLock)
            }
        }
    }

    override fun getMultipartUploadParts(
        bucketName: String,
        objectKey: String,
        uploadId: String,
        includePartHash: Boolean,
    ): MultipartUploadPartsResponse {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        val upload = findUpload(uploadId, safeBucket, safeKey)
        val parts = multipartUploadPartMapper.findByUploadId(uploadId)
        val uploadedSize = parts.sumOf { it.size }
        val items = parts.map {
            MultipartUploadPartItem(
                partNumber = it.partNumber,
                size = it.size,
                partHash = if (includePartHash) it.partHash else null,
            )
        }
        return MultipartUploadPartsResponse(
            uploadId = upload.uploadId,
            bucket = upload.bucketName,
            key = upload.objectKey,
            totalParts = upload.totalParts,
            totalSize = upload.totalSize,
            uploadedParts = parts.size,
            uploadedSize = uploadedSize,
            parts = items,
        )
    }

    @Transactional(transactionManager = "storageTransactionManager")
    override fun runGarbageCollector(): StorageGcResponse {
        val now = LocalDateTime.now()
        val expiredUploads = multipartUploadMapper.findExpiredBefore(now)
        val partHashes = mutableSetOf<String>()
        var deletedPartFiles = 0
        var deletedManifestFiles = 0
        var deletedObjectPartRows = 0

        expiredUploads.forEach { upload ->
            val parts = multipartUploadPartMapper.findByUploadId(upload.uploadId)
            partHashes += parts.map { it.partHash }
            multipartUploadPartMapper.deleteByUploadId(upload.uploadId)
            multipartUploadMapper.deleteByUploadId(upload.uploadId)
            cleanupDirectory(tempPath.resolve(upload.uploadId))
        }

        if (Files.exists(manifestPath)) {
            Files.walk(manifestPath).use { stream ->
                stream.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".json") }
                    .forEach { file ->
                        val fileName = file.fileName.toString()
                        val fileHash = fileName.removeSuffix(".json")
                        if (fileHash.isBlank()) {
                            return@forEach
                        }
                        if (objectMetaDataMapper.countByFileHash(fileHash) == 0L) {
                            val objectParts = objectPartMapper.findByFileHash(fileHash)
                            if (objectParts.isNotEmpty()) {
                                objectPartMapper.deleteByFileHash(fileHash)
                                deletedObjectPartRows += objectParts.size
                                partHashes += objectParts.map { it.partHash }
                            }
                            Files.deleteIfExists(file)
                            deletedManifestFiles += 1
                        }
                    }
            }
        }

        partHashes.forEach { partHash ->
            if (multipartUploadPartMapper.countByPartHash(partHash) == 0L && objectPartMapper.countByPartHash(partHash) == 0L) {
                val deleted = Files.deleteIfExists(resolvePartPath(partHash))
                if (deleted) {
                    deletedPartFiles += 1
                }
            }
        }

        return StorageGcResponse(
            expiredUploads = expiredUploads.size,
            deletedPartFiles = deletedPartFiles,
            deletedManifestFiles = deletedManifestFiles,
            deletedObjectPartRows = deletedObjectPartRows,
        )
    }

    override fun createWriteToken(bucketName: String, objectKey: String, expireSeconds: Long?): Pair<String, Long> {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        val credential = credentialService.issueResourceCredential(
            IssueResourceCredentialRequest(
                action = "oss:PutObject",
                bucket = safeBucket,
                key = safeKey,
                subject = "oss-write-token",
                purpose = "storage_write",
                audience = "meow-oss",
                expireSeconds = expireSeconds ?: storageProperties.writeTokenExpireSeconds,
            )
        )
        return credential.token to credential.expiresAtEpochSecond
    }

    override fun verifyWriteToken(bucketName: String, objectKey: String, token: String) {
        val safeBucket = normalizeBucket(bucketName)
        val safeKey = normalizeObjectKey(objectKey)
        writeTokenVerifier.verifyToken(safeBucket, safeKey, token)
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
        if (!Files.exists(dir)) {
            return
        }
        Files.walk(dir).use { stream ->
            stream
                .sorted(Comparator.reverseOrder())
                .forEach { Files.deleteIfExists(it) }
        }
    }

    private fun normalizeSha256(hash: String): String {
        val normalized = hash.trim().lowercase()
        if (!normalized.matches(Regex("^[a-f0-9]{64}$"))) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "SHA-256 格式非法")
        }
        return normalized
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

    private fun validateContiguousParts(partNumbers: List<Int>, expectedTotalParts: Int) {
        if (partNumbers.isEmpty()) {
            throw BusinessException(ErrorCode.STORAGE_MULTIPART_INCOMPLETE)
        }
        val sorted = partNumbers.sorted()
        if (sorted.first() != 1) {
            throw BusinessException(ErrorCode.STORAGE_MULTIPART_INCOMPLETE, "分片不完整，必须从 part 1 开始")
        }
        val hasGap = sorted.zipWithNext().any { (left, right) -> right != left + 1 }
        if (hasGap) {
            throw BusinessException(ErrorCode.STORAGE_MULTIPART_INCOMPLETE, "分片不完整，存在缺失分片")
        }
        if (sorted.last() != expectedTotalParts) {
            throw BusinessException(ErrorCode.STORAGE_MULTIPART_INCOMPLETE, "分片不完整，末尾分片缺失")
        }
    }

    private fun cleanupIfUnreferenced(previousMeta: ObjectMetaData?) {
        if (previousMeta == null) {
            return
        }
        if (objectMetaDataMapper.countByFileHash(previousMeta.fileHash) == 0L) {
            when (previousMeta.storageType) {
                STORAGE_TYPE_FILE -> Files.deleteIfExists(Path.of(previousMeta.physicalPath))
                STORAGE_TYPE_MANIFEST -> {
                    Files.deleteIfExists(Path.of(previousMeta.physicalPath))
                    val parts = objectPartMapper.findByFileHash(previousMeta.fileHash)
                    objectPartMapper.deleteByFileHash(previousMeta.fileHash)
                    cleanupObjectPartsIfUnreferenced(parts)
                }
            }
        }
    }

    private fun resolveHashedPath(fileHash: String): Path {
        val level1 = fileHash.substring(0, 2)
        val level2 = fileHash.substring(2, 4)
        val path = basePath.resolve(level1).resolve(level2).resolve(fileHash)
        path.parent?.let { Files.createDirectories(it) }
        return path
    }

    private fun resolveManifestPath(fileHash: String): Path {
        val level1 = fileHash.substring(0, 2)
        val level2 = fileHash.substring(2, 4)
        val path = manifestPath.resolve(level1).resolve(level2).resolve("$fileHash.json")
        path.parent?.let { Files.createDirectories(it) }
        return path
    }

    private fun hashFromPath(path: Path): String = path.fileName.toString()

    private fun calculateTotalParts(totalSize: Long, partSize: Long): Int {
        if (partSize <= 0) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "分片大小配置非法")
        }
        if (totalSize == 0L) {
            return 1
        }
        val parts = ((totalSize + partSize - 1) / partSize).toInt()
        return parts.coerceAtLeast(1)
    }

    private fun resolvePartPath(partHash: String): Path {
        val level1 = partHash.substring(0, 2)
        val level2 = partHash.substring(2, 4)
        val path = partsPath.resolve(level1).resolve(level2).resolve(partHash)
        path.parent?.let { Files.createDirectories(it) }
        return path
    }

    private fun cleanupPartIfUnreferenced(partHash: String) {
        if (multipartUploadPartMapper.countByPartHash(partHash) == 0L && objectPartMapper.countByPartHash(partHash) == 0L) {
            Files.deleteIfExists(resolvePartPath(partHash))
        }
    }

    private fun cleanupObjectPartsIfUnreferenced(parts: List<ObjectPart>) {
        parts.map { it.partHash }.distinct().forEach { cleanupPartIfUnreferenced(it) }
    }

    private fun resolveManifestParts(meta: ObjectMetaData): List<ObjectPart> {
        val parts = objectPartMapper.findByFileHash(meta.fileHash)
        if (parts.isNotEmpty()) {
            return parts.sortedBy { it.partNumber }
        }

        val manifestFile = Path.of(meta.physicalPath)
        if (!Files.exists(manifestFile)) {
            throw BusinessException(ErrorCode.STORAGE_OBJECT_NOT_FOUND)
        }
        val manifest = objectMapper.readValue(manifestFile.toFile(), Manifest::class.java)
        return manifest.parts.sortedBy { it.partNumber }.map { ObjectPart(fileHash = manifest.fileHash, partNumber = it.partNumber, partHash = it.partHash, size = it.size) }
    }

    private fun streamParts(parts: List<ObjectPart>, start: Long, end: Long, outputStream: OutputStream) {
        var currentOffset = 0L
        for (part in parts) {
            val partStart = currentOffset
            val partEnd = currentOffset + part.size - 1
            if (end < partStart) {
                break
            }
            if (start > partEnd) {
                currentOffset += part.size
                continue
            }

            val readStart = maxOf(0L, start - partStart)
            val readEnd = minOf(part.size - 1, end - partStart)
            val partPath = resolvePartPath(part.partHash)
            if (!Files.exists(partPath)) {
                throw BusinessException(ErrorCode.STORAGE_MULTIPART_INCOMPLETE, "分片缺失: part-${part.partNumber}")
            }
            Files.newInputStream(partPath).use { input ->
                copyRange(input, outputStream, readStart, readEnd)
            }
            currentOffset += part.size
        }
    }

    private fun copyRange(input: InputStream, output: OutputStream, start: Long, end: Long) {
        if (end < start) {
            return
        }
        input.skipNBytes(start)
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var remaining = end - start + 1
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (read == -1) {
                break
            }
            output.write(buffer, 0, read)
            remaining -= read.toLong()
        }
    }

    private fun resolveContentType(contentType: String?, path: Path): String {
        if (!contentType.isNullOrBlank()) {
            return contentType
        }
        return Files.probeContentType(path) ?: "application/octet-stream"
    }

    private fun resolveManifestContentType(contentType: String?): String {
        if (!contentType.isNullOrBlank()) {
            return contentType
        }
        return "application/octet-stream"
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

    private fun nowEpochSecond(): Long = Instant.now().epochSecond

    private fun MessageDigest.toHexString(): String = digest().joinToString("") { "%02x".format(it) }

    private data class Manifest(
        val fileHash: String,
        val totalSize: Long,
        val partSize: Long,
        val parts: List<ManifestPart>,
    )

    private data class ManifestPart(
        val partNumber: Int,
        val partHash: String,
        val size: Long,
    )

    private companion object {
        private const val STORAGE_TYPE_FILE = "file"
        private const val STORAGE_TYPE_MANIFEST = "manifest"
    }
}

internal fun moveAtomicallyOrReplace(source: Path, target: Path) {
    try {
        Files.move(
            source,
            target,
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING,
        )
    } catch (_: AtomicMoveNotSupportedException) {
        Files.move(source, target, StandardCopyOption.REPLACE_EXISTING)
    }
}
