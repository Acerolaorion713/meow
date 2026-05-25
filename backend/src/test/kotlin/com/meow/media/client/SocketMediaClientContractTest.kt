package com.meow.media.client

import com.meow.media.client.dto.MediaObjectRef
import com.meow.media.client.dto.MediaOutputRef
import com.meow.media.client.dto.MediaStagePlan
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.frame.MediaFrameCodec
import com.meow.media.config.MediaProperties
import com.meow.media.pipeline.MediaPipelineStatus
import com.meow.media.proto.MediaRpcRequest
import com.meow.media.proto.MediaRpcResponse
import com.meow.media.proto.SubmitPipelineResponse
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.Channels
import java.nio.channels.ServerSocketChannel
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.io.path.exists
import kotlin.test.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir

@EnabledOnOs(OS.LINUX)
class SocketMediaClientContractTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `submitPipeline exchanges a framed protobuf request over unix domain socket`() {
        val socketPath = tempDir.resolve("media.sock")
        val codec = MediaFrameCodec()
        val ready = CountDownLatch(1)
        val executor = Executors.newSingleThreadExecutor()
        val server = executor.submit<MediaRpcRequest> {
            if (socketPath.exists()) {
                Files.delete(socketPath)
            }
            ServerSocketChannel.open(StandardProtocolFamily.UNIX).use { serverChannel ->
                serverChannel.bind(UnixDomainSocketAddress.of(socketPath))
                ready.countDown()
                serverChannel.accept().use { channel ->
                    val request = MediaRpcRequest.parseFrom(codec.decode(Channels.newInputStream(channel)))
                    assertEquals("submit_pipeline", request.operation)
                    assertEquals("pipeline-uds", request.submitPipeline.plan.pipelineId)

                    val response = MediaRpcResponse.newBuilder()
                        .setRequestId(request.requestId)
                        .setOk(true)
                        .setSubmitPipeline(
                            SubmitPipelineResponse.newBuilder()
                                .setPipelineId(request.submitPipeline.plan.pipelineId)
                                .setStatus("PIPELINE_STATUS_QUEUED")
                                .build()
                        )
                        .build()
                    val output = Channels.newOutputStream(channel)
                    output.write(codec.encode(response.toByteArray()))
                    output.flush()
                    request
                }
            }
        }
        try {
            ready.await(5, TimeUnit.SECONDS)
            val client = SocketMediaClient(
                MediaProperties(
                    enabled = true,
                    socketPath = socketPath.toString(),
                    connectTimeoutMs = 1000,
                    readTimeoutMs = 5000,
                )
            )

            val result = client.submitPipeline(command())

            assertEquals("pipeline-uds", result.pipelineId)
            assertEquals(MediaPipelineStatus.QUEUED, result.status)
            assertEquals("submit_pipeline", server.get(5, TimeUnit.SECONDS).operation)
        } finally {
            executor.shutdownNow()
        }
    }

    private fun command() = SubmitMediaPipelineCommand(
        pipelineId = "pipeline-uds",
        videoId = 501,
        sourceObject = MediaObjectRef(bucket = "private", key = "videos/501/raw/source.mp4"),
        outputObject = MediaOutputRef(bucket = "public", prefix = "videos/501/"),
        stages = listOf(
            MediaStagePlan(
                stageId = "pipeline-uds-prepare_workspace",
                stageType = "prepare_workspace",
            )
        ),
    )
}
