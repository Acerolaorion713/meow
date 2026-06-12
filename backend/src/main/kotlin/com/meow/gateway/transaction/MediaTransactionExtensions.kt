package com.meow.gateway.transaction

data class CreateMediaPipelineCommand(
    val pipelineId: String,
    val tutorialId: Long,
    val videoId: Long,
    val sourceUrl: String,
    val outputPrefixUrl: String,
    val submittedBy: Long,
    val reviewRecordId: Long?,
)

sealed interface CreateMediaPipelineResult {
    data object Created : CreateMediaPipelineResult
    data object AlreadyExists : CreateMediaPipelineResult
    data object ActivePipelineExists : CreateMediaPipelineResult
    data object VideoNotFound : CreateMediaPipelineResult
    data object InvalidVideoState : CreateMediaPipelineResult
}

data class MarkMediaPipelineQueuedCommand(val pipelineId: String)
sealed interface MarkMediaPipelineQueuedResult {
    data object Succeeded : MarkMediaPipelineQueuedResult
    data object NotFound : MarkMediaPipelineQueuedResult
    data object InvalidState : MarkMediaPipelineQueuedResult
}

data class MarkMediaPipelineRunningCommand(val pipelineId: String)
sealed interface MarkMediaPipelineRunningResult {
    data object Succeeded : MarkMediaPipelineRunningResult
    data object NotFound : MarkMediaPipelineRunningResult
    data object InvalidState : MarkMediaPipelineRunningResult
}

data class MarkMediaPipelineSucceededCommand(val pipelineId: String)
sealed interface MarkMediaPipelineSucceededResult {
    data object Succeeded : MarkMediaPipelineSucceededResult
    data object NotFound : MarkMediaPipelineSucceededResult
    data object InvalidState : MarkMediaPipelineSucceededResult
}

data class MarkMediaPipelineFailedCommand(
    val pipelineId: String,
    val reason: String?,
)

sealed interface MarkMediaPipelineFailedResult {
    data object Succeeded : MarkMediaPipelineFailedResult
    data object NotFound : MarkMediaPipelineFailedResult
    data object InvalidState : MarkMediaPipelineFailedResult
}

data class MarkMediaPipelineCanceledCommand(
    val pipelineId: String,
    val reason: String?,
)

sealed interface MarkMediaPipelineCanceledResult {
    data object Succeeded : MarkMediaPipelineCanceledResult
    data object NotFound : MarkMediaPipelineCanceledResult
    data object InvalidState : MarkMediaPipelineCanceledResult
}

data class MarkVideoMediaProcessingCommand(
    val videoId: Long,
    val pipelineId: String,
    val languages: List<String>,
)

sealed interface MarkVideoMediaProcessingResult {
    data object Succeeded : MarkVideoMediaProcessingResult
    data object VideoNotFound : MarkVideoMediaProcessingResult
    data object InvalidVideoState : MarkVideoMediaProcessingResult
}

data class MarkMediaTracksProcessingCommand(
    val videoId: Long,
    val languages: List<String>,
)

sealed interface MarkMediaTracksProcessingResult {
    data object Succeeded : MarkMediaTracksProcessingResult
}

data class MarkVideoMediaReadyCommand(
    val videoId: Long,
    val playbackUrl: String,
    val posterUrl: String?,
    val durationMs: Long,
    val width: Int?,
    val height: Int?,
)

sealed interface MarkVideoMediaReadyResult {
    data object Succeeded : MarkVideoMediaReadyResult
    data object VideoNotFound : MarkVideoMediaReadyResult
    data object InvalidDuration : MarkVideoMediaReadyResult
}

data class MarkVideoMediaFailedCommand(
    val videoId: Long,
    val reason: String?,
)

sealed interface MarkVideoMediaFailedResult {
    data object Succeeded : MarkVideoMediaFailedResult
    data object VideoNotFound : MarkVideoMediaFailedResult
    data object InvalidVideoState : MarkVideoMediaFailedResult
}

data class MarkMediaTrackReadyCommand(
    val videoId: Long,
    val language: String,
    val vttUrl: String,
)

sealed interface MarkMediaTrackReadyResult {
    data object Succeeded : MarkMediaTrackReadyResult
    data object NotFoundOrInvalidState : MarkMediaTrackReadyResult
}

