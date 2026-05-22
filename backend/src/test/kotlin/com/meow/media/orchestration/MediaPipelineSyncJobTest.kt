package com.meow.media.orchestration

import com.meow.gateway.query.MediaPipelineSnapshot
import com.meow.media.client.dto.CancelMediaPipelineResult
import com.meow.media.orchestration.dto.MediaPipelineSubmissionResult
import com.meow.media.orchestration.dto.MediaPipelineSyncResult
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class MediaPipelineSyncJobTest {

    @Test
    fun `syncOnce syncs active pipelines and continues after a failure`() {
        val service = FakeMediaOrchestrationService(failPipelineId = "pipeline-fail")
        val job = MediaPipelineSyncJob(
            listActivePipelines = { limit ->
                assertThat(limit).isEqualTo(3)
                listOf(
                    pipeline("pipeline-1"),
                    pipeline("pipeline-fail"),
                    pipeline("pipeline-2"),
                )
            },
            mediaOrchestrationService = service,
            batchSize = 3,
        )

        val result = job.syncOnce()

        assertThat(service.synced).containsExactly("pipeline-1", "pipeline-fail", "pipeline-2")
        assertThat(result).isEqualTo(MediaPipelineSyncJobResult(total = 3, succeeded = 2, failed = 1))
    }

    private fun pipeline(pipelineId: String) = MediaPipelineSnapshot(
        pipelineId = pipelineId,
        videoId = 501,
        tutorialId = 101,
        sourceUrl = "/file/private/videos/501/source.mp4",
        outputPrefixUrl = "/file/public/videos/501/",
        status = "QUEUED",
        submittedBy = 1,
        reviewRecordId = null,
        errorMessage = null,
    )

    private class FakeMediaOrchestrationService(
        private val failPipelineId: String,
    ) : MediaOrchestrationService {
        val synced = mutableListOf<String>()

        override fun submitForVideo(
            videoId: Long,
            submittedBy: Long,
            reviewRecordId: Long?,
        ): MediaPipelineSubmissionResult = error("submitForVideo should not be called")

        override fun syncPipeline(pipelineId: String): MediaPipelineSyncResult {
            synced += pipelineId
            if (pipelineId == failPipelineId) {
                error("sync failed")
            }
            return MediaPipelineSyncResult(pipelineId = pipelineId, status = "RUNNING", videoStatus = "PROCESSING")
        }

        override fun cancelPipeline(pipelineId: String): CancelMediaPipelineResult =
            error("cancelPipeline should not be called")
    }
}
