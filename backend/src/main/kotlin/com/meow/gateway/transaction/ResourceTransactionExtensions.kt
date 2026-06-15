package com.meow.gateway.transaction

import java.time.OffsetDateTime

data class CreateSourceVideoUploadSessionCommand(
    val uploadSessionId: String,
    val tutorialId: Long,
    val videoId: Long? = null,
    val userId: Long,
    val fileName: String?,
    val contentType: String?,
    val sizeBytes: Long?,
    val sha256: String?,
    val extension: String,
    val writeTokenExpiresAt: OffsetDateTime,
    val expiresAt: OffsetDateTime,
)

data class CreateSubtitleUploadSessionCommand(
    val uploadSessionId: String,
    val videoId: Long,
    val userId: Long,
    val language: String,
    val label: String?,
    val fileName: String?,
    val contentType: String?,
    val sizeBytes: Long?,
    val sha256: String?,
    val uploadUrl: String,
    val writeTokenExpiresAt: OffsetDateTime,
    val expiresAt: OffsetDateTime,
)

data class CreateTutorialAssetUploadSessionCommand(
    val uploadSessionId: String,
    val tutorialId: Long,
    val userId: Long,
    val purpose: String,
    val resourceType: String,
    val visibility: String,
    val uploadUrl: String,
    val fileName: String?,
    val contentType: String?,
    val sizeBytes: Long?,
    val sha256: String?,
    val writeTokenExpiresAt: OffsetDateTime,
    val expiresAt: OffsetDateTime,
)

data class CreateAvatarUploadSessionCommand(
    val uploadSessionId: String,
    val userId: Long,
    val ownerUserId: Long,
    val uploadUrl: String,
    val fileName: String?,
    val contentType: String?,
    val sizeBytes: Long?,
    val sha256: String?,
    val writeTokenExpiresAt: OffsetDateTime,
    val expiresAt: OffsetDateTime,
)

data class CreateProfileBackgroundUploadSessionCommand(
    val uploadSessionId: String,
    val userId: Long,
    val ownerUserId: Long,
    val uploadUrl: String,
    val fileName: String?,
    val contentType: String?,
    val sizeBytes: Long?,
    val sha256: String?,
    val writeTokenExpiresAt: OffsetDateTime,
    val expiresAt: OffsetDateTime,
)

data class UploadSessionCreatedResult(
    val uploadSessionId: String,
    val resourceId: Long,
    val ownerType: String,
    val ownerId: Long,
    val uploadUrl: String,
)

sealed interface CreateUploadSessionResult {
    data class Created(val session: UploadSessionCreatedResult) : CreateUploadSessionResult
    data object TutorialNotFound : CreateUploadSessionResult
    data object VideoNotFound : CreateUploadSessionResult
    data object StatusInvalid : CreateUploadSessionResult
}

data class CompleteUploadSessionCommand(
    val uploadSessionId: String,
    val sizeBytes: Long,
    val sha256: String?,
    val contentType: String?,
)

sealed interface CompleteUploadSessionResult {
    data object Completed : CompleteUploadSessionResult
    data object NotFound : CompleteUploadSessionResult
    data object InvalidState : CompleteUploadSessionResult
    data object InvalidPurpose : CompleteUploadSessionResult
    data object StatusInvalid : CompleteUploadSessionResult
}

data class CancelUploadSessionCommand(val uploadSessionId: String)

sealed interface CancelUploadSessionResult {
    data object Canceled : CancelUploadSessionResult
    data object NotFound : CancelUploadSessionResult
    data object InvalidState : CancelUploadSessionResult
}

data class DeleteResourceCommand(val resourceId: Long)

sealed interface DeleteResourceResult {
    data object Deleted : DeleteResourceResult
    data object NotFound : DeleteResourceResult
}

data class CreateCommentCommand(
    val tutorialId: Long,
    val authorUserId: Long,
    val parentId: Long?,
    val content: String,
)

sealed interface CreateCommentResult {
    data class Created(val comment: com.meow.content.entity.Comments) : CreateCommentResult
    data object ParentInvalid : CreateCommentResult
}

data class DeleteCommentCommand(
    val tutorialId: Long,
    val commentId: Long,
    val actorUserId: Long,
    val actorIsAdmin: Boolean,
)

sealed interface DeleteCommentResult {
    data class Deleted(val deletedCount: Long) : DeleteCommentResult
    data object NotFound : DeleteCommentResult
    data object Forbidden : DeleteCommentResult
}

data class ApproveTutorialReviewCommand(
    val tutorialId: Long,
    val actorUserId: Long,
    val actorIsAdmin: Boolean,
)

sealed interface ApproveTutorialReviewResult {
    data class Approved(val reviewRecordId: Long, val videoId: Long, val videoStatus: String) : ApproveTutorialReviewResult
    data object TutorialNotFound : ApproveTutorialReviewResult
    data object Forbidden : ApproveTutorialReviewResult
    data object PrimaryVideoNotFound : ApproveTutorialReviewResult
    data object InvalidVideoState : ApproveTutorialReviewResult
    data object PlaybackNotReady : ApproveTutorialReviewResult
    data object DurationNotReady : ApproveTutorialReviewResult
    data object SourceNotReady : ApproveTutorialReviewResult
    data object SubtitleInvalid : ApproveTutorialReviewResult
    data object InvalidReviewState : ApproveTutorialReviewResult
}

fun DataTransaction.createSourceVideoUploadSession(command: CreateSourceVideoUploadSessionCommand): CreateUploadSessionResult =
    resourceTxExecutor.createSourceVideoUploadSession(command)

fun DataTransaction.createSubtitleUploadSession(command: CreateSubtitleUploadSessionCommand): CreateUploadSessionResult =
    resourceTxExecutor.createSubtitleUploadSession(command)

fun DataTransaction.createTutorialAssetUploadSession(command: CreateTutorialAssetUploadSessionCommand): CreateUploadSessionResult =
    resourceTxExecutor.createTutorialAssetUploadSession(command)

fun DataTransaction.createAvatarUploadSession(command: CreateAvatarUploadSessionCommand): CreateUploadSessionResult =
    resourceTxExecutor.createAvatarUploadSession(command)

fun DataTransaction.createProfileBackgroundUploadSession(command: CreateProfileBackgroundUploadSessionCommand): CreateUploadSessionResult =
    resourceTxExecutor.createProfileBackgroundUploadSession(command)

fun DataTransaction.completeUploadSession(command: CompleteUploadSessionCommand): CompleteUploadSessionResult =
    resourceTxExecutor.completeUploadSession(command)

fun DataTransaction.cancelUploadSession(command: CancelUploadSessionCommand): CancelUploadSessionResult =
    resourceTxExecutor.cancelUploadSession(command)

fun DataTransaction.deleteResource(command: DeleteResourceCommand): DeleteResourceResult =
    resourceTxExecutor.deleteResource(command)

fun DataTransaction.createComment(command: CreateCommentCommand): CreateCommentResult =
    resourceTxExecutor.createComment(command)

fun DataTransaction.deleteComment(command: DeleteCommentCommand): DeleteCommentResult =
    resourceTxExecutor.deleteComment(command)

fun DataTransaction.approveTutorialReview(command: ApproveTutorialReviewCommand): ApproveTutorialReviewResult =
    resourceTxExecutor.approveTutorialReview(command)