data class MarkVideoTracksFailedCommand(
    val videoId: Long,
    val reason: String?,
)

sealed interface MarkVideoTracksFailedResult {
    data object Succeeded : MarkVideoTracksFailedResult
}

data class CompleteMediaPipelineCommand(
    val pipelineId: String,
    val videoId: Long,
    val playbackUrl: String,
    val posterUrl: String?,
    val durationMs: Long,
    val width: Int?,
    val height: Int?,
    val tracks: List<CompleteMediaTrackOutput>,
    val outputResources: List<UpsertMediaOutputResourceCommand>,
)

data class CompleteMediaTrackOutput(
    val language: String,
    val vttUrl: String,
)

data class UpsertMediaOutputResourceCommand(
    val url: String,
    val resourceType: String,
    val ownerType: String = "VIDEO",
    val ownerId: Long,
    val visibility: String = "PUBLIC",
    val status: String = "READY",
    val contentType: String?,
    val createdBy: Long,
)

sealed interface CompleteMediaPipelineResult {
    data object Succeeded : CompleteMediaPipelineResult
    data object PipelineNotFound : CompleteMediaPipelineResult
    data object VideoNotFound : CompleteMediaPipelineResult
    data object InvalidPipelineState : CompleteMediaPipelineResult
}

sealed interface UpsertMediaOutputResourceResult {
    data object Succeeded : UpsertMediaOutputResourceResult
}

fun DataTransaction.createMediaPipeline(command: CreateMediaPipelineCommand): CreateMediaPipelineResult =
    mediaTxExecutor.createMediaPipeline(command)

fun DataTransaction.markMediaPipelineQueued(command: MarkMediaPipelineQueuedCommand): MarkMediaPipelineQueuedResult =
    mediaTxExecutor.markMediaPipelineQueued(command)

fun DataTransaction.markMediaPipelineRunning(command: MarkMediaPipelineRunningCommand): MarkMediaPipelineRunningResult =
    mediaTxExecutor.markMediaPipelineRunning(command)

fun DataTransaction.markMediaPipelineSucceeded(command: MarkMediaPipelineSucceededCommand): MarkMediaPipelineSucceededResult =
    mediaTxExecutor.markMediaPipelineSucceeded(command)

fun DataTransaction.markMediaPipelineFailed(command: MarkMediaPipelineFailedCommand): MarkMediaPipelineFailedResult =
    mediaTxExecutor.markMediaPipelineFailed(command)

fun DataTransaction.markMediaPipelineCanceled(command: MarkMediaPipelineCanceledCommand): MarkMediaPipelineCanceledResult =
    mediaTxExecutor.markMediaPipelineCanceled(command)

fun DataTransaction.markVideoMediaProcessing(command: MarkVideoMediaProcessingCommand): MarkVideoMediaProcessingResult =
    mediaTxExecutor.markVideoMediaProcessing(command)

fun DataTransaction.markMediaTracksProcessing(command: MarkMediaTracksProcessingCommand): MarkMediaTracksProcessingResult =
    mediaTxExecutor.markMediaTracksProcessing(command)

fun DataTransaction.markVideoMediaReady(command: MarkVideoMediaReadyCommand): MarkVideoMediaReadyResult =
    mediaTxExecutor.markVideoMediaReady(command)

fun DataTransaction.markVideoMediaFailed(command: MarkVideoMediaFailedCommand): MarkVideoMediaFailedResult =
    mediaTxExecutor.markVideoMediaFailed(command)

fun DataTransaction.markMediaTrackReady(command: MarkMediaTrackReadyCommand): MarkMediaTrackReadyResult =
    mediaTxExecutor.markMediaTrackReady(command)

fun DataTransaction.markVideoTracksFailed(command: MarkVideoTracksFailedCommand): MarkVideoTracksFailedResult =
    mediaTxExecutor.markVideoTracksFailed(command)

fun DataTransaction.completeMediaPipeline(command: CompleteMediaPipelineCommand): CompleteMediaPipelineResult =
    mediaTxExecutor.completeMediaPipeline(command)

fun DataTransaction.upsertMediaOutputResource(command: UpsertMediaOutputResourceCommand): UpsertMediaOutputResourceResult =
    mediaTxExecutor.upsertMediaOutputResource(command)
