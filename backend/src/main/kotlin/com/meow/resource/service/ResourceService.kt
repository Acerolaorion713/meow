package com.meow.resource.service

import com.meow.common.exception.BusinessException
import com.meow.common.util.SecurityUtil
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.service.CredentialService
import com.meow.gateway.DataGateway
import com.meow.gateway.query.FindUploadSessionQuery
import com.meow.gateway.query.FindUploadTutorialQuery
import com.meow.gateway.query.FindUploadVideoQuery
import com.meow.gateway.query.UploadSessionSnapshot
import com.meow.gateway.query.findTutorialForUpload
import com.meow.gateway.query.findUploadSession
import com.meow.gateway.query.findVideoForUpload
import com.meow.gateway.transaction.CancelUploadSessionCommand
import com.meow.gateway.transaction.CancelUploadSessionResult
import com.meow.gateway.transaction.CompleteUploadSessionCommand
import com.meow.gateway.transaction.CompleteUploadSessionResult
import com.meow.gateway.transaction.CreateSourceVideoUploadSessionCommand
import com.meow.gateway.transaction.CreateSubtitleUploadSessionCommand
import com.meow.gateway.transaction.CreateUploadSessionResult
import com.meow.gateway.transaction.cancelUploadSession
import com.meow.gateway.transaction.completeUploadSession
import com.meow.gateway.transaction.createSourceVideoUploadSession
import com.meow.gateway.transaction.createSubtitleUploadSession
import com.meow.resource.dto.CreateUploadSessionRequest
import com.meow.resource.dto.StorageObjectHead
import com.meow.resource.dto.UploadSessionResponse
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID
import org.springframework.stereotype.Service

