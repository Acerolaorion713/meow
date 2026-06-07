package com.meow.media.config

import com.meow.gateway.DataGateway
import com.meow.media.client.MediaClient
import com.meow.media.orchestration.MediaOrchestrationService
import com.meow.media.orchestration.MediaOrchestrationServiceImpl
import com.meow.media.orchestration.MediaOutputRegistrar
import com.meow.media.orchestration.MediaOutputUrlFactory
import com.meow.media.orchestration.adapter.DataGatewayMediaPipelineCompletionPort
import com.meow.media.orchestration.adapter.DataGatewayMediaPipelinePort
import com.meow.media.orchestration.adapter.DataGatewayMediaResourceRegistryPort
import com.meow.media.orchestration.adapter.DataGatewayMediaTrackPort
import com.meow.media.orchestration.adapter.DataGatewayMediaVideoPort
import com.meow.media.orchestration.port.MediaPipelineCompletionPort
import com.meow.media.orchestration.port.MediaPipelinePort
import com.meow.media.orchestration.port.MediaResourceRegistryPort
import com.meow.media.orchestration.port.MediaTrackPort
import com.meow.media.orchestration.port.MediaVideoPort
import com.meow.media.pipeline.MediaPipelinePlanBuilder
import com.meow.resource.service.StorageHeadClient
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class MediaOrchestrationConfiguration {
    @Bean
    @ConditionalOnMissingBean
    fun mediaOutputUrlFactory(): MediaOutputUrlFactory = MediaOutputUrlFactory()

    @Bean
    @ConditionalOnMissingBean
    fun mediaPipelinePlanBuilder(): MediaPipelinePlanBuilder = MediaPipelinePlanBuilder()

    @Bean
    @ConditionalOnMissingBean
    fun mediaVideoPort(dataGateway: DataGateway): MediaVideoPort = DataGatewayMediaVideoPort(dataGateway)

    @Bean
    @ConditionalOnMissingBean
    fun mediaTrackPort(dataGateway: DataGateway): MediaTrackPort = DataGatewayMediaTrackPort(dataGateway)

    @Bean
    @ConditionalOnMissingBean
    fun mediaPipelinePort(dataGateway: DataGateway): MediaPipelinePort = DataGatewayMediaPipelinePort(dataGateway)

    @Bean
    @ConditionalOnMissingBean
    fun mediaPipelineCompletionPort(dataGateway: DataGateway, storageHeadClient: StorageHeadClient): MediaPipelineCompletionPort =
        DataGatewayMediaPipelineCompletionPort(dataGateway, storageHeadClient)

    @Bean
    @ConditionalOnMissingBean
    fun mediaResourceRegistryPort(dataGateway: DataGateway): MediaResourceRegistryPort =
        DataGatewayMediaResourceRegistryPort(dataGateway)

    @Bean
    @ConditionalOnMissingBean
    fun mediaOutputRegistrar(
        videoPort: MediaVideoPort,
        trackPort: MediaTrackPort,
        resourceRegistryPort: MediaResourceRegistryPort,
        outputUrlFactory: MediaOutputUrlFactory,
    ): MediaOutputRegistrar = MediaOutputRegistrar(videoPort, trackPort, resourceRegistryPort, outputUrlFactory)

    @Bean
    @ConditionalOnMissingBean
    fun mediaOrchestrationService(
        videoPort: MediaVideoPort,
        trackPort: MediaTrackPort,
        pipelinePort: MediaPipelinePort,
        completionPort: MediaPipelineCompletionPort,
        mediaClient: MediaClient,
        planBuilder: MediaPipelinePlanBuilder,
        outputUrlFactory: MediaOutputUrlFactory,
        outputRegistrar: MediaOutputRegistrar,
    ): MediaOrchestrationService = MediaOrchestrationServiceImpl(
        videoPort = videoPort,
        trackPort = trackPort,
        pipelinePort = pipelinePort,
        completionPort = completionPort,
        mediaClient = mediaClient,
        planBuilder = planBuilder,
        outputUrlFactory = outputUrlFactory,
        outputRegistrar = outputRegistrar,
    )
}
