package com.meow.oss.service

import com.meow.oss.config.StorageProperties
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class StorageGcScheduler(
    private val storageService: StorageService,
    private val storageProperties: StorageProperties,
) {

    @Scheduled(
        fixedDelayString = "\${meow.storage.local.gc-fixed-delay-seconds:21600}000",
        initialDelayString = "\${meow.storage.local.gc-initial-delay-seconds:600}000",
    )
    fun run() {
        if (!storageProperties.gcEnabled) {
            return
        }
        storageService.runGarbageCollector()
    }
}
