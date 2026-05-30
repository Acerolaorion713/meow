package com.meow.tutorial.authoring.service

import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.SecurityUtil
import com.meow.gateway.DataGateway
import com.meow.gateway.query.AuthoringTutorialDetailSnapshot
import com.meow.gateway.query.FindAuthoringTutorialDetailQuery
import com.meow.gateway.query.FindAuthoringTutorialDetailResult
import com.meow.gateway.query.ListMyTutorialsQuery
import com.meow.gateway.query.ResourceSnapshot
import com.meow.gateway.query.findAuthoringTutorialDetail
import com.meow.gateway.query.listMyTutorials
import com.meow.gateway.transaction.CreateTutorialDraftCommand
import com.meow.gateway.transaction.DeleteTutorialDraftCommand
import com.meow.gateway.transaction.RejectTutorialReviewCommand
import com.meow.gateway.transaction.SubmitTutorialReviewCommand
import com.meow.gateway.transaction.TutorialDraftMutationResult
import com.meow.gateway.transaction.UpdateTutorialDraftCommand
import com.meow.gateway.transaction.WithdrawTutorialReviewCommand
import com.meow.gateway.transaction.createTutorialDraft
import com.meow.gateway.transaction.deleteTutorialDraft
import com.meow.gateway.transaction.rejectTutorialReview
import com.meow.gateway.transaction.submitTutorialReview
import com.meow.gateway.transaction.updateTutorialDraft
import com.meow.gateway.transaction.withdrawTutorialReview
import com.meow.tutorial.authoring.dto.AuthoringPrimaryVideo
import com.meow.tutorial.authoring.dto.AuthoringResourceRef
import com.meow.tutorial.authoring.dto.AuthoringTrack
import com.meow.tutorial.authoring.dto.AuthoringTutorialDetailResponse
import com.meow.tutorial.authoring.dto.AuthoringTutorialListResponse
import com.meow.tutorial.authoring.dto.CreateTutorialDraftRequest
import com.meow.tutorial.authoring.dto.RejectTutorialReviewRequest
import com.meow.tutorial.authoring.dto.SubmitReviewResponse
import com.meow.tutorial.authoring.dto.UpdateTutorialDraftRequest
import org.springframework.stereotype.Service

