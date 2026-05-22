package com.meow.media.orchestration

import com.meow.gateway.query.MediaPipelineSnapshot
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled

class MediaPipelineSyncJob(
    private val listActivePipelines: (limit: Int) -> List<MediaPipelineSnapshot>,
    private val mediaOrchestrationService: MediaOrchestrationService,
    private val batchSize: Int,
) {
    private val log = LoggerFactory.getLogger(MediaPipelineSyncJob::class.java)

    @Scheduled(fixedDelayString = "\${meow.media.sync.fixed-delay-ms:30000}")
    fun runScheduledSync() {
        syncOnce()
    }

    fun syncOnce(): MediaPipelineSyncJobResult {
        val pipelines = listActivePipelines(batchSize)
        var succeeded = 0
        var failed = 0
        pipelines.forEach { pipeline ->
            try {
                mediaOrchestrationService.syncPipeline(pipeline.pipelineId)
                succeeded += 1
            } catch (ex: Exception) {
                failed += 1
                log.warn("Media pipeline sync failed for pipelineId={}", pipeline.pipelineId, ex)
            }
        }
        return MediaPipelineSyncJobResult(total = pipelines.size, succeeded = succeeded, failed = failed)
    }
}

data class MediaPipelineSyncJobResult(
    val total: Int,
    val succeeded: Int,
    val failed: Int,
)
