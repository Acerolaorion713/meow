package com.meow.oss.controller

import com.meow.common.api.ApiResponse
import com.meow.common.exception.BusinessException
import com.meow.common.exception.ErrorCode
import com.meow.oss.dto.response.ObjectMetaResponse
import com.meow.oss.dto.response.StorageUploadResponse
import com.meow.oss.service.StorageService
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import java.io.InputStream
import java.nio.charset.StandardCharsets
import kotlin.math.min
import org.springframework.core.io.FileSystemResource
import org.springframework.core.io.Resource
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestMethod
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.servlet.HandlerMapping
import org.springframework.web.util.UriUtils
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody
import org.springframework.web.servlet.support.ServletUriComponentsBuilder
import org.springframework.util.AntPathMatcher

@Validated
@RestController
class StorageController(private val storageService: StorageService) {

    @PostMapping(value = ["/file/{bucket}/**"], params = ["tokenWrite"])
    fun createWriteTokenByObject(
        @PathVariable bucket: String,
        @RequestParam(value = "expireSeconds", required = false) expireSeconds: Long?,
        request: HttpServletRequest,
    ): ApiResponse<WriteTokenResponse> {
        val key = extractObjectKey(request)
        val (token, expires) = storageService.createWriteToken(bucket, key, expireSeconds)
        return ApiResponse.success(WriteTokenResponse(token = token, expires = expires))
    }

    @PostMapping(value = ["/file/{bucket}/**"], params = ["signRead"])
    fun createReadSignByObject(
        @PathVariable bucket: String,
        @RequestParam(value = "expireSeconds", required = false) expireSeconds: Long?,
        request: HttpServletRequest,
    ): ApiResponse<ReadSignResponse> {
        val key = extractObjectKey(request)
        val (sign, expires) = storageService.createReadSignature(bucket, key, expireSeconds)
        val url = buildSignedReadUrl(bucket, key, expires, sign)
        return ApiResponse.success(ReadSignResponse(sign = sign, expires = expires, url = url))
    }

    @PostMapping("/api/storage/token/write")
    fun createWriteToken(@Valid @RequestBody request: WriteTokenRequest): ApiResponse<WriteTokenResponse> {
        val (token, expires) = storageService.createWriteToken(request.bucket, request.key, request.expireSeconds)
        return ApiResponse.success(WriteTokenResponse(token = token, expires = expires))
    }

    @PostMapping("/api/storage/sign/read")
    fun createReadSign(@Valid @RequestBody request: ReadSignRequest): ApiResponse<ReadSignResponse> {
        val (sign, expires) = storageService.createReadSignature(request.bucket, request.key, request.expireSeconds)
        val url = buildSignedReadUrl(request.bucket, request.key, expires, sign)
        return ApiResponse.success(ReadSignResponse(sign = sign, expires = expires, url = url))
    }

    @PutMapping("/file/{bucket}/**")
    fun putObject(
        @PathVariable bucket: String,
        @RequestPart("file", required = false) file: MultipartFile?,
        @RequestHeader(value = WRITE_TOKEN_HEADER, required = false) writeToken: String?,
        request: HttpServletRequest,
    ): ApiResponse<StorageUploadResponse> {
        val key = extractObjectKey(request)
        requireWriteToken(bucket, key, writeToken)

        val (stream, contentType, size) = resolveUploadInput(file, request)
        stream.use {
            storageService.putObject(bucket, key, it, contentType, size)
        }
        return ApiResponse.success(StorageUploadResponse(key = key, url = buildObjectUrl(bucket, key)))
    }

    @PostMapping(value = ["/file/{bucket}/**"], params = ["uploads"])
    fun initiateMultipartUpload(
        @PathVariable bucket: String,
        @RequestParam(value = "contentType", required = false) contentType: String?,
        @RequestHeader(value = WRITE_TOKEN_HEADER, required = false) writeToken: String?,
        request: HttpServletRequest,
    ): ApiResponse<Map<String, String>> {
        val key = extractObjectKey(request)
        requireWriteToken(bucket, key, writeToken)
        val uploadId = storageService.initiateMultipartUpload(bucket, key, contentType)
        return ApiResponse.success(mapOf("uploadId" to uploadId, "bucket" to bucket, "key" to key))
    }

    @PutMapping(value = ["/file/{bucket}/**"], params = ["uploadId", "partNumber"])
    fun uploadPart(
        @PathVariable bucket: String,
        @RequestParam uploadId: String,
        @RequestParam partNumber: Int,
        @RequestPart("file", required = false) file: MultipartFile?,
        @RequestHeader(value = WRITE_TOKEN_HEADER, required = false) writeToken: String?,
        request: HttpServletRequest,
    ): ApiResponse<Void> {
        val key = extractObjectKey(request)
        requireWriteToken(bucket, key, writeToken)
        val partInputStream = file?.inputStream ?: request.inputStream
        partInputStream.use {
            storageService.uploadPart(bucket, key, uploadId, partNumber, it)
        }
        return ApiResponse.success("分片上传成功")
    }

