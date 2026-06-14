package com.meow.resource.service

import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.SecurityUtil
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.service.CredentialService
import com.meow.gateway.DataGateway
import com.meow.gateway.query.FindUploadSessionQuery
import com.meow.gateway.query.FindUploadTutorialQuery
import com.meow.gateway.query.FindUploadVideoQuery
import com.meow.gateway.query.FindUserByIdQuery
import com.meow.gateway.query.FindResourceByIdQuery
import com.meow.gateway.query.ResourceSnapshot
import com.meow.gateway.query.UploadSessionSnapshot
import com.meow.gateway.query.findTutorialForUpload
import com.meow.gateway.query.findUploadSession
import com.meow.gateway.query.findVideoForUpload
import com.meow.gateway.query.findUserById
import com.meow.gateway.query.findResourceById
import com.meow.gateway.transaction.CancelUploadSessionCommand
import com.meow.gateway.transaction.CancelUploadSessionResult
import com.meow.gateway.transaction.CompleteUploadSessionCommand
import com.meow.gateway.transaction.CompleteUploadSessionResult
import com.meow.gateway.transaction.CreateAvatarUploadSessionCommand
import com.meow.gateway.transaction.CreateProfileBackgroundUploadSessionCommand
import com.meow.gateway.transaction.CreateSourceVideoUploadSessionCommand
import com.meow.gateway.transaction.CreateSubtitleUploadSessionCommand
import com.meow.gateway.transaction.CreateTutorialAssetUploadSessionCommand
import com.meow.gateway.transaction.CreateUploadSessionResult
import com.meow.gateway.transaction.DeleteResourceCommand
import com.meow.gateway.transaction.DeleteResourceResult
import com.meow.gateway.transaction.cancelUploadSession
import com.meow.gateway.transaction.completeUploadSession
import com.meow.gateway.transaction.createAvatarUploadSession
import com.meow.gateway.transaction.createProfileBackgroundUploadSession
import com.meow.gateway.transaction.createSourceVideoUploadSession
import com.meow.gateway.transaction.createSubtitleUploadSession
import com.meow.gateway.transaction.createTutorialAssetUploadSession
import com.meow.gateway.transaction.deleteResource
import com.meow.resource.dto.CreateUploadSessionRequest
import com.meow.resource.dto.CompleteUploadSessionRequest
import com.meow.resource.dto.ResourceAccessUrlResponse
import com.meow.resource.dto.ResourceMetadataResponse
import com.meow.resource.dto.StorageObjectHead
import com.meow.resource.dto.UploadSessionResponse
import com.meow.oss.security.PrivateReadUrlSigner
import com.meow.security.CurrentUserStatusGuard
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
    private val storageObjectClient: StorageObjectClient,
    private val privateReadUrlSigner: PrivateReadUrlSigner,
    private val currentUserStatusGuard: CurrentUserStatusGuard,
) {
    fun createUploadSession(request: CreateUploadSessionRequest): UploadSessionResponse {
        currentUserStatusGuard.requireCurrentActiveUser()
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
                requireParam(request.resourceType == "VIDEO" && request.ownerType in setOf("TUTORIAL", "VIDEO"))
                val (tutorialId, videoId) = if (request.ownerType == "VIDEO") {
                    val video = dataGateway.query.findVideoForUpload(FindUploadVideoQuery(request.ownerId))
                        ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "owner not found")
                    requireTutorialUploadAccess(video.tutorialId, userId, isAdmin)
                    video.tutorialId to request.ownerId
                } else {
                    requireTutorialUploadAccess(request.ownerId, userId, isAdmin)
                    request.ownerId to null
                }
                dataGateway.transaction.createSourceVideoUploadSession(
                    CreateSourceVideoUploadSessionCommand(
                        uploadSessionId = uploadSessionId,
                        tutorialId = tutorialId,
                        videoId = videoId,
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
                    ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "owner not found")
                requireTutorialUploadAccess(video.tutorialId, userId, isAdmin)
                val language = metadata["language"]?.takeIf { LANGUAGE_REGEX.matches(it) }
                    ?: throw BusinessException(ApiErrorCodes.PARAM_INVALID, "metadata.language is invalid")
                val format = (metadata["format"] ?: ext).lowercase()
                requireParam(format == "vtt")
                requireParam(ext == "vtt")
                request.contentType?.let { requireParam(it in VTT_CONTENT_TYPES) }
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
            PURPOSE_TUTORIAL_SOURCE -> {
                requireParam(request.resourceType == "TUTORIAL_SOURCE" && request.ownerType == "TUTORIAL")
                requireTutorialUploadAccess(request.ownerId, userId, isAdmin)
                requireParam(ext in setOf("md", "markdown", "txt", "meow"))
                request.contentType?.let { requireParam(it in SOURCE_CONTENT_TYPES) }
                val uploadUrl = "/file/private/tutorials/${request.ownerId}/source/${safeFileName(request.fileName)}"
                dataGateway.transaction.createTutorialAssetUploadSession(
                    CreateTutorialAssetUploadSessionCommand(
                        uploadSessionId = uploadSessionId,
                        tutorialId = request.ownerId,
                        userId = userId,
                        purpose = PURPOSE_TUTORIAL_SOURCE,
                        resourceType = "TUTORIAL_SOURCE",
                        visibility = "PRIVATE",
                        uploadUrl = uploadUrl,
                        fileName = request.fileName,
                        contentType = request.contentType,
                        sizeBytes = request.sizeBytes,
                        sha256 = request.sha256,
                        writeTokenExpiresAt = tokenExpiresAt,
                        expiresAt = expiresAt,
                    )
                )
            }
            PURPOSE_COVER -> {
                requireParam(request.resourceType == "IMAGE" && request.ownerType == "TUTORIAL")
                requireTutorialUploadAccess(request.ownerId, userId, isAdmin)
                requireParam(ext in IMAGE_EXTENSIONS)
                val uploadUrl = "/file/public/tutorials/${request.ownerId}/cover.$ext"
                dataGateway.transaction.createTutorialAssetUploadSession(
                    CreateTutorialAssetUploadSessionCommand(
                        uploadSessionId = uploadSessionId,
                        tutorialId = request.ownerId,
                        userId = userId,
                        purpose = PURPOSE_COVER,
                        resourceType = "IMAGE",
                        visibility = "PUBLIC",
                        uploadUrl = uploadUrl,
                        fileName = request.fileName,
                        contentType = request.contentType,
                        sizeBytes = request.sizeBytes,
                        sha256 = request.sha256,
                        writeTokenExpiresAt = tokenExpiresAt,
                        expiresAt = expiresAt,
                    )
                )
            }
            PURPOSE_AVATAR -> {
                requireParam(request.resourceType == "AVATAR" && request.ownerType == "USER")
                if (!isAdmin && request.ownerId != userId) throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
                dataGateway.query.findUserById(FindUserByIdQuery(request.ownerId))
                    ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "owner not found")
                requireParam(ext in IMAGE_EXTENSIONS)
                val uploadUrl = "/file/public/avatars/${request.ownerId}/avatar.$ext"
                dataGateway.transaction.createAvatarUploadSession(
                    CreateAvatarUploadSessionCommand(
                        uploadSessionId = uploadSessionId,
                        userId = userId,
                        ownerUserId = request.ownerId,
                        uploadUrl = uploadUrl,
                        fileName = request.fileName,
                        contentType = request.contentType,
                        sizeBytes = request.sizeBytes,
                        sha256 = request.sha256,
                        writeTokenExpiresAt = tokenExpiresAt,
                        expiresAt = expiresAt,
                    )
                )
            }
            PURPOSE_PROFILE_BACKGROUND -> {
                requireParam(request.resourceType == "IMAGE" && request.ownerType == "USER")
                if (request.ownerId != userId) throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
                dataGateway.query.findUserById(FindUserByIdQuery(request.ownerId))
                    ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "owner not found")
                val ext = profileBackgroundExt(request.contentType)
                request.sizeBytes?.let { requireParam(it <= MAX_PROFILE_BACKGROUND_BYTES) }
                val uploadUrl = "/file/public/users/$userId/background.$ext"
                dataGateway.transaction.createProfileBackgroundUploadSession(
                    CreateProfileBackgroundUploadSessionCommand(
                        uploadSessionId = uploadSessionId,
                        userId = userId,
                        ownerUserId = request.ownerId,
                        uploadUrl = uploadUrl,
                        fileName = request.fileName,
                        contentType = request.contentType,
                        sizeBytes = request.sizeBytes,
                        sha256 = request.sha256,
                        writeTokenExpiresAt = tokenExpiresAt,
                        expiresAt = expiresAt,
                    )
                )
            }
            else -> throw BusinessException(ApiErrorCodes.PARAM_INVALID, "unsupported upload purpose")
        }
        val created = when (result) {
            is CreateUploadSessionResult.Created -> result.session
            CreateUploadSessionResult.TutorialNotFound,
            CreateUploadSessionResult.VideoNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "owner not found")
            CreateUploadSessionResult.StatusInvalid -> throw BusinessException(ApiErrorCodes.STATUS_INVALID, "tutorial is not editable")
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
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "owner not found")
        if (!isAdmin && tutorial.authorUserId != userId) {
            throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
        }
    }

    fun getUploadSession(uploadSessionId: String): UploadSessionResponse =
        requireOwnedSession(uploadSessionId).toResponse()

    fun completeUploadSession(uploadSessionId: String, request: CompleteUploadSessionRequest? = null): UploadSessionResponse {
        currentUserStatusGuard.requireCurrentActiveUser()
        val session = requireOwnedSession(uploadSessionId)
        if (session.status != "CREATED") throw BusinessException(ApiErrorCodes.UPLOAD_SESSION_INVALID, "upload session is not completable")
        if (session.expiresAt.isBefore(OffsetDateTime.now())) throw BusinessException(ApiErrorCodes.UPLOAD_SESSION_EXPIRED, "upload session expired")
        val head = storageHeadClient.head(session.url) ?: throw BusinessException(ApiErrorCodes.UPLOAD_VERIFY_FAILED, "uploaded object not found")
        request?.sizeBytes?.let { if (it != head.sizeBytes) throw BusinessException(ApiErrorCodes.PARAM_INVALID, "sizeBytes does not match uploaded object") }
        request?.sha256?.let { expected ->
            if (!head.sha256.equals(expected, ignoreCase = true)) throw BusinessException(ApiErrorCodes.PARAM_INVALID, "sha256 does not match uploaded object")
        }
        verifyHead(session, head)
        if (session.purpose == PURPOSE_SUBTITLE) {
            val text = storageObjectClient.readText(session.url, MAX_VTT_BYTES)
            if (!text.trimStart().startsWith("WEBVTT")) {
                throw BusinessException(ApiErrorCodes.UPLOAD_VERIFY_FAILED, "invalid VTT subtitle")
            }
        }
        when (val result = dataGateway.transaction.completeUploadSession(
            CompleteUploadSessionCommand(
                uploadSessionId = uploadSessionId,
                sizeBytes = head.sizeBytes,
                sha256 = head.sha256,
                contentType = head.contentType,
            )
        )) {
            CompleteUploadSessionResult.Completed -> Unit
            CompleteUploadSessionResult.NotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "upload session not found")
            CompleteUploadSessionResult.InvalidState -> throw BusinessException(ApiErrorCodes.UPLOAD_SESSION_INVALID, "upload session is not completable")
            CompleteUploadSessionResult.InvalidPurpose -> throw BusinessException(ApiErrorCodes.PARAM_INVALID, "invalid upload session purpose")
            CompleteUploadSessionResult.StatusInvalid -> throw BusinessException(ApiErrorCodes.STATUS_INVALID, "tutorial is not editable")
        }
        val completed = requireOwnedSession(uploadSessionId)
        return completed.toResponse()
    }

    fun cancelUploadSession(uploadSessionId: String): UploadSessionResponse {
        requireOwnedSession(uploadSessionId)
        when (val result = dataGateway.transaction.cancelUploadSession(CancelUploadSessionCommand(uploadSessionId))) {
            CancelUploadSessionResult.Canceled -> Unit
            CancelUploadSessionResult.NotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "upload session not found")
            CancelUploadSessionResult.InvalidState -> throw BusinessException(ApiErrorCodes.UPLOAD_SESSION_INVALID, "upload session cannot be canceled")
        }
        return requireOwnedSession(uploadSessionId).toResponse()
    }

    fun getResource(resourceId: Long): ResourceMetadataResponse {
        val resource = requireVisibleResource(resourceId, requireReady = false)
        return resource.toMetadataResponse()
    }

    fun createAccessUrl(resourceId: Long): ResourceAccessUrlResponse {
        val resource = requireVisibleResource(resourceId, requireReady = true)
        if (resource.visibility == "PUBLIC") {
            return ResourceAccessUrlResponse(resource.id, resource.url, null)
        }
        val (bucket, key) = parseFileUrl(resource.url)
        val (signature, expiresAt) = privateReadUrlSigner.createSignature(bucket, key, null)
        return ResourceAccessUrlResponse(
            resourceId = resource.id,
            url = "${resource.url}?expires=$expiresAt&sign=$signature",
            expiresAt = OffsetDateTime.ofInstant(Instant.ofEpochSecond(expiresAt), ZoneOffset.UTC).toString(),
        )
    }

    fun deleteResource(resourceId: Long) {
        val resource = requireVisibleResource(resourceId, requireReady = false)
        if (resource.status == "PROCESSING") {
            throw BusinessException(ApiErrorCodes.RESOURCE_PROCESSING, "resource is processing")
        }
        if (resource.status == "READY" && resource.ownerType in setOf("USER", "TUTORIAL", "VIDEO")) {
            throw BusinessException(ApiErrorCodes.STATUS_INVALID, "ready resource is still bound to business data")
        }
        requireResourceOwner(resource)
        when (dataGateway.transaction.deleteResource(DeleteResourceCommand(resourceId))) {
            DeleteResourceResult.Deleted -> Unit
            DeleteResourceResult.NotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "resource not found")
        }
    }

    private fun requireOwnedSession(uploadSessionId: String): UploadSessionSnapshot {
        val session = dataGateway.query.findUploadSession(FindUploadSessionQuery(uploadSessionId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "upload session not found")
        val current = SecurityUtil.getCurrentLoginUser()
        val isAdmin = current.authorities.any { it.authority == "ROLE_ADMIN" }
        if (!isAdmin && session.userId != current.userId) {
            throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
        }
        return session
    }

    private fun requireVisibleResource(resourceId: Long, requireReady: Boolean): ResourceSnapshot {
        val resource = dataGateway.query.findResourceById(FindResourceByIdQuery(resourceId))
            ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "resource not found")
        if (requireReady && resource.status != "READY") {
            throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "resource not ready")
        }
        if (resource.visibility == "PUBLIC") {
            return resource
        }
        requireResourceOwner(resource)
        return resource
    }

    private fun requireResourceOwner(resource: ResourceSnapshot) {
        val current = SecurityUtil.getCurrentLoginUser()
        val isAdmin = current.authorities.any { it.authority == "ROLE_ADMIN" }
        if (isAdmin || resource.createdBy == current.userId) {
            return
        }
        when (resource.ownerType) {
            "USER" -> if (resource.ownerId == current.userId) return
            "TUTORIAL" -> {
                val tutorial = dataGateway.query.findTutorialForUpload(FindUploadTutorialQuery(resource.ownerId))
                    ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "owner not found")
                if (tutorial.authorUserId == current.userId) return
            }
            "VIDEO" -> {
                val video = dataGateway.query.findVideoForUpload(FindUploadVideoQuery(resource.ownerId))
                    ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "owner not found")
                val tutorial = dataGateway.query.findTutorialForUpload(FindUploadTutorialQuery(video.tutorialId))
                    ?: throw BusinessException(ApiErrorCodes.NOT_FOUND, "owner not found")
                if (tutorial.authorUserId == current.userId) return
            }
        }
        throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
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

    private fun ResourceSnapshot.toMetadataResponse() = ResourceMetadataResponse(
        id = id,
        url = url,
        resourceType = resourceType,
        ownerType = ownerType,
        ownerId = ownerId,
        status = status,
        contentType = contentType,
        sizeBytes = sizeBytes,
        sha256 = sha256,
        createdAt = createdAt?.toString(),
        updatedAt = updatedAt?.toString(),
    )

    private fun verifyHead(session: UploadSessionSnapshot, head: StorageObjectHead) {
        session.sizeBytes?.let { if (it != head.sizeBytes) throw BusinessException(ApiErrorCodes.RESOURCE_SIZE_MISMATCH, "size mismatch") }
        session.sha256?.let { expected ->
            if (!head.sha256.equals(expected, ignoreCase = true)) throw BusinessException(ApiErrorCodes.RESOURCE_SHA256_MISMATCH, "sha256 mismatch")
        }
        session.contentType?.let { expected ->
            if (head.contentType != null && head.contentType != expected) throw BusinessException(ApiErrorCodes.UPLOAD_VERIFY_FAILED, "content type mismatch")
        }
    }

    private fun safeExt(fileName: String): String {
        val ext = fileName.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        if (!EXT_REGEX.matches(ext)) throw BusinessException(ApiErrorCodes.PARAM_INVALID, "file extension is invalid")
        return ext
    }

    private fun safeFileName(fileName: String): String {
        val normalized = fileName.substringAfterLast('/').substringAfterLast('\\')
        if (normalized.isBlank() || normalized.contains("..")) throw BusinessException(ApiErrorCodes.PARAM_INVALID, "file name is invalid")
        return normalized
    }

    private fun profileBackgroundExt(contentType: String?): String =
        when (contentType?.substringBefore(';')?.trim()?.lowercase()) {
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> throw BusinessException(ApiErrorCodes.PARAM_INVALID, "profile background contentType is invalid")
        }

    private fun parseFileUrl(url: String): Pair<String, String> {
        val rest = url.removePrefix("/file/")
        return rest.substringBefore('/') to rest.substringAfter('/')
    }

    private fun requireParam(value: Boolean) {
        if (!value) throw BusinessException(ApiErrorCodes.PARAM_INVALID, "invalid upload request")
    }

    private companion object {
        const val PURPOSE_SOURCE_VIDEO = "upload_source_video"
        const val PURPOSE_SUBTITLE = "upload_subtitle"
        const val PURPOSE_TUTORIAL_SOURCE = "upload_tutorial_source"
        const val PURPOSE_COVER = "upload_cover"
        const val PURPOSE_AVATAR = "upload_avatar"
        const val PURPOSE_PROFILE_BACKGROUND = "upload_profile_background"
        const val MAX_VTT_BYTES = 1024 * 1024L
        const val MAX_PROFILE_BACKGROUND_BYTES = 5 * 1024 * 1024L
        val LANGUAGE_REGEX = Regex("[a-zA-Z0-9_-]+")
        val EXT_REGEX = Regex("[a-z0-9]{1,12}")
        val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif")
        val VTT_CONTENT_TYPES = setOf("text/vtt", "text/x-vtt")
        val SOURCE_CONTENT_TYPES = setOf("text/markdown", "text/plain", "application/octet-stream", "application/x-meow")
    }
}
