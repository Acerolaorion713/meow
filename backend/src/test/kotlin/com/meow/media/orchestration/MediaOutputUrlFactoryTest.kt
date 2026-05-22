package com.meow.media.orchestration

import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.jupiter.api.Test

class MediaOutputUrlFactoryTest {
    private val factory = MediaOutputUrlFactory()

    @Test
    fun `builds canonical public media output urls`() {
        assertEquals("/file/public/videos/501/", factory.outputPrefixUrl(501))
        assertEquals("/file/public/videos/501/hls/master.m3u8", factory.playbackUrl(501))
        assertEquals("/file/public/videos/501/poster/cover.jpg", factory.posterUrl(501))
        assertEquals("/file/public/videos/501/subtitles/zh-Hans_1.vtt", factory.vttUrl(501, "zh-Hans_1"))
    }

    @Test
    fun `rejects invalid video id and subtitle language`() {
        assertFailsWith<IllegalArgumentException> {
            factory.outputPrefixUrl(0)
        }
        assertFailsWith<IllegalArgumentException> {
            factory.vttUrl(501, "../zh")
        }
        assertFailsWith<IllegalArgumentException> {
            factory.vttUrl(501, "zh/cn")
        }
        assertFailsWith<IllegalArgumentException> {
            factory.vttUrl(501, "zh.cn")
        }
    }
}
