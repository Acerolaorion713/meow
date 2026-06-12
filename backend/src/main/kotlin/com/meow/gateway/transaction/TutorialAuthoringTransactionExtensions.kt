package com.meow.gateway.transaction

data class CreateTutorialDraftCommand(
    val actorUserId: Long,
    val actorIsAdmin: Boolean,
    val communityId: Long,
    val title: String,
    val summary: String?,
)

data class UpdateTutorialDraftCommand(
    val tutorialId: Long,
    val actorUserId: Long,
    val actorIsAdmin: Boolean,
    val communityId: Long?,
    val title: String?,
    val summary: String?,
    val summaryPresent: Boolean,
)

data class SubmitTutorialReviewCommand(
    val tutorialId: Long,
    val actorUserId: Long,
    val actorIsAdmin: Boolean,
)

data class WithdrawTutorialReviewCommand(
    val tutorialId: Long,
    val actorUserId: Long,
    val actorIsAdmin: Boolean,
)

data class WithdrawTutorialToDraftCommand(
    val tutorialId: Long,
    val actorUserId: Long,
    val actorIsAdmin: Boolean,
)

data class AdminDelistTutorialCommand(
    val tutorialId: Long,
    val actorUserId: Long,
    val reason: String?,
)

data class AdminRestoreTutorialCommand(
    val tutorialId: Long,
    val actorUserId: Long,
)

data class RejectTutorialReviewCommand(
    val tutorialId: Long,
    val actorUserId: Long,
    val actorIsAdmin: Boolean,
    val reason: String,
)

data class DeleteTutorialDraftCommand(
    val tutorialId: Long,
    val actorUserId: Long,
    val actorIsAdmin: Boolean,
)

data class UpsertTutorialSourceCommand(
    val tutorialId: Long,
    val actorUserId: Long,
    val actorIsAdmin: Boolean,
    val sourceUrl: String,
    val contentType: String,
    val sizeBytes: Long,
    val sha256: String?,
)

data class TutorialDraftMutationSnapshot(
    val tutorialId: Long,
    val primaryVideoId: Long?,
    val status: String,
    val reviewStatus: String,
    val publishedAt: java.time.OffsetDateTime? = null,
    val deletedAt: java.time.OffsetDateTime? = null,
)

sealed interface TutorialDraftMutationResult {
    data class Succeeded(val snapshot: TutorialDraftMutationSnapshot) : TutorialDraftMutationResult
    data object TutorialNotFound : TutorialDraftMutationResult
    data object CommunityNotFound : TutorialDraftMutationResult
    data object CommunityInactive : TutorialDraftMutationResult
    data object Forbidden : TutorialDraftMutationResult
    data object InvalidTutorialStatus : TutorialDraftMutationResult
    data object ResourceNotReady : TutorialDraftMutationResult
}

fun DataTransaction.createTutorialDraft(command: CreateTutorialDraftCommand): TutorialDraftMutationResult =
    tutorialAuthoringTxExecutor.createTutorialDraft(command)

fun DataTransaction.updateTutorialDraft(command: UpdateTutorialDraftCommand): TutorialDraftMutationResult =
    tutorialAuthoringTxExecutor.updateTutorialDraft(command)

fun DataTransaction.submitTutorialReview(command: SubmitTutorialReviewCommand): TutorialDraftMutationResult =
    tutorialAuthoringTxExecutor.submitTutorialReview(command)

fun DataTransaction.withdrawTutorialReview(command: WithdrawTutorialReviewCommand): TutorialDraftMutationResult =
    tutorialAuthoringTxExecutor.withdrawTutorialReview(command)

fun DataTransaction.withdrawTutorialToDraft(command: WithdrawTutorialToDraftCommand): TutorialDraftMutationResult =
    tutorialAuthoringTxExecutor.withdrawTutorialToDraft(command)

fun DataTransaction.adminDelistTutorial(command: AdminDelistTutorialCommand): TutorialDraftMutationResult =
    tutorialAuthoringTxExecutor.adminDelistTutorial(command)

fun DataTransaction.adminRestoreTutorial(command: AdminRestoreTutorialCommand): TutorialDraftMutationResult =
    tutorialAuthoringTxExecutor.adminRestoreTutorial(command)

fun DataTransaction.rejectTutorialReview(command: RejectTutorialReviewCommand): TutorialDraftMutationResult =
    tutorialAuthoringTxExecutor.rejectTutorialReview(command)

fun DataTransaction.deleteTutorialDraft(command: DeleteTutorialDraftCommand): TutorialDraftMutationResult =
    tutorialAuthoringTxExecutor.deleteTutorialDraft(command)

fun DataTransaction.upsertTutorialSource(command: UpsertTutorialSourceCommand): TutorialDraftMutationResult =
    tutorialAuthoringTxExecutor.upsertTutorialSource(command)