    @PostMapping(value = ["/file/{bucket}/**"], params = ["uploadId", "complete"])
    fun completeMultipartUpload(
        @PathVariable bucket: String,
        @RequestParam uploadId: String,
        @RequestHeader(value = WRITE_TOKEN_HEADER, required = false) writeToken: String?,
        request: HttpServletRequest,
    ): ApiResponse<StorageUploadResponse> {
        val key = extractObjectKey(request)
        requireWriteToken(bucket, key, writeToken)
        storageService.completeMultipartUpload(bucket, key, uploadId)
        return ApiResponse.success(StorageUploadResponse(key = key, url = buildObjectUrl(bucket, key)))
    }

    @GetMapping("/file/{bucket}/**")
    fun getObject(
        @PathVariable bucket: String,
        @RequestHeader(value = HttpHeaders.RANGE, required = false) rangeHeader: String?,
        @RequestParam(value = "expires", required = false) expires: Long?,
        @RequestParam(value = "sign", required = false) sign: String?,
        request: HttpServletRequest,
    ): ResponseEntity<StreamingResponseBody> {
        val key = extractObjectKey(request)
        ensureReadAccess(bucket, key, expires, sign)

        val meta = storageService.getObjectMeta(bucket, key)
        val path = storageService.getObjectPath(bucket, key)
        val resource: Resource = FileSystemResource(path)
        if (!resource.exists()) {
            throw BusinessException(ErrorCode.STORAGE_OBJECT_NOT_FOUND)
        }

        val mediaType = parseMediaType(meta.mimeType)
        val acceptRanges = HttpHeaders().apply {
            add(HttpHeaders.ACCEPT_RANGES, "bytes")
        }

        if (rangeHeader.isNullOrBlank()) {
            val body = StreamingResponseBody { output ->
                resource.inputStream.use { input -> input.copyTo(output) }
            }
            return ResponseEntity.ok()
                .headers(acceptRanges)
                .contentType(mediaType)
                .contentLength(meta.size)
                .body(body)
        }

        val httpRange = try {
            org.springframework.http.HttpRange.parseRanges(rangeHeader).firstOrNull()
        } catch (_: Exception) {
            null
        } ?: return ResponseEntity.status(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE).headers(acceptRanges).build()

        val start = httpRange.getRangeStart(meta.size)
        val end = httpRange.getRangeEnd(meta.size)
        if (start >= meta.size || end >= meta.size || start > end) {
            return ResponseEntity.status(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE).headers(acceptRanges).build()
        }

        val contentLength = end - start + 1
        val body = StreamingResponseBody { output ->
            resource.inputStream.use { input ->
                input.skipNBytes(start)
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var remaining = contentLength
                while (remaining > 0) {
                    val read = input.read(buffer, 0, min(buffer.size.toLong(), remaining).toInt())
                    if (read == -1) {
                        break
                    }
                    output.write(buffer, 0, read)
                    remaining -= read.toLong()
                }
            }
        }

        return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
            .headers(acceptRanges)
            .header(HttpHeaders.CONTENT_RANGE, "bytes $start-$end/${meta.size}")
            .contentType(mediaType)
            .contentLength(contentLength)
            .body(body)
    }

    @RequestMapping(value = ["/file/{bucket}/**"], method = [RequestMethod.HEAD])
    fun headObject(
        @PathVariable bucket: String,
        @RequestParam(value = "expires", required = false) expires: Long?,
        @RequestParam(value = "sign", required = false) sign: String?,
        request: HttpServletRequest,
    ): ResponseEntity<Void> {
        val key = extractObjectKey(request)
        ensureReadAccess(bucket, key, expires, sign)

        val meta = storageService.getObjectMeta(bucket, key)
        return ResponseEntity.ok()
            .header("X-Object-Key", key)
            .header("X-Object-Bucket", bucket)
            .header("X-Object-Hash", meta.fileHash)
            .header("X-Object-Created-At", meta.createdAt.toString())
            .contentType(parseMediaType(meta.mimeType))
            .contentLength(meta.size)
            .build()
    }

