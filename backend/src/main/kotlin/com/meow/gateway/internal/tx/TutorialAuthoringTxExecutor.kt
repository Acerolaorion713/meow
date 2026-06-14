package com.meow.gateway.internal.tx

import com.meow.content.entity.TutorialReviewRecords
import com.meow.content.entity.Resources
import com.meow.content.entity.Tutorials
import com.meow.content.entity.Videos
import com.meow.gateway.internal.mapper.content.CommunitiesMapper
import com.meow.gateway.internal.mapper.content.ResourcesMapper
import com.meow.gateway.internal.mapper.content.TutorialReviewRecordsMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideoTracksMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.gateway.transaction.CreateTutorialDraftCommand
import com.meow.gateway.transaction.AdminDelistTutorialCommand
import com.meow.gateway.transaction.AdminRestoreTutorialCommand
import com.meow.gateway.transaction.DeleteTutorialDraftCommand
import com.meow.gateway.transaction.RejectTutorialReviewCommand
import com.meow.gateway.transaction.SubmitTutorialReviewCommand
import com.meow.gateway.transaction.TutorialDraftMutationResult
import com.meow.gateway.transaction.TutorialDraftMutationSnapshot
import com.meow.gateway.transaction.UpdateTutorialDraftCommand
import com.meow.gateway.transaction.UpsertTutorialSourceCommand
import com.meow.gateway.transaction.WithdrawTutorialReviewCommand
import com.meow.gateway.transaction.WithdrawTutorialToDraftCommand
import java.time.OffsetDateTime
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate

