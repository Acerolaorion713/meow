package com.meow.oss.integration

import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.Path

object LargeFileTestSupport {
    private val allowedGibs = setOf(1L, 5L, 10L)

    fun resolveLargeFileGibs(): List<Long> {
        val raw = System.getProperty("oss.largeFileGibs")
            ?: System.getenv("OSS_LARGE_FILE_GIBS")
            ?: System.getProperty("oss.largeFileGib")
            ?: System.getenv("OSS_LARGE_FILE_GIB")
            ?: ""
        return raw.split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it in allowedGibs }
            .distinct()
    }

    fun gibToBytes(gib: Long): Long = gib * 1024L * 1024L * 1024L

    fun createSparseFile(tempDir: String, sizeBytes: Long): Path {
        val baseDir = Path.of(tempDir)
        Files.createDirectories(baseDir)
        val file = Files.createTempFile(baseDir, "stream-", ".bin")
        RandomAccessFile(file.toFile(), "rw").use { handle ->
            handle.setLength(sizeBytes)
        }
        return file
    }
}
