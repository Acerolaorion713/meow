package com.meow.media.client

import com.meow.media.client.frame.MediaFrameCodec
import com.meow.media.client.frame.MediaFrameRpcClient
import com.meow.media.config.MediaProperties

class SocketMediaClient(
    properties: MediaProperties,
    mapper: MediaProtoMapper = MediaProtoMapper(),
) : ProtoMediaClient(
    transport = MediaFrameRpcClient(
        socketPath = properties.socketPath,
        codec = MediaFrameCodec(properties.maxFrameBytes),
        connectTimeoutMs = properties.connectTimeoutMs,
        readTimeoutMs = properties.readTimeoutMs,
    ),
    mapper = mapper,
)
