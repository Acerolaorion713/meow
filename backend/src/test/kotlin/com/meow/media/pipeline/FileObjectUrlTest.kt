package com.meow.media.pipeline

import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.jupiter.api.Test

class FileObjectUrlTest {

    @Test
    fun `parses regular file object url`() {
        val parsed = FileObjectUrl.parse("/file/private/videos/501/raw/source.mp4")

        assertEquals("private", parsed.bucket)
        assertEquals("videos/501/raw/source.mp4", parsed.key)
        assertEquals("/file/private/videos/501/raw/source.mp4", parsed.toPath())
    }

    @Test
    fun `parses output prefix url`() {
        val parsed = FileObjectUrl.parse("/file/public/videos/501/")

        assertEquals("public", parsed.bucket)
        assertEquals("videos/501/", parsed.key)
        assertEquals("/file/public/videos/501/", parsed.toPath())
    }

    @Test
    fun `rejects internal file url`() {
        assertFailsWith<IllegalArgumentException> {
            FileObjectUrl.parse("/internal/file/private/videos/501/raw/source.mp4")
        }
    }

    @Test
    fun `rejects external url`() {
        assertFailsWith<IllegalArgumentException> {
            FileObjectUrl.parse("http://example.com/file/private/a")
        }
    }

    @Test
    fun `rejects missing key`() {
        assertFailsWith<IllegalArgumentException> {
            FileObjectUrl.parse("/file/private")
        }
    }

    @Test
    fun `rejects blank bucket`() {
        assertFailsWith<IllegalArgumentException> {
            FileObjectUrl.parse("/file//a")
        }
    }

    @Test
    fun `rejects blank key`() {
        assertFailsWith<IllegalArgumentException> {
            FileObjectUrl.parse("/file/private/")
        }
    }
}
