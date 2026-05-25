package com.meow.media.client.frame

import com.meow.media.client.exception.MediaFrameException
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.jupiter.api.Test

class MediaFrameCodecTest {

    @Test
    fun `encode writes big endian length header`() {
        val encoded = MediaFrameCodec(maxFrameBytes = 1024).encode(byteArrayOf(1, 2, 3))

        assertEquals(3, ByteBuffer.wrap(encoded.take(4).toByteArray()).int)
        assertContentEquals(byteArrayOf(1, 2, 3), encoded.drop(4).toByteArray())
    }

    @Test
    fun `decode restores encoded payload`() {
        val codec = MediaFrameCodec(maxFrameBytes = 1024)
        val payload = "hello-media".toByteArray()

        val decoded = codec.decode(ByteArrayInputStream(codec.encode(payload)))

        assertContentEquals(payload, decoded)
    }

    @Test
    fun `empty payload is allowed`() {
        val codec = MediaFrameCodec(maxFrameBytes = 1024)

        val decoded = codec.decode(ByteArrayInputStream(codec.encode(ByteArray(0))))

        assertEquals(0, decoded.size)
    }

    @Test
    fun `rejects payload larger than max frame bytes`() {
        val codec = MediaFrameCodec(maxFrameBytes = 2)

        assertFailsWith<MediaFrameException> {
            codec.encode(byteArrayOf(1, 2, 3))
        }
    }

    @Test
    fun `rejects declared length larger than max frame bytes`() {
        val frame = ByteBuffer.allocate(4).putInt(3).array()

        assertFailsWith<MediaFrameException> {
            MediaFrameCodec(maxFrameBytes = 2).decode(ByteArrayInputStream(frame))
        }
    }

    @Test
    fun `rejects incomplete payload`() {
        val incomplete = ByteBuffer.allocate(6)
            .putInt(4)
            .put(byteArrayOf(1, 2))
            .array()

        assertFailsWith<MediaFrameException> {
            MediaFrameCodec(maxFrameBytes = 1024).decode(ByteArrayInputStream(incomplete))
        }
    }
}