    @GetMapping(value = ["/file/{bucket}/**"], params = ["meta"])
    fun getObjectMeta(
        @PathVariable bucket: String,
        @RequestParam(value = "expires", required = false) expires: Long?,
        @RequestParam(value = "sign", required = false) sign: String?,
        request: HttpServletRequest,
    ): ApiResponse<ObjectMetaResponse> {
        val key = extractObjectKey(request)
        ensureReadAccess(bucket, key, expires, sign)
        val meta = storageService.getObjectMeta(bucket, key)
        return ApiResponse.success(
            ObjectMetaResponse(
                key = key,
                size = meta.size,
                mimeType = meta.mimeType,
                fileHash = meta.fileHash,
                createdAt = meta.createdAt,
                url = buildObjectUrl(bucket, key),
            ),
        )
    }

    @DeleteMapping("/file/{bucket}/**")
    fun deleteObject(
        @PathVariable bucket: String,
        @RequestHeader(value = WRITE_TOKEN_HEADER, required = false) writeToken: String?,
        request: HttpServletRequest,
    ): ApiResponse<Void> {
        val key = extractObjectKey(request)
        requireWriteToken(bucket, key, writeToken)
        storageService.deleteObject(bucket, key)
        return ApiResponse.success("删除成功")
    }

    private fun ensureReadAccess(bucket: String, key: String, expires: Long?, sign: String?) {
        if (bucket.lowercase() == "public") {
            return
        }
        if (expires == null || sign.isNullOrBlank()) {
            throw BusinessException(ErrorCode.UNAUTHORIZED, "private 对象必须提供签名")
        }
        storageService.verifyReadSignature(bucket, key, expires, sign)
    }

    private fun requireWriteToken(bucket: String, key: String, writeToken: String?) {
        if (writeToken.isNullOrBlank()) {
            throw BusinessException(ErrorCode.UNAUTHORIZED, "写操作缺少写令牌")
        }
        storageService.verifyWriteToken(bucket, key, writeToken)
    }

    private fun resolveUploadInput(file: MultipartFile?, request: HttpServletRequest): UploadInput {
        if (file != null) {
            return UploadInput(file.inputStream, file.contentType, file.size)
        }

        return UploadInput(
            inputStream = request.inputStream,
            contentType = request.contentType,
            size = request.contentLengthLong,
        )
    }

    private fun extractObjectKey(request: HttpServletRequest): String {
        val pathWithinMapping = request.getAttribute(HandlerMapping.PATH_WITHIN_HANDLER_MAPPING_ATTRIBUTE) as? String
            ?: throw BusinessException(ErrorCode.BAD_REQUEST, "无法解析对象路径")
        val bestMatchPattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE) as? String
            ?: throw BusinessException(ErrorCode.BAD_REQUEST, "无法解析对象路径")
        val key = AntPathMatcher().extractPathWithinPattern(bestMatchPattern, pathWithinMapping)
        val decodedKey = try {
            UriUtils.decode(key, StandardCharsets.UTF_8)
        } catch (_: IllegalArgumentException) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "对象 key 编码非法")
        }
        if (decodedKey.isBlank()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "对象 key 不能为空")
        }
        return decodedKey
    }

    private fun buildObjectUrl(bucket: String, key: String): String {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/file/{bucket}/{key}")
            .buildAndExpand(bucket, key)
            .toUriString()
    }

    private fun buildSignedReadUrl(bucket: String, key: String, expires: Long, sign: String): String {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/file/{bucket}/{key}")
            .queryParam("expires", expires)
            .queryParam("sign", sign)
            .buildAndExpand(bucket, key)
            .toUriString()
    }

    private fun parseMediaType(contentType: String?): MediaType {
        if (contentType.isNullOrBlank()) {
            return MediaType.APPLICATION_OCTET_STREAM
        }
        return try {
            MediaType.parseMediaType(contentType)
        } catch (_: Exception) {
            MediaType.APPLICATION_OCTET_STREAM
        }
    }

    private data class UploadInput(
        val inputStream: InputStream,
        val contentType: String?,
        val size: Long,
    )

    data class WriteTokenRequest(
        @field:NotBlank(message = "bucket 不能为空")
        val bucket: String,
        @field:NotBlank(message = "key 不能为空")
        val key: String,
        @field:Min(value = 30, message = "expireSeconds 不能小于 30 秒")
        val expireSeconds: Long? = null,
    )

    data class WriteTokenResponse(
        val token: String,
        val expires: Long,
    )

    data class ReadSignRequest(
        @field:NotBlank(message = "bucket 不能为空")
        val bucket: String,
        @field:NotBlank(message = "key 不能为空")
        val key: String,
        @field:Min(value = 30, message = "expireSeconds 不能小于 30 秒")
        val expireSeconds: Long? = null,
    )

    data class ReadSignResponse(
        val sign: String,
        val expires: Long,
        val url: String,
    )

    companion object {
        private const val WRITE_TOKEN_HEADER = "X-Write-Token"
    }
}