@Service
class ResourceService(
    private val dataGateway: DataGateway,
    private val credentialService: CredentialService,
    private val storageHeadClient: StorageHeadClient,
) {
    fun createUploadSession(request: CreateUploadSessionRequest): UploadSessionResponse {
        val current = SecurityUtil.getCurrentLoginUser()
        val userId = current.userId
        val isAdmin = current.authorities.any { it.authority == "ROLE_ADMIN" }
        val uploadSessionId = UUID.randomUUID().toString().replace("-", "")
        val ext = safeExt(request.fileName)
        val metadata = request.metadata.orEmpty()
        val now = OffsetDateTime.now()
        val expiresAt = now.plusHours(1)
        val tokenExpiresAt = now.plusMinutes(15)
        val result = when (request.purpose) {
            PURPOSE_SOURCE_VIDEO -> {
                requireParam(request.resourceType == "VIDEO" && request.ownerType == "TUTORIAL")
                requireTutorialUploadAccess(request.ownerId, userId, isAdmin)
                dataGateway.transaction.createSourceVideoUploadSession(
                    CreateSourceVideoUploadSessionCommand(
                        uploadSessionId = uploadSessionId,
                        tutorialId = request.ownerId,
                        userId = userId,
                        fileName = request.fileName,
                        contentType = request.contentType,
                        sizeBytes = request.sizeBytes,
                        sha256 = request.sha256,
                        extension = ext,
                        writeTokenExpiresAt = tokenExpiresAt,
                        expiresAt = expiresAt,
                    )
                )
            }
            PURPOSE_SUBTITLE -> {
                requireParam(request.resourceType == "SUBTITLE" && request.ownerType == "VIDEO")
                val video = dataGateway.query.findVideoForUpload(FindUploadVideoQuery(request.ownerId))
                    ?: throw BusinessException(40400, "owner not found")
                requireTutorialUploadAccess(video.tutorialId, userId, isAdmin)
                val language = metadata["language"]?.takeIf { LANGUAGE_REGEX.matches(it) }
                    ?: throw BusinessException(40002, "metadata.language is invalid")
                val format = (metadata["format"] ?: ext).lowercase()
                requireParam(format in setOf("srt", "vtt"))
                val uploadUrl = "/file/private/videos/${request.ownerId}/raw/subtitles/$language.$format"
                dataGateway.transaction.createSubtitleUploadSession(
                    CreateSubtitleUploadSessionCommand(
                        uploadSessionId = uploadSessionId,
                        videoId = request.ownerId,
                        userId = userId,
                        language = language,
                        label = metadata["label"],
                        fileName = request.fileName,
                        contentType = request.contentType,
                        sizeBytes = request.sizeBytes,
                        sha256 = request.sha256,
                        uploadUrl = uploadUrl,
                        writeTokenExpiresAt = tokenExpiresAt,
                        expiresAt = expiresAt,
                    )
                )
            }
            else -> throw BusinessException(40002, "unsupported upload purpose")
        }
        val created = when (result) {
            is CreateUploadSessionResult.Created -> result.session
            CreateUploadSessionResult.TutorialNotFound,
            CreateUploadSessionResult.VideoNotFound -> throw BusinessException(40400, "owner not found")
        }
        val (bucket, key) = parseFileUrl(created.uploadUrl)
        val credential = credentialService.issueResourceCredential(
            IssueResourceCredentialRequest(
                action = "oss:PutObject",
                bucket = bucket,
                key = key,
                subject = userId.toString(),
                purpose = request.purpose,
                expireSeconds = tokenExpiresAt.toEpochSecond() - Instant.now().epochSecond,
            )
        )
        return UploadSessionResponse(
            uploadSessionId = uploadSessionId,
            resourceId = created.resourceId,
            resourceType = request.resourceType,
            ownerType = created.ownerType,
            ownerId = created.ownerId,
            purpose = request.purpose,
            url = created.uploadUrl,
            writeToken = credential.token,
            fileName = request.fileName,
            contentType = request.contentType,
            sizeBytes = request.sizeBytes,
            sha256 = request.sha256,
            status = "CREATED",
            writeTokenExpiresAt = OffsetDateTime.ofInstant(Instant.ofEpochSecond(credential.expiresAtEpochSecond), ZoneOffset.UTC),
            expiresAt = expiresAt,
        )
    }

    private fun requireTutorialUploadAccess(tutorialId: Long, userId: Long, isAdmin: Boolean) {
        val tutorial = dataGateway.query.findTutorialForUpload(FindUploadTutorialQuery(tutorialId))
            ?: throw BusinessException(40400, "owner not found")
        if (!isAdmin && tutorial.authorUserId != userId) {
            throw BusinessException(40300, "forbidden")
        }
    }

    fun getUploadSession(uploadSessionId: String): UploadSessionResponse =
        requireOwnedSession(uploadSessionId).toResponse()

    fun completeUploadSession(uploadSessionId: String): UploadSessionResponse {
        val session = requireOwnedSession(uploadSessionId)
        if (session.status != "CREATED") throw BusinessException(40931, "upload session is not completable")
        if (session.expiresAt.isBefore(OffsetDateTime.now())) throw BusinessException(40930, "upload session expired")
        val head = storageHeadClient.head(session.url) ?: throw BusinessException(40932, "uploaded object not found")
        verifyHead(session, head)
        when (val result = dataGateway.transaction.completeUploadSession(
            CompleteUploadSessionCommand(
                uploadSessionId = uploadSessionId,
                sizeBytes = head.sizeBytes,
                sha256 = head.sha256,
                contentType = head.contentType,
            )
        )) {
            CompleteUploadSessionResult.Completed -> Unit
            CompleteUploadSessionResult.NotFound -> throw BusinessException(40400, "upload session not found")
            CompleteUploadSessionResult.InvalidState -> throw BusinessException(40931, "upload session is not completable")
            CompleteUploadSessionResult.InvalidPurpose -> throw BusinessException(40002, "invalid upload session purpose")
        }
        return requireOwnedSession(uploadSessionId).toResponse()
    }

    fun cancelUploadSession(uploadSessionId: String): UploadSessionResponse {
        requireOwnedSession(uploadSessionId)
        when (val result = dataGateway.transaction.cancelUploadSession(CancelUploadSessionCommand(uploadSessionId))) {
            CancelUploadSessionResult.Canceled -> Unit
            CancelUploadSessionResult.NotFound -> throw BusinessException(40400, "upload session not found")
            CancelUploadSessionResult.InvalidState -> throw BusinessException(40931, "upload session cannot be canceled")
        }
        return requireOwnedSession(uploadSessionId).toResponse()
    }

    private fun requireOwnedSession(uploadSessionId: String): UploadSessionSnapshot {
        val session = dataGateway.query.findUploadSession(FindUploadSessionQuery(uploadSessionId))
            ?: throw BusinessException(40400, "upload session not found")
        val current = SecurityUtil.getCurrentLoginUser()
        val isAdmin = current.authorities.any { it.authority == "ROLE_ADMIN" }
        if (!isAdmin && session.userId != current.userId) {
            throw BusinessException(40300, "forbidden")
        }
        return session
    }

    private fun UploadSessionSnapshot.toResponse() = UploadSessionResponse(
        uploadSessionId = uploadSessionId,
        resourceId = resourceId,
        resourceType = resourceType,
        ownerType = ownerType,
        ownerId = ownerId,
        purpose = purpose,
        url = url,
        fileName = fileName,
        contentType = contentType,
        sizeBytes = sizeBytes,
        sha256 = sha256,
        status = status,
        writeTokenExpiresAt = writeTokenExpiresAt,
        expiresAt = expiresAt,
        completedAt = completedAt,
        canceledAt = canceledAt,
    )

    private fun verifyHead(session: UploadSessionSnapshot, head: StorageObjectHead) {
        session.sizeBytes?.let { if (it != head.sizeBytes) throw BusinessException(40934, "size mismatch") }
        session.sha256?.let { expected ->
            if (!head.sha256.equals(expected, ignoreCase = true)) throw BusinessException(40935, "sha256 mismatch")
        }
        session.contentType?.let { expected ->
            if (head.contentType != null && head.contentType != expected) throw BusinessException(40932, "content type mismatch")
        }
    }

    private fun safeExt(fileName: String): String {
        val ext = fileName.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        if (!EXT_REGEX.matches(ext)) throw BusinessException(40002, "file extension is invalid")
        return ext
    }

    private fun parseFileUrl(url: String): Pair<String, String> {
        val rest = url.removePrefix("/file/")
        return rest.substringBefore('/') to rest.substringAfter('/')
    }

    private fun requireParam(value: Boolean) {
        if (!value) throw BusinessException(40002, "invalid upload request")
    }

    private companion object {
        const val PURPOSE_SOURCE_VIDEO = "upload_source_video"
        const val PURPOSE_SUBTITLE = "upload_subtitle"
        val LANGUAGE_REGEX = Regex("[a-zA-Z0-9_-]+")
        val EXT_REGEX = Regex("[a-z0-9]{1,12}")
    }
}
