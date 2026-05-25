package com.meow.media.client.frame

import com.meow.media.client.exception.MediaFrameException
import java.io.EOFException
import java.io.InputStream
import java.nio.ByteBuffer

class MediaFrameCodec(
    private val maxFrameBytes: Int = 4 * 1024 * 1024,
) {
    init {
        require(maxFrameBytes > 0) { "maxFrameBytes must be positive" }
    }

    fun encode(payload: ByteArray): ByteArray {
        if (payload.size > maxFrameBytes) {
            throw MediaFrameException("Frame payload exceeds max size: ${payload.size} > $maxFrameBytes")
        }
        return ByteBuffer.allocate(HEADER_BYTES + payload.size)
            .putInt(payload.size)
            .put(payload)
            .array()
    }

    fun decode(input: InputStream): ByteArray {
        val header = readFully(input, HEADER_BYTES, "Incomplete media frame length header")
        val length = ByteBuffer.wrap(header).int
        if (length < 0) {
            throw MediaFrameException("Frame length is negative: $length")
        }
        if (length > maxFrameBytes) {
            throw MediaFrameException("Frame length exceeds max size: $length > $maxFrameBytes")
        }
        return readFully(input, length, "Incomplete media frame payload")
    }

    private fun readFully(input: InputStream, length: Int, errorMessage: String): ByteArray {
        val buffer = ByteArray(length)
        var offset = 0
        try {
            while (offset < length) {
                val read = input.read(buffer, offset, length - offset)
                if (read < 0) {
                    throw EOFException(errorMessage)
                }
                offset += read
            }
        } catch (ex: EOFException) {
            throw MediaFrameException(errorMessage, ex)
        }
        return buffer
    }

    private companion object {
        const val HEADER_BYTES = 4
    }
}
