package com.meow.oss.stress

import com.meow.oss.integration.LargeFileTestSupport
import com.meow.oss.integration.StorageIntegrationTestSupport
import com.meow.oss.service.StorageService
import java.nio.file.Files
import java.nio.file.Path
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assumptions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

@Tag("stress")
class StorageLargeFileStreamingStressTest : StorageIntegrationTestSupport() {

    @Autowired
    private lateinit var storageService: StorageService

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldStreamUploadLargeFileAndVerifyMetadata() {
        val gibSizes = LargeFileTestSupport.resolveLargeFileGibs()
        Assumptions.assumeTrue(
            gibSizes.isNotEmpty(),
            "Set -Doss.largeFileGibs=1,5,10 or OSS_LARGE_FILE_GIBS to enable streaming large-file stress tests.",
        )

        gibSizes.forEach { gib ->
            val sizeBytes = LargeFileTestSupport.gibToBytes(gib)
            val key = "stress/large/stream-${gib}g.bin"
            val tempFile = LargeFileTestSupport.createSparseFile(storageTempPath, sizeBytes)

            val start = System.nanoTime()
            Files.newInputStream(tempFile).use { input ->
                storageService.putObject("public", key, input, "application/octet-stream", sizeBytes)
            }
            val elapsedNs = System.nanoTime() - start

            val meta = objectMetaDataMapper.findByBucketAndKey("public", key)
            assertThat(meta).isNotNull
            assertThat(meta!!.size).isEqualTo(sizeBytes)

            val storedPath = Path.of(meta.physicalPath)
            assertThat(Files.exists(storedPath)).isTrue()
            assertThat(Files.size(storedPath)).isEqualTo(sizeBytes)

            val throughputMb = sizeBytes / 1024.0 / 1024.0
            val seconds = elapsedNs / 1_000_000_000.0
            val mbps = if (seconds > 0) throughputMb / seconds else 0.0
            println("[stress][stream-upload] size_gib=$gib size_mb=$throughputMb seconds=$seconds mb_s=$mbps")

            Files.deleteIfExists(tempFile)
        }
    }
}
