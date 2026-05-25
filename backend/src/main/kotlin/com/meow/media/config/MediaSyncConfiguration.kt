package com.meow.media.config

import com.meow.gateway.DataGateway
import com.meow.gateway.query.ListActiveMediaPipelinesQuery
import com.meow.gateway.query.listActiveMediaPipelines
import com.meow.media.orchestration.MediaOrchestrationService
import com.meow.media.orchestration.MediaPipelineSyncJob
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
@ConditionalOnProperty(prefix = "meow.media.sync", name = ["enabled"], havingValue = "true")
class MediaSyncConfiguration {
    @Bean
    fun mediaSyncConfigurationGuard(mediaProperties: MediaProperties): String {
        require(mediaProperties.enabled) {
            "meow.media.sync.enabled=true requires meow.media.enabled=true"
        }
        return "mediaSyncConfigurationGuard"
    }

    @Bean
    fun mediaPipelineSyncJob(
        dataGateway: DataGateway,
        mediaOrchestrationService: MediaOrchestrationService,
        properties: MediaSyncProperties,
    ): MediaPipelineSyncJob = MediaPipelineSyncJob(
        listActivePipelines = { limit ->
            dataGateway.query.listActiveMediaPipelines(ListActiveMediaPipelinesQuery(limit = limit))
        },
        mediaOrchestrationService = mediaOrchestrationService,
        batchSize = properties.batchSize,
    )
}
