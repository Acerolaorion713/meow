package com.meow.media.client.frame

interface MediaFrameTransport {
    fun request(payload: ByteArray): ByteArray
}
