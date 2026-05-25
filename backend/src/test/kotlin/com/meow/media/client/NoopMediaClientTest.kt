package com.meow.media.client

import com.meow.media.client.dto.MediaObjectRef
import com.meow.media.client.dto.MediaOutputRef
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.exception.MediaClientDisabledException
import com.meow.media.config.MediaClientConfiguration
import com.meow.media.config.MediaProperties
import kotlin.test.assertIs
import kotlin.test.assertFailsWith
import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Configuration

class NoopMediaClientTest {

    private val contextRunner = ApplicationContextRunner()
        .withUserConfiguration(TestConfig::class.java, MediaClientConfiguration::class.java)

    @Test
    fun `uses noop media client when disabled by default`() {
        contextRunner.run { context ->
            val client = context.getBean(MediaClient::class.java)

            assertIs<NoopMediaClient>(client)
        }
    }

    @Test
    fun `uses socket proto media client when enabled`() {
        contextRunner
            .withPropertyValues("meow.media.enabled=true")
            .run { context ->
                val client = context.getBean(MediaClient::class.java)

                assertIs<SocketMediaClient>(client)
            }
    }

    @Test
    fun `submit throws disabled exception without touching socket`() {
        contextRunner.run { context ->
            val client = context.getBean(MediaClient::class.java)

            assertFailsWith<MediaClientDisabledException> {
                client.submitPipeline(command())
            }
        }
    }

    private fun command(): SubmitMediaPipelineCommand {
        return SubmitMediaPipelineCommand(
            pipelineId = "media-video-501-test",
            videoId = 501,
            sourceObject = MediaObjectRef(bucket = "private", key = "videos/501/raw/source.mp4"),
            outputObject = MediaOutputRef(bucket = "public", prefix = "videos/501/"),
            stages = emptyList(),
        )
    }

    @Configuration
    @EnableConfigurationProperties(MediaProperties::class)
    class TestConfig
}
