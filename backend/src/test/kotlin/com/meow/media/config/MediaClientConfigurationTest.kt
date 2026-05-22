package com.meow.media.config

import com.meow.media.client.MediaClient
import com.meow.media.client.NoopMediaClient
import com.meow.media.client.SocketMediaClient
import com.meow.media.orchestration.MediaPipelineSyncJob
import kotlin.test.assertIs
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Configuration

class MediaClientConfigurationTest {

    private val contextRunner = ApplicationContextRunner()
        .withUserConfiguration(TestConfig::class.java, MediaClientConfiguration::class.java)

    @Test
    fun `default disabled media uses noop client`() {
        contextRunner.run { context ->
            assertIs<NoopMediaClient>(context.getBean(MediaClient::class.java))
        }
    }

    @Test
    fun `enabled media creates socket proto client without connecting during context startup`() {
        contextRunner
            .withPropertyValues("meow.media.enabled=true")
            .run { context ->
                assertIs<SocketMediaClient>(context.getBean(MediaClient::class.java))
            }
    }

    @Test
    fun `media sync job is not registered when sync is disabled`() {
        ApplicationContextRunner()
            .withUserConfiguration(MediaSyncConfiguration::class.java, SyncTestConfig::class.java)
            .run { context ->
                assertThat(context).doesNotHaveBean(MediaPipelineSyncJob::class.java)
            }
    }

    @Configuration
    @EnableConfigurationProperties(MediaProperties::class)
    class TestConfig

    @Configuration
    @EnableConfigurationProperties(MediaSyncProperties::class)
    class SyncTestConfig
}
