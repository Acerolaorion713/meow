package com.meow.media.config

import com.meow.media.client.MediaClient
import com.meow.media.client.MediaProtoMapper
import com.meow.media.client.NoopMediaClient
import com.meow.media.client.SocketMediaClient
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class MediaClientConfiguration {

    @Bean
    fun mediaProtoMapper(): MediaProtoMapper = MediaProtoMapper()

    @Bean
    @ConditionalOnProperty(prefix = "meow.media", name = ["enabled"], havingValue = "false", matchIfMissing = true)
    fun noopMediaClient(): MediaClient = NoopMediaClient()

    @Bean
    @ConditionalOnProperty(prefix = "meow.media", name = ["enabled"], havingValue = "true")
    fun socketMediaClient(
        properties: MediaProperties,
        mapper: MediaProtoMapper,
    ): MediaClient = SocketMediaClient(properties, mapper)
}