@Service
class TutorialAuthoringService(
    private val dataGateway: DataGateway,
) {
    fun createDraft(request: CreateTutorialDraftRequest): AuthoringTutorialDetailResponse {
        val actor = currentActor()
        val communityId = request.communityId ?: throw invalid("communityId is required")
        val title = validateTitle(request.title)
        val summary = validateSummary(request.summary)
        val result = dataGateway.transaction.createTutorialDraft(
            CreateTutorialDraftCommand(actor.userId, actor.isAdmin, communityId, title, summary)
        )
        val snapshot = mutationOrThrow(result)
        return detail(snapshot.tutorialId)
    }

    fun updateDraft(tutorialId: Long, request: UpdateTutorialDraftRequest): AuthoringTutorialDetailResponse {
        val actor = currentActor()
        request.communityId?.let { if (it <= 0) throw invalid("communityId is invalid") }
        val title = request.title?.let { validateTitle(it) }
        val summary = if (request.summary != null) validateSummary(request.summary) else null
        val result = dataGateway.transaction.updateTutorialDraft(
            UpdateTutorialDraftCommand(
                tutorialId = tutorialId,
                actorUserId = actor.userId,
                actorIsAdmin = actor.isAdmin,
                communityId = request.communityId,
                title = title,
                summary = summary,
                summaryPresent = request.summary != null,
            )
        )
        val snapshot = mutationOrThrow(result)
        return detail(snapshot.tutorialId)
    }

    fun listMine(
        status: String?,
        reviewStatus: String?,
        keyword: String?,
        page: Int,
        size: Int,
        sort: String,
    ): AuthoringTutorialListResponse {
        val actor = currentActor()
        val normalizedStatus = status?.takeIf { it.isNotBlank() }?.also { if (it !in TUTORIAL_STATUSES) throw invalid("status is invalid") }
        val normalizedReviewStatus = reviewStatus?.takeIf { it.isNotBlank() }?.also { if (it !in REVIEW_STATUSES) throw invalid("reviewStatus is invalid") }
        if (page < 1 || size !in 1..100) throw invalid("page or size is invalid")
        if (sort !in SORTS) throw invalid("sort is invalid")
        val result = dataGateway.query.listMyTutorials(
            ListMyTutorialsQuery(
                actorUserId = actor.userId,
                actorIsAdmin = actor.isAdmin,
                status = normalizedStatus,
                reviewStatus = normalizedReviewStatus,
                keyword = keyword,
                page = page,
                size = size,
                sort = sort,
            )
        )
        return AuthoringTutorialListResponse(
            items = result.items.map { it.toResponse() },
            page = result.page,
            size = result.size,
            total = result.total,
            hasNext = result.page.toLong() * result.size < result.total,
        )
    }

    fun detail(tutorialId: Long): AuthoringTutorialDetailResponse {
        val actor = currentActor()
        return when (val result = dataGateway.query.findAuthoringTutorialDetail(FindAuthoringTutorialDetailQuery(tutorialId, actor.userId, actor.isAdmin))) {
            is FindAuthoringTutorialDetailResult.Found -> result.detail.toResponse()
            FindAuthoringTutorialDetailResult.NotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
            FindAuthoringTutorialDetailResult.Forbidden -> throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
        }
    }

    fun submitReview(tutorialId: Long): SubmitReviewResponse {
        val actor = currentActor()
        return mutationOrThrow(dataGateway.transaction.submitTutorialReview(SubmitTutorialReviewCommand(tutorialId, actor.userId, actor.isAdmin))).toResponse()
    }

    fun withdrawReview(tutorialId: Long): SubmitReviewResponse {
        val actor = currentActor()
        return mutationOrThrow(dataGateway.transaction.withdrawTutorialReview(WithdrawTutorialReviewCommand(tutorialId, actor.userId, actor.isAdmin))).toResponse()
    }

    fun rejectReview(tutorialId: Long, request: RejectTutorialReviewRequest): SubmitReviewResponse {
        val actor = currentActor()
        val reason = validateReason(request.reason)
        return mutationOrThrow(dataGateway.transaction.rejectTutorialReview(RejectTutorialReviewCommand(tutorialId, actor.userId, actor.isAdmin, reason))).toResponse()
    }

    fun deleteDraft(tutorialId: Long): SubmitReviewResponse {
        val actor = currentActor()
        return mutationOrThrow(dataGateway.transaction.deleteTutorialDraft(DeleteTutorialDraftCommand(tutorialId, actor.userId, actor.isAdmin))).toResponse()
    }

    private fun mutationOrThrow(result: TutorialDraftMutationResult): com.meow.gateway.transaction.TutorialDraftMutationSnapshot =
        when (result) {
            is TutorialDraftMutationResult.Succeeded -> result.snapshot
            TutorialDraftMutationResult.TutorialNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "tutorial not found")
            TutorialDraftMutationResult.CommunityNotFound -> throw BusinessException(ApiErrorCodes.NOT_FOUND, "community not found")
            TutorialDraftMutationResult.CommunityInactive -> throw BusinessException(ApiErrorCodes.STATUS_INVALID, "community is not active")
            TutorialDraftMutationResult.Forbidden -> throw BusinessException(ApiErrorCodes.FORBIDDEN, "forbidden")
            TutorialDraftMutationResult.InvalidTutorialStatus -> throw BusinessException(ApiErrorCodes.STATUS_INVALID, "tutorial status invalid")
            TutorialDraftMutationResult.ResourceNotReady -> throw BusinessException(ApiErrorCodes.RESOURCE_NOT_READY, "resource not ready")
        }

    private fun validateTitle(value: String?): String {
        val title = value?.trim() ?: throw invalid("title is required")
        if (title.isBlank() || title.length > MAX_TITLE_LENGTH) throw invalid("title is invalid")
        return title
    }

    private fun validateSummary(value: String?): String? {
        val summary = value?.trim()
        if (summary != null && summary.length > MAX_SUMMARY_LENGTH) throw invalid("summary is invalid")
        return summary
    }

    private fun validateReason(value: String?): String {
        val reason = value?.trim() ?: throw invalid("reason is required")
        if (reason.isBlank() || reason.length > MAX_REASON_LENGTH) throw invalid("reason is invalid")
        return reason
    }

    private fun invalid(message: String): Nothing = throw BusinessException(ApiErrorCodes.PARAM_INVALID, message)

    private fun currentActor(): Actor {
        val loginUser = SecurityUtil.getCurrentLoginUser()
        return Actor(loginUser.userId, loginUser.authorities.any { it.authority == "ROLE_ADMIN" })
    }

    private fun AuthoringTutorialDetailSnapshot.toResponse() = AuthoringTutorialDetailResponse(
        id = id,
        communityId = communityId,
        authorUserId = authorUserId,
        title = title,
        summary = summary,
        status = status,
        reviewStatus = reviewStatus,
        rejectedReason = rejectedReason,
        cover = cover?.toRef(),
        source = source?.toRef(),
        primaryVideo = primaryVideo?.let { AuthoringPrimaryVideo(it.id, it.sourceUrl, it.playbackUrl, it.posterUrl, it.status) },
        tracks = tracks.map { AuthoringTrack(it.id, it.language, it.label, it.kind, it.rawUrl, it.vttUrl, it.status) },
        createdAt = createdAt?.toString(),
        updatedAt = updatedAt?.toString(),
    )

    private fun ResourceSnapshot.toRef() = AuthoringResourceRef(
        resourceId = id.takeIf { it > 0 },
        url = url,
        status = status,
        contentType = contentType,
        sha256 = sha256,
    )

    private fun com.meow.gateway.transaction.TutorialDraftMutationSnapshot.toResponse() =
        SubmitReviewResponse(tutorialId, status, reviewStatus)

    private data class Actor(val userId: Long, val isAdmin: Boolean)

    private companion object {
        const val MAX_TITLE_LENGTH = 255
        const val MAX_SUMMARY_LENGTH = 2000
        const val MAX_REASON_LENGTH = 1000
        val TUTORIAL_STATUSES = setOf("DRAFT", "PUBLISHED", "ARCHIVED", "DELETED")
        val REVIEW_STATUSES = setOf("DRAFT", "PENDING_REVIEW", "APPROVED", "REJECTED", "WITHDRAWN")
        val SORTS = setOf("UPDATED_DESC", "CREATED_DESC")
    }
}
