package com.meow.tutorial.service

import com.meow.common.exception.BusinessException
import com.meow.common.util.SecurityUtil
import com.meow.gateway.DataGateway
import com.meow.gateway.query.FindMediaWorkspaceQuery
import com.meow.gateway.query.findMediaWorkspace
import com.meow.gateway.transaction.ApproveTutorialReviewCommand
import com.meow.gateway.transaction.ApproveTutorialReviewResult
import com.meow.gateway.transaction.approveTutorialReview
import com.meow.media.client.exception.MediaClientException
import com.meow.media.orchestration.MediaOrchestrationService
import com.meow.tutorial.dto.ReviewApproveResponse
import com.meow.tutorial.dto.TutorialWorkspaceResponse
import com.meow.tutorial.dto.WorkspaceTrackDto
import com.meow.tutorial.dto.WorkspaceTutorialDto
import com.meow.tutorial.dto.WorkspaceVideoDto
import org.springframework.stereotype.Service

@Service
class TutorialMediaService(
    private val dataGateway: DataGateway,
    private val mediaOrchestrationService: MediaOrchestrationService,
) {
    fun approveReview(tutorialId: Long): ReviewApproveResponse {
        val loginUser = SecurityUtil.getCurrentLoginUser()
        if (loginUser.authorities.none { it.authority == "ROLE_ADMIN" }) {
            throw BusinessException(40300, "admin role is required")
        }
        val approved = when (val result = dataGateway.transaction.approveTutorialReview(
            ApproveTutorialReviewCommand(tutorialId, loginUser.userId)
        )) {
            is ApproveTutorialReviewResult.Approved -> result
            ApproveTutorialReviewResult.TutorialNotFound,
            ApproveTutorialReviewResult.PrimaryVideoNotFound -> throw BusinessException(40400, "tutorial primary video not found")
            ApproveTutorialReviewResult.InvalidVideoState -> throw BusinessException(40920, "primary video must be UPLOADED")
        }
        val submission = try {
            mediaOrchestrationService.submitForVideo(approved.videoId, loginUser.userId, approved.reviewRecordId)
        } catch (ex: MediaClientException) {
            throw BusinessException(40937, ex.message ?: "media service unavailable")
        } catch (ex: IllegalStateException) {
            throw BusinessException(40937, ex.message ?: "media pipeline is processing")
        }
        return ReviewApproveResponse(
            tutorialId = tutorialId,
            videoId = approved.videoId,
            pipelineId = submission.pipelineId,
            videoStatus = "PROCESSING",
            pipelineStatus = submission.status,
        )
    }

    fun getWorkspace(tutorialId: Long): TutorialWorkspaceResponse {
        val snapshot = dataGateway.query.findMediaWorkspace(FindMediaWorkspaceQuery(tutorialId))
            ?: throw BusinessException(40400, "tutorial not found")
        val tutorial = snapshot.tutorial
        val video = snapshot.video
        return TutorialWorkspaceResponse(
            tutorial = WorkspaceTutorialDto(tutorial.id, tutorial.title, tutorial.summary, tutorial.status, tutorial.reviewStatus),
            video = video?.let {
                WorkspaceVideoDto(
                    id = it.id,
                    status = it.status,
                    playbackType = it.playbackType,
                    playbackUrl = it.playbackUrl,
                    posterUrl = it.posterUrl,
                    tracks = it.tracks.map { track -> WorkspaceTrackDto(track.language, track.label, track.kind, track.url) },
                )
            },
        )
    }
}
