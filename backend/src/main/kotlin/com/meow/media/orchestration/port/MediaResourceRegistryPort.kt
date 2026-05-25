package com.meow.media.orchestration.port

import com.meow.media.orchestration.dto.UpsertMediaResourceCommand

interface MediaResourceRegistryPort {
    fun upsertReadyResource(command: UpsertMediaResourceCommand)
}
