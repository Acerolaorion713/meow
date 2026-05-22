package com.meow.media.pipeline

import com.meow.media.client.exception.MediaClientException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.jupiter.api.Test

class MediaStatusMapperTest {

    @Test
    fun `maps proto names to backend statuses`() {
        assertEquals(MediaPipelineStatus.QUEUED, MediaStatusMapper.fromProtoName("PIPELINE_STATUS_QUEUED"))
        assertEquals(MediaPipelineStatus.RUNNING, MediaStatusMapper.fromProtoName("PIPELINE_STATUS_RUNNING"))
        assertEquals(MediaPipelineStatus.SUCCEEDED, MediaStatusMapper.fromProtoName("PIPELINE_STATUS_SUCCEEDED"))
        assertEquals(MediaPipelineStatus.FAILED, MediaStatusMapper.fromProtoName("PIPELINE_STATUS_FAILED"))
        assertEquals(MediaPipelineStatus.CANCELED, MediaStatusMapper.fromProtoName("PIPELINE_STATUS_CANCELED"))
    }

    @Test
    fun `maps media status to video status`() {
        assertEquals("PROCESSING", MediaStatusMapper.toVideoStatus(MediaPipelineStatus.QUEUED))
        assertEquals("PROCESSING", MediaStatusMapper.toVideoStatus(MediaPipelineStatus.RUNNING))
        assertEquals("READY", MediaStatusMapper.toVideoStatus(MediaPipelineStatus.SUCCEEDED))
        assertEquals("FAILED", MediaStatusMapper.toVideoStatus(MediaPipelineStatus.FAILED))
        assertEquals("FAILED", MediaStatusMapper.toVideoStatus(MediaPipelineStatus.CANCELED))
    }

    @Test
    fun `maps canceled to media pipeline canceled`() {
        assertEquals("CANCELED", MediaStatusMapper.toMediaPipelineDbStatus(MediaPipelineStatus.CANCELED))
        assertEquals("FAILED", MediaStatusMapper.toVideoStatus(MediaPipelineStatus.CANCELED))
    }

    @Test
    fun `unknown status throws when mapping to business state`() {
        assertFailsWith<MediaClientException> {
            MediaStatusMapper.fromProtoName("PIPELINE_STATUS_NOT_REAL")
        }
        assertFailsWith<MediaClientException> {
            MediaStatusMapper.toVideoStatus(MediaPipelineStatus.UNKNOWN)
        }
    }
}
