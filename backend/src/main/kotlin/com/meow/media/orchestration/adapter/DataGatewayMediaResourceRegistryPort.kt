package com.meow.media.orchestration.adapter

import com.meow.gateway.DataGateway
import com.meow.gateway.transaction.UpsertMediaOutputResourceCommand
import com.meow.gateway.transaction.upsertMediaOutputResource
import com.meow.media.orchestration.dto.UpsertMediaResourceCommand
import com.meow.media.orchestration.port.MediaResourceRegistryPort

class DataGatewayMediaResourceRegistryPort(
    private val dataGateway: DataGateway,
) : MediaResourceRegistryPort {
    override fun upsertReadyResource(command: UpsertMediaResourceCommand) {
        dataGateway.transaction.upsertMediaOutputResource(
            UpsertMediaOutputResourceCommand(
                url = command.url,
                resourceType = command.resourceType,
                ownerType = command.ownerType,
                ownerId = command.ownerId,
                visibility = command.visibility,
                status = command.status,
                contentType = command.contentType,
                createdBy = command.createdBy,
            )
        )
    }
}
