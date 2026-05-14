package com.meow.oss.service.impl

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class StorageFileMoveTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `moveAtomicallyOrReplace publishes source to target`() {
        val source = tempDir.resolve("manifest.tmp")
        val target = tempDir.resolve("manifest.json")
        Files.writeString(source, """{"fileHash":"abc","totalSize":3}""")

        moveAtomicallyOrReplace(source, target)

        assertFalse(Files.exists(source))
        assertTrue(Files.exists(target))
        assertEquals("""{"fileHash":"abc","totalSize":3}""", Files.readString(target))
    }
}
