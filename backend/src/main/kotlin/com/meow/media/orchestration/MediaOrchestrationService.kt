package com.meow.media.orchestration

import com.meow.media.client.dto.CancelMediaPipelineResult
import com.meow.media.orchestration.dto.MediaPipelineSubmissionResult
import com.meow.media.orchestration.dto.MediaPipelineSyncResult

interface MediaOrchestrationService {
    fun submitForVideo(
        videoId: Long,
        submittedBy: Long? = null,
        reviewRecordId: Long? = null,
    ): MediaPipelineSubmissionResult

    fun syncPipeline(pipelineId: String): MediaPipelineSyncResult

    fun cancelPipeline(pipelineId: String): CancelMediaPipelineResult
}
