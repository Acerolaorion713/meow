package com.meow.media.client.frame

import com.meow.media.client.exception.MediaUnavailableException
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.Channels
import java.nio.channels.SocketChannel
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

class MediaFrameRpcClient(
    private val socketPath: String,
    private val codec: MediaFrameCodec = MediaFrameCodec(),
    private val connectTimeoutMs: Long = 1000,
    private val readTimeoutMs: Long = 30000,
) : MediaFrameTransport {
    override fun request(payload: ByteArray): ByteArray {
        val executor = Executors.newSingleThreadExecutor()
        try {
            val future = executor.submit(Callable { requestBlocking(payload) })
            return future.get(connectTimeoutMs + readTimeoutMs, TimeUnit.MILLISECONDS)
        } catch (ex: TimeoutException) {
            throw MediaUnavailableException(
                "Media socket request timed out after ${Duration.ofMillis(connectTimeoutMs + readTimeoutMs).toMillis()}ms",
                ex,
            )
        } catch (ex: Exception) {
            if (ex is MediaUnavailableException) {
                throw ex
            }
            throw MediaUnavailableException("Media socket request failed", ex)
        } finally {
            executor.shutdownNow()
        }
    }

    private fun requestBlocking(payload: ByteArray): ByteArray {
        try {
            SocketChannel.open(StandardProtocolFamily.UNIX).use { channel ->
                channel.connect(UnixDomainSocketAddress.of(Path.of(socketPath)))
                val output = Channels.newOutputStream(channel)
                output.write(codec.encode(payload))
                output.flush()
                val input = Channels.newInputStream(channel)
                return codec.decode(input)
            }
        } catch (ex: Exception) {
            throw MediaUnavailableException("Unable to call Media socket at $socketPath", ex)
        }
    }
}
