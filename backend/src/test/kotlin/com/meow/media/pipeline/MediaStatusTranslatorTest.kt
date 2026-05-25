package com.meow.media.pipeline

import com.meow.media.client.exception.MediaClientException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.jupiter.api.Test

class MediaStatusTranslatorTest {

    @Test
    fun `maps proto names to backend statuses`() {
        assertEquals(MediaPipelineStatus.QUEUED, MediaStatusTranslator.fromProtoName("PIPELINE_STATUS_QUEUED"))
        assertEquals(MediaPipelineStatus.RUNNING, MediaStatusTranslator.fromProtoName("PIPELINE_STATUS_RUNNING"))
        assertEquals(MediaPipelineStatus.SUCCEEDED, MediaStatusTranslator.fromProtoName("PIPELINE_STATUS_SUCCEEDED"))
        assertEquals(MediaPipelineStatus.FAILED, MediaStatusTranslator.fromProtoName("PIPELINE_STATUS_FAILED"))
        assertEquals(MediaPipelineStatus.CANCELED, MediaStatusTranslator.fromProtoName("PIPELINE_STATUS_CANCELED"))
    }

    @Test
    fun `maps media status to video status`() {
        assertEquals("PROCESSING", MediaStatusTranslator.toVideoStatus(MediaPipelineStatus.QUEUED))
        assertEquals("PROCESSING", MediaStatusTranslator.toVideoStatus(MediaPipelineStatus.RUNNING))
        assertEquals("READY", MediaStatusTranslator.toVideoStatus(MediaPipelineStatus.SUCCEEDED))
        assertEquals("FAILED", MediaStatusTranslator.toVideoStatus(MediaPipelineStatus.FAILED))
        assertEquals("FAILED", MediaStatusTranslator.toVideoStatus(MediaPipelineStatus.CANCELED))
    }

    @Test
    fun `maps canceled to media pipeline canceled`() {
        assertEquals("CANCELED", MediaStatusTranslator.toMediaPipelineDbStatus(MediaPipelineStatus.CANCELED))
        assertEquals("FAILED", MediaStatusTranslator.toVideoStatus(MediaPipelineStatus.CANCELED))
    }

    @Test
    fun `unknown status throws when mapping to business state`() {
        assertFailsWith<MediaClientException> {
            MediaStatusTranslator.fromProtoName("PIPELINE_STATUS_NOT_REAL")
        }
        assertFailsWith<MediaClientException> {
            MediaStatusTranslator.toVideoStatus(MediaPipelineStatus.UNKNOWN)
        }
    }
}
