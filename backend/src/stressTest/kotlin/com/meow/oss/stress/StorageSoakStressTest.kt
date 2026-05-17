package com.meow.oss.stress

import com.meow.oss.integration.StorageIntegrationTestSupport
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("stress")
class StorageSoakStressTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldSustainRepeatedUploadDownloadDeleteCycles() {
        val accessToken = createAccessToken("stress_soak")

        repeat(30) { i ->
            val key = "stress/soak/$i.txt"
            val token = createWriteToken(accessToken, "public", key)
            val deleteToken = createWriteToken(accessToken, "public", key, "oss:DeleteObject")
            val payload = "soak-payload-$i"
            val file = MockMultipartFile("file", "soak.txt", MediaType.TEXT_PLAIN_VALUE, payload.toByteArray())

            mockMvc.perform(
                multipart("/file/public/$key")
                    .file(file)
                    .with { request -> request.method = "PUT"; request }
                    .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                    .header("X-Write-Token", token),
            ).andExpect(status().isOk)

            val download = mockMvc.perform(get("/file/public/$key"))
                .andExpect(request().asyncStarted())
                .andReturn()
            mockMvc.perform(asyncDispatch(download)).andExpect(status().isOk)

            mockMvc.perform(
                delete("/file/public/$key")
                    .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken))
                    .header("X-Write-Token", deleteToken),
            ).andExpect(status().isOk)
        }
    }
}
