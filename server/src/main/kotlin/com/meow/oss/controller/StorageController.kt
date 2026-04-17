package com.meow.oss.controller

import com.meow.common.api.ApiResponse
import com.meow.common.exception.BusinessException
import com.meow.common.exception.ErrorCode
import com.meow.oss.dto.request.InitiateMultipartRequest
import com.meow.oss.dto.response.InitiateMultipartResponse
import com.meow.oss.dto.response.ObjectMetaResponse
import com.meow.oss.dto.response.StorageUploadResponse
import com.meow.oss.service.StorageService
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import java.io.InputStream
import org.springframework.core.io.FileSystemResource
import org.springframework.core.io.Resource
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.util.StringUtils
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
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody
import org.springframework.web.servlet.support.ServletUriComponentsBuilder
import kotlin.math.min

@Validated
@RestController
@RequestMapping("/api/storage")
class StorageController(private val storageService: StorageService) {

    @PostMapping("/objects")
    fun putObject(
        @RequestPart("file", required = false) file: MultipartFile?,
        @RequestParam("originalFilename", required = false) originalFilename: String?,
        request: HttpServletRequest,
    ): ApiResponse<StorageUploadResponse> {
        val (stream, filename, contentType, size) = resolveUploadInput(file, originalFilename, request)
        stream.use {
            val key = storageService.putObject(it, filename, contentType, size)
            return ApiResponse.success(StorageUploadResponse(key, buildObjectUrl(key)))
        }
    }

    @GetMapping("/objects/{key}")
    fun getObject(
        @PathVariable key: String,
        @RequestHeader(value = HttpHeaders.RANGE, required = false) rangeHeader: String?,
    ): ResponseEntity<StreamingResponseBody> {
        val meta = storageService.getObjectMeta(key)
        val path = storageService.getObjectPath(key)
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

    @DeleteMapping("/objects/{key}")
    fun deleteObject(@PathVariable key: String): ApiResponse<Void> {
        storageService.deleteObject(key)
        return ApiResponse.success("删除成功")
    }

    @GetMapping("/meta/{key}")
    fun getObjectMeta(@PathVariable key: String): ApiResponse<ObjectMetaResponse> {
        val meta = storageService.getObjectMeta(key)
        return ApiResponse.success(
            ObjectMetaResponse(
                key = key,
                size = meta.size,
                mimeType = meta.mimeType,
                fileHash = meta.fileHash,
                createdAt = meta.createdAt,
                url = buildObjectUrl(key),
            ),
        )
    }

    @RequestMapping(value = ["/meta/{key}"], method = [RequestMethod.HEAD])
    fun headObjectMeta(@PathVariable key: String): ResponseEntity<Void> {
        val meta = storageService.getObjectMeta(key)
        return ResponseEntity.ok()
            .header("X-Object-Key", key)
            .header("X-Object-Hash", meta.fileHash)
            .header("X-Object-Created-At", meta.createdAt.toString())
            .contentType(parseMediaType(meta.mimeType))
            .contentLength(meta.size)
            .build()
    }

    @PostMapping("/multipart")
    fun initiateMultipartUpload(
        @Valid @RequestBody request: InitiateMultipartRequest,
    ): ApiResponse<InitiateMultipartResponse> {
        val uploadId = storageService.initiateMultipartUpload(request.originalFilename, request.contentType)
        return ApiResponse.success(InitiateMultipartResponse(uploadId))
    }

    @PutMapping("/multipart/{uploadId}/part/{partNumber}")
    fun uploadPart(
        @PathVariable uploadId: String,
        @PathVariable partNumber: Int,
        @RequestPart("file", required = false) file: MultipartFile?,
        request: HttpServletRequest,
    ): ApiResponse<Void> {
        val partInputStream = file?.inputStream ?: request.inputStream
        partInputStream.use {
            storageService.uploadPart(uploadId, partNumber, it)
        }
        return ApiResponse.success("分片上传成功")
    }

    @PostMapping("/multipart/{uploadId}/complete")
    fun completeMultipartUpload(@PathVariable uploadId: String): ApiResponse<StorageUploadResponse> {
        val key = storageService.completeMultipartUpload(uploadId)
        return ApiResponse.success(StorageUploadResponse(key, buildObjectUrl(key)))
    }

    private fun resolveUploadInput(
        file: MultipartFile?,
        originalFilename: String?,
        request: HttpServletRequest,
    ): UploadInput {
        if (file != null) {
            val filename = StringUtils.hasText(file.originalFilename).let {
                if (it) file.originalFilename!! else "upload.bin"
            }
            return UploadInput(file.inputStream, filename, file.contentType, file.size)
        }

        if (!StringUtils.hasText(originalFilename)) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "raw bytes 上传必须提供 originalFilename")
        }

        return UploadInput(
            inputStream = request.inputStream,
            originalFilename = originalFilename!!,
            contentType = request.contentType,
            size = request.contentLengthLong,
        )
    }

    private fun buildObjectUrl(key: String): String {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/api/storage/objects/{key}")
            .buildAndExpand(key)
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
        val originalFilename: String,
        val contentType: String?,
        val size: Long,
    )
}
