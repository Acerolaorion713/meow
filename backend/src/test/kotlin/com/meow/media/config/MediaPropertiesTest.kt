package com.meow.media.config

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Configuration

class MediaPropertiesTest {

    private val contextRunner = ApplicationContextRunner()
        .withUserConfiguration(TestConfig::class.java)

    @Test
    fun `loads default media properties`() {
        contextRunner.run { context ->
            val properties = context.getBean(MediaProperties::class.java)

            assertFalse(properties.enabled)
            assertEquals(".runtime/sockets/media.sock", properties.socketPath)
            assertEquals(4194304, properties.maxFrameBytes)
        }
    }

    @Test
    fun `binds custom media properties`() {
        contextRunner
            .withPropertyValues(
                "meow.media.enabled=true",
                "meow.media.socket-path=/tmp/meow-media.sock",
                "meow.media.connect-timeout-ms=2500",
                "meow.media.read-timeout-ms=45000",
                "meow.media.max-frame-bytes=1024",
            )
            .run { context ->
                val properties = context.getBean(MediaProperties::class.java)

                assertEquals(true, properties.enabled)
                assertEquals("/tmp/meow-media.sock", properties.socketPath)
                assertEquals(2500, properties.connectTimeoutMs)
                assertEquals(45000, properties.readTimeoutMs)
                assertEquals(1024, properties.maxFrameBytes)
            }
    }

    @Test
    fun `rejects non positive media timeouts and frame size`() {
        contextRunner
            .withPropertyValues("meow.media.connect-timeout-ms=0")
            .run { context ->
                assertNotNull(context.startupFailure)
            }

        contextRunner
            .withPropertyValues("meow.media.read-timeout-ms=0")
            .run { context ->
                assertNotNull(context.startupFailure)
            }

        contextRunner
            .withPropertyValues("meow.media.max-frame-bytes=0")
            .run { context ->
                assertNotNull(context.startupFailure)
            }
    }

    @Configuration
    @EnableConfigurationProperties(MediaProperties::class)
    class TestConfig
}
