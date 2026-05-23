package com.meow.media.config

import com.meow.media.client.MediaClient
import com.meow.media.client.MediaProtoCodec
import com.meow.media.client.FakeMediaClient
import com.meow.media.client.NoopMediaClient
import com.meow.media.client.SocketMediaClient
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class MediaClientConfiguration {

    @Bean
    fun mediaProtoCodec(): MediaProtoCodec = MediaProtoCodec()

    @Bean
    @ConditionalOnProperty(prefix = "meow.media.fake", name = ["enabled"], havingValue = "true")
    fun fakeMediaClient(): MediaClient = FakeMediaClient()

    @Bean
    @ConditionalOnExpression("'\${meow.media.enabled:false}' == 'false' && '\${meow.media.fake.enabled:false}' == 'false'")
    fun noopMediaClient(): MediaClient = NoopMediaClient()

    @Bean
    @ConditionalOnExpression("'\${meow.media.enabled:false}' == 'true' && '\${meow.media.fake.enabled:false}' == 'false'")
    fun socketMediaClient(
        properties: MediaProperties,
        codec: MediaProtoCodec,
    ): MediaClient = SocketMediaClient(properties, codec)
}