@Component
class TutorialAuthoringTxExecutor(
    @Qualifier("contentTransactionManager") transactionManager: PlatformTransactionManager,
    private val communitiesMapper: CommunitiesMapper,
    private val tutorialsMapper: TutorialsMapper,
    private val videosMapper: VideosMapper,
    private val videoTracksMapper: VideoTracksMapper,
    private val resourcesMapper: ResourcesMapper,
    private val reviewRecordsMapper: TutorialReviewRecordsMapper,
) {
    private val template = TransactionTemplate(transactionManager)

    fun createTutorialDraft(command: CreateTutorialDraftCommand): TutorialDraftMutationResult = inTransaction {
        val community = communitiesMapper.findById(command.communityId)
            ?: return@inTransaction TutorialDraftMutationResult.CommunityNotFound
        if (community.deletedAt != null || community.status == "DELETED") {
            return@inTransaction TutorialDraftMutationResult.CommunityNotFound
        }
        if (community.status != "ACTIVE") {
            return@inTransaction TutorialDraftMutationResult.CommunityInactive
        }
        val tutorial = Tutorials(
            communityId = command.communityId,
            authorUserId = command.actorUserId,
            title = command.title,
            summary = command.summary,
            status = "DRAFT",
            reviewStatus = "DRAFT",
        )
        tutorialsMapper.insert(tutorial)
        val video = Videos(
            tutorialId = requireNotNull(tutorial.id),
            role = "PRIMARY",
            sortOrder = 0,
            playbackType = "HLS",
            status = "CREATED",
        )
        videosMapper.insert(video)
        tutorialsMapper.updatePrimaryVideo(requireNotNull(tutorial.id), requireNotNull(video.id))
        success(requireNotNull(tutorial.id), video.id, "DRAFT", "DRAFT")
    }

    fun updateTutorialDraft(command: UpdateTutorialDraftCommand): TutorialDraftMutationResult = inTransaction {
        val tutorial = findActiveTutorial(command.tutorialId)
            ?: return@inTransaction TutorialDraftMutationResult.TutorialNotFound
        if (!canAct(command.actorUserId, command.actorIsAdmin, tutorial)) {
            return@inTransaction TutorialDraftMutationResult.Forbidden
        }
        if (!canEnterEditMode(tutorial)) {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        command.communityId?.let { communityId ->
            val community = communitiesMapper.findById(communityId)
                ?: return@inTransaction TutorialDraftMutationResult.CommunityNotFound
            if (community.deletedAt != null || community.status == "DELETED") {
                return@inTransaction TutorialDraftMutationResult.CommunityNotFound
            }
            if (community.status != "ACTIVE") {
                return@inTransaction TutorialDraftMutationResult.CommunityInactive
            }
        }
        val now = OffsetDateTime.now()
        if (!enterEditModeIfPublished(tutorial, now)) {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        tutorialsMapper.updateDraftFields(command.tutorialId, command.communityId, command.title, command.summary, command.summaryPresent, now)
        val updated = requireNotNull(tutorialsMapper.findById(command.tutorialId))
        success(updated)
    }

    fun submitTutorialReview(command: SubmitTutorialReviewCommand): TutorialDraftMutationResult = inTransaction {
        val tutorial = findActiveTutorial(command.tutorialId)
            ?: return@inTransaction TutorialDraftMutationResult.TutorialNotFound
        if (!canAct(command.actorUserId, command.actorIsAdmin, tutorial)) {
            return@inTransaction TutorialDraftMutationResult.Forbidden
        }
        if (tutorial.status != "DRAFT" || tutorial.reviewStatus !in SUBMITTABLE_REVIEW_STATUS) {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        val sourceUrl = tutorial.sourceUrl?.takeIf { it.isNotBlank() }
        if (sourceUrl != null) {
            val source = resourcesMapper.findByUrl(sourceUrl)
                ?: return@inTransaction TutorialDraftMutationResult.ResourceNotReady
            if (source.status != "READY") {
                return@inTransaction TutorialDraftMutationResult.ResourceNotReady
            }
        }
        val videoId = tutorial.primaryVideoId
            ?: return@inTransaction TutorialDraftMutationResult.ResourceNotReady
        val video = videosMapper.findById(videoId)
            ?: return@inTransaction TutorialDraftMutationResult.ResourceNotReady
        if (video.status != "READY") {
            return@inTransaction TutorialDraftMutationResult.ResourceNotReady
        }
        val tracks = videoTracksMapper.listByVideoId(videoId)
        tracks.filter { !it.rawUrl.isNullOrBlank() }.forEach { track ->
            val raw = resourcesMapper.findByUrl(requireNotNull(track.rawUrl))
                ?: return@inTransaction TutorialDraftMutationResult.ResourceNotReady
            if (raw.status != "READY") {
                return@inTransaction TutorialDraftMutationResult.ResourceNotReady
            }
        }
        val now = OffsetDateTime.now()
        reviewRecordsMapper.insert(
            TutorialReviewRecords(
                tutorialId = command.tutorialId,
                communityId = tutorial.communityId,
                actorUserId = command.actorUserId,
                action = "SUBMIT",
            )
        )
        tutorialsMapper.markPendingReview(command.tutorialId, now)
        success(command.tutorialId, videoId, tutorial.status, "PENDING_REVIEW")
    }

    fun withdrawTutorialReview(command: WithdrawTutorialReviewCommand): TutorialDraftMutationResult = inTransaction {
        val tutorial = findActiveTutorial(command.tutorialId)
            ?: return@inTransaction TutorialDraftMutationResult.TutorialNotFound
        if (!canAct(command.actorUserId, command.actorIsAdmin, tutorial)) {
            return@inTransaction TutorialDraftMutationResult.Forbidden
        }
        val allowed = (tutorial.status == "DRAFT" && tutorial.reviewStatus in setOf("PENDING_REVIEW", "REJECTED", "APPROVED")) ||
            (tutorial.status == "PUBLISHED" && tutorial.reviewStatus == "APPROVED")
        if (!allowed) {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        val now = OffsetDateTime.now()
        if (tutorialsMapper.withdrawReviewToDraft(command.tutorialId, now) == 0) {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        reviewRecordsMapper.insert(
            TutorialReviewRecords(
                tutorialId = command.tutorialId,
                communityId = tutorial.communityId,
                actorUserId = command.actorUserId,
                action = "WITHDRAW",
            )
        )
        val updated = requireNotNull(tutorialsMapper.findById(command.tutorialId))
        success(updated)
    }

    fun withdrawTutorialToDraft(command: WithdrawTutorialToDraftCommand): TutorialDraftMutationResult = inTransaction {
        val tutorial = tutorialsMapper.findById(command.tutorialId)
            ?: return@inTransaction TutorialDraftMutationResult.TutorialNotFound
        if (!canAct(command.actorUserId, command.actorIsAdmin, tutorial)) {
            return@inTransaction TutorialDraftMutationResult.Forbidden
        }
        if (tutorial.status in setOf("DELETED", "ARCHIVED") || tutorial.deletedAt != null) {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        val allowed = (tutorial.status == "DRAFT" && tutorial.reviewStatus in setOf("DRAFT", "REJECTED", "WITHDRAWN", "PENDING_REVIEW", "APPROVED")) ||
            (tutorial.status == "PUBLISHED" && tutorial.reviewStatus == "APPROVED")
        if (!allowed) {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        val now = OffsetDateTime.now()
        if (tutorialsMapper.withdrawToDraft(command.tutorialId, now) == 0) {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        val updated = requireNotNull(tutorialsMapper.findById(command.tutorialId))
        success(updated)
    }

    fun adminDelistTutorial(command: AdminDelistTutorialCommand): TutorialDraftMutationResult = inTransaction {
        val tutorial = tutorialsMapper.findById(command.tutorialId)
            ?: return@inTransaction TutorialDraftMutationResult.TutorialNotFound
        if (tutorial.status != "PUBLISHED" || tutorial.reviewStatus != "APPROVED" || tutorial.deletedAt != null) {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        val now = OffsetDateTime.now()
        if (tutorialsMapper.adminDelist(command.tutorialId, now) == 0) {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        val updated = requireNotNull(tutorialsMapper.findById(command.tutorialId))
        success(updated)
    }

    fun adminRestoreTutorial(command: AdminRestoreTutorialCommand): TutorialDraftMutationResult = inTransaction {
        val tutorial = tutorialsMapper.findById(command.tutorialId)
            ?: return@inTransaction TutorialDraftMutationResult.TutorialNotFound
        if (tutorial.status != "DELETED" || tutorial.reviewStatus != "APPROVED" || tutorial.deletedAt == null) {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        val community = communitiesMapper.findById(tutorial.communityId)
            ?: return@inTransaction TutorialDraftMutationResult.ResourceNotReady
        if (community.deletedAt != null || community.status == "DELETED") {
            return@inTransaction TutorialDraftMutationResult.ResourceNotReady
        }
        val video = tutorial.primaryVideoId?.let(videosMapper::findById)
            ?: videosMapper.findPrimaryByTutorialId(command.tutorialId)
            ?: return@inTransaction TutorialDraftMutationResult.ResourceNotReady
        if (video.status != "READY" || video.playbackUrl.isNullOrBlank() || video.deletedAt != null) {
            return@inTransaction TutorialDraftMutationResult.ResourceNotReady
        }
        if (tutorial.sourceUrl.isNullOrBlank() && tutorial.publicSourceUrl.isNullOrBlank()) {
            return@inTransaction TutorialDraftMutationResult.ResourceNotReady
        }
        val now = OffsetDateTime.now()
        if (tutorialsMapper.adminRestore(command.tutorialId, now) == 0) {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        val updated = requireNotNull(tutorialsMapper.findById(command.tutorialId))
        success(updated)
    }

    fun rejectTutorialReview(command: RejectTutorialReviewCommand): TutorialDraftMutationResult = inTransaction {
        if (!command.actorIsAdmin) {
            return@inTransaction TutorialDraftMutationResult.Forbidden
        }
        val tutorial = findActiveTutorial(command.tutorialId)
            ?: return@inTransaction TutorialDraftMutationResult.TutorialNotFound
        if (tutorial.reviewStatus != "PENDING_REVIEW") {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        val now = OffsetDateTime.now()
        tutorialsMapper.rejectReview(command.tutorialId, command.actorUserId, command.reason, now)
        reviewRecordsMapper.insert(
            TutorialReviewRecords(
                tutorialId = command.tutorialId,
                communityId = tutorial.communityId,
                actorUserId = command.actorUserId,
                action = "REJECT",
                reason = command.reason,
            )
        )
        success(command.tutorialId, tutorial.primaryVideoId, tutorial.status, "REJECTED")
    }

    fun deleteTutorialDraft(command: DeleteTutorialDraftCommand): TutorialDraftMutationResult = inTransaction {
        val tutorial = findActiveTutorial(command.tutorialId)
            ?: return@inTransaction TutorialDraftMutationResult.TutorialNotFound
        if (!canAct(command.actorUserId, command.actorIsAdmin, tutorial)) {
            return@inTransaction TutorialDraftMutationResult.Forbidden
        }
        if (tutorial.status in setOf("PUBLISHED", "ARCHIVED", "DELETED") || tutorial.reviewStatus in setOf("PENDING_REVIEW", "APPROVED")) {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        tutorialsMapper.softDelete(command.tutorialId, OffsetDateTime.now())
        success(command.tutorialId, tutorial.primaryVideoId, "DELETED", tutorial.reviewStatus)
    }

    fun upsertTutorialSource(command: UpsertTutorialSourceCommand): TutorialDraftMutationResult = inTransaction {
        val tutorial = findActiveTutorial(command.tutorialId)
            ?: return@inTransaction TutorialDraftMutationResult.TutorialNotFound
        if (!canAct(command.actorUserId, command.actorIsAdmin, tutorial)) {
            return@inTransaction TutorialDraftMutationResult.Forbidden
        }
        if (!canEnterEditMode(tutorial)) {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        val now = OffsetDateTime.now()
        if (!enterEditModeIfPublished(tutorial, now)) {
            return@inTransaction TutorialDraftMutationResult.InvalidTutorialStatus
        }
        resourcesMapper.upsertReadyMediaOutputResource(
            Resources(
                url = command.sourceUrl,
                resourceType = "TUTORIAL_SOURCE",
                ownerType = "TUTORIAL",
                ownerId = command.tutorialId,
                fileName = "tutorial.md",
                contentType = command.contentType,
                sizeBytes = command.sizeBytes,
                sha256 = command.sha256,
                visibility = "PRIVATE",
                status = "READY",
                createdBy = command.actorUserId,
            )
        )
        tutorialsMapper.updateSource(command.tutorialId, command.sourceUrl, null, now)
        val updated = requireNotNull(tutorialsMapper.findById(command.tutorialId))
        success(updated)
    }

    private fun findActiveTutorial(tutorialId: Long): Tutorials? =
        tutorialsMapper.findById(tutorialId)?.takeIf { it.deletedAt == null && it.status != "DELETED" }

    private fun canAct(actorUserId: Long, actorIsAdmin: Boolean, tutorial: Tutorials): Boolean =
        actorIsAdmin || tutorial.authorUserId == actorUserId

    private fun isEditableDraft(tutorial: Tutorials): Boolean =
        tutorial.status == "DRAFT" && tutorial.reviewStatus in EDITABLE_REVIEW_STATUS

    private fun canEnterEditMode(tutorial: Tutorials): Boolean =
        isEditableDraft(tutorial)

    private fun enterEditModeIfPublished(tutorial: Tutorials, now: OffsetDateTime): Boolean =
        tutorial.status == "DRAFT" && tutorial.reviewStatus in EDITABLE_REVIEW_STATUS

    private fun success(tutorialId: Long, primaryVideoId: Long?, status: String, reviewStatus: String): TutorialDraftMutationResult.Succeeded =
        TutorialDraftMutationResult.Succeeded(TutorialDraftMutationSnapshot(tutorialId, primaryVideoId, status, reviewStatus))

    private fun success(tutorial: Tutorials): TutorialDraftMutationResult.Succeeded =
        TutorialDraftMutationResult.Succeeded(
            TutorialDraftMutationSnapshot(
                tutorialId = requireNotNull(tutorial.id),
                primaryVideoId = tutorial.primaryVideoId,
                status = tutorial.status,
                reviewStatus = tutorial.reviewStatus,
                publishedAt = tutorial.publishedAt,
                deletedAt = tutorial.deletedAt,
            )
        )

    private fun <T> inTransaction(block: () -> T): T = template.execute { block() }
        ?: throw IllegalStateException("content transaction returned null")

    private companion object {
        val EDITABLE_REVIEW_STATUS = setOf("DRAFT", "WITHDRAWN")
        val SUBMITTABLE_REVIEW_STATUS = setOf("DRAFT", "WITHDRAWN")
    }
}
