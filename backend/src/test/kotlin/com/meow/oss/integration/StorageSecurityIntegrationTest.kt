package com.meow.oss.integration

import com.meow.common.exception.ApiErrorCodes
import java.util.Base64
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("ci")
class StorageSecurityIntegrationTest : StorageIntegrationTestSupport() {

    @BeforeEach
    fun beforeEach() {
        cleanStorageDirectories()
    }

    @AfterEach
    fun afterEach() {
        cleanStorageDirectories()
    }

    @Test
    fun shouldSupportPrivateReadBySignature() {
        val accessToken = createAccessToken("storage_user_private")
        val key = "secret/hello.txt"
        val writeToken = createWriteToken(accessToken, "private", key)

        val uploadFile = MockMultipartFile("file", "hello.txt", MediaType.TEXT_PLAIN_VALUE, "private-data".toByteArray())

        mockMvc.perform(
            multipart("/file/private/$key")
                .file(uploadFile)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(writeToken)),
        ).andExpect(status().isOk)

        mockMvc.perform(get("/file/private/$key"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_MISSING))

        val (expires, sign) = createReadSignature(accessToken, "private", key)

        val privateDownloadResult = mockMvc.perform(
            get("/file/private/$key")
                .param("expires", expires.toString())
                .param("sign", sign),
        ).andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(privateDownloadResult))
            .andExpect(status().isOk)
            .andExpect(content().string("private-data"))
    }

    @Test
    fun shouldRejectInvalidWriteTokenAndExpiredPrivateSignature() {
        val accessToken = createAccessToken("storage_user_invalid_token")
        val key = "secure/check.txt"
        val validWriteToken = createWriteToken(accessToken, "private", key)

        val uploadFile = MockMultipartFile("file", "check.txt", MediaType.TEXT_PLAIN_VALUE, "security-data".toByteArray())

        mockMvc.perform(
            multipart("/file/private/$key")
                .file(uploadFile)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer("bad.token")),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_INVALID))

        mockMvc.perform(
            multipart("/file/private/$key")
                .file(uploadFile)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(validWriteToken)),
        ).andExpect(status().isOk)

        val (_, sign) = createReadSignature(accessToken, "private", key)

        mockMvc.perform(get("/file/private/$key").param("expires", "1").param("sign", sign))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_EXPIRED))
    }

    @Test
    fun shouldRejectLegacyOrUserAuthorizationForFileWrite() {
        val accessToken = createAccessToken("storage_user_header_reject")
        val key = "secure/reject-header.txt"
        val writeToken = createWriteToken(accessToken, "public", key)
        val uploadFile = MockMultipartFile("file", "reject-header.txt", MediaType.TEXT_PLAIN_VALUE, "reject".toByteArray())

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(uploadFile)
                .with { request -> request.method = "PUT"; request }
                .header("X-Write-Token", writeToken),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_MISSING))

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(uploadFile)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_INVALID))

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(uploadFile)
                .with { request -> request.method = "PUT"; request },
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_MISSING))
    }

    @Test
    fun shouldRejectWriteTokenWhenBucketOrKeyDoesNotMatch() {
        val accessToken = createAccessToken("storage_user_token_scope")

        val keyA = "token/a.txt"
        val keyB = "token/b.txt"
        val tokenForA = createWriteToken(accessToken, "public", keyA)
        val tokenForB = createWriteToken(accessToken, "public", keyB)
        val uploadFile = MockMultipartFile("file", "a.txt", MediaType.TEXT_PLAIN_VALUE, "token-check".toByteArray())

        mockMvc.perform(
            multipart("/file/public/$keyB")
                .file(uploadFile)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(tokenForA)),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_INVALID))

        mockMvc.perform(
            multipart("/file/private/$keyA")
                .file(uploadFile)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(tokenForA)),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_INVALID))

        val declaredContent = "part-data".toByteArray()
        val initiateResult = mockMvc.perform(
            post("/file/public/$keyA")
                .param("uploads", "1")
            .param("totalSize", declaredContent.size.toString())
            .param("fileHash", sha256Hex(declaredContent))
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(tokenForA)),
        ).andExpect(status().isOk)
            .andReturn()
        val uploadId = jsonTestUtil.readTree(initiateResult.response.contentAsString).path("data").path("uploadId").asText()

        val partFile = MockMultipartFile("file", "part", MediaType.APPLICATION_OCTET_STREAM_VALUE, "part-data".toByteArray())
        mockMvc.perform(
            multipart("/file/public/$keyB")
                .file(partFile)
                .with { request -> request.method = "PUT"; request }
                .param("uploadId", uploadId)
                .param("partNumber", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(tokenForB)),
        ).andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))
    }

    @Test
    fun shouldRejectRemovedSigningEndpoints() {
        val accessToken = createAccessToken("storage_user_removed_signing")

        mockMvc.perform(
            post("/file/public/a.txt")
                .param("tokenWrite", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isNotFound)

        mockMvc.perform(
            post("/file/private/a.txt")
                .param("signRead", "1")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isNotFound)
    }

    @Test
    fun shouldEnforceDeleteActionScope() {
        val accessToken = createAccessToken("storage_user_delete_scope")
        val key = "secure/delete-scope.txt"
        val putToken = createWriteToken(accessToken, "public", key, "oss:PutObject")
        val deleteToken = createWriteToken(accessToken, "public", key, "oss:DeleteObject")
        val uploadFile = MockMultipartFile("file", "delete-scope.txt", MediaType.TEXT_PLAIN_VALUE, "delete-scope".toByteArray())

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(uploadFile)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(deleteToken)),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_INVALID))

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(uploadFile)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(putToken)),
        ).andExpect(status().isOk)

        mockMvc.perform(
            delete("/file/public/$key")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(putToken)),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_INVALID))

        mockMvc.perform(
            delete("/file/public/$key")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(deleteToken)),
        ).andExpect(status().isOk)
    }

    @Test
    fun shouldRejectReadSignatureWhenKeyOrExpiresTampered() {
        val accessToken = createAccessToken("storage_user_sign_tamper")
        val key = "signed/tamper.txt"
        val writeToken = createWriteToken(accessToken, "private", key)

        val uploadFile = MockMultipartFile("file", "tamper.txt", MediaType.TEXT_PLAIN_VALUE, "tamper-test".toByteArray())
        mockMvc.perform(
            multipart("/file/private/$key")
                .file(uploadFile)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(writeToken)),
        ).andExpect(status().isOk)

        val (expires, sign) = createReadSignature(accessToken, "private", key)

        mockMvc.perform(
            get("/file/private/signed/tamper-other.txt")
                .param("expires", expires.toString())
                .param("sign", sign),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_INVALID))

        mockMvc.perform(
            get("/file/private/$key")
                .param("expires", (expires + 60).toString())
                .param("sign", sign),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_INVALID))

        mockMvc.perform(get("/file/private/$key").param("expires", expires.toString()))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_MISSING))

        mockMvc.perform(get("/file/private/$key").param("sign", sign))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_MISSING))
    }

    @Test
    fun shouldIssueWriteTokenAsJwtWithScopedClaims() {
        val accessToken = createAccessToken("storage_user_jwt")
        val key = "secure/jwt-scope.txt"
        val token = createWriteToken(accessToken, "public", key)

        val parts = token.split('.')
        org.assertj.core.api.Assertions.assertThat(parts).hasSize(3)

        val payloadJson = String(Base64.getUrlDecoder().decode(parts[1]))
        val payload = jsonTestUtil.readTree(payloadJson)

        org.assertj.core.api.Assertions.assertThat(payload.path("bucket").asText()).isEqualTo("public")
        org.assertj.core.api.Assertions.assertThat(payload.path("key").asText()).isEqualTo(key)
        org.assertj.core.api.Assertions.assertThat(payload.path("action").asText()).isEqualTo("oss:PutObject")
        org.assertj.core.api.Assertions.assertThat(payload.path("exp").asLong()).isGreaterThan(0L)
    }

    @Test
    fun shouldRejectGcWhenNotAdmin() {
        val accessToken = createAccessToken("storage_user_gc")

        mockMvc.perform(
            post("/api/storage/admin/gc")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(accessToken)),
        ).andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.FORBIDDEN))
    }

    @Test
    fun shouldAllowInternalMediaTokenAccessForPutGetAndHead() {
        val key = "videos/1111/hls/master.m3u8"
        val token = createMediaInternalToken("public", key, "oss:PutObject")
        val payload = jsonTestUtil.readTree(String(Base64.getUrlDecoder().decode(token.split('.')[1])))
        org.assertj.core.api.Assertions.assertThat(payload.path("action").asText()).isEqualTo("oss:PutObject")
        org.assertj.core.api.Assertions.assertThat(payload.path("bucket").asText()).isEqualTo("public")
        org.assertj.core.api.Assertions.assertThat(payload.path("key").asText()).isEqualTo(key)

        mockMvc.perform(
            put("/internal/file/public/$key")
                .contentType(MediaType.TEXT_PLAIN)
                .content("internal-media")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(token)),
        ).andExpect(status().isOk)

        val getToken = createMediaInternalToken("public", key, "oss:GetObject")
        val getResult = mockMvc.perform(
            get("/internal/file/public/$key")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(getToken)),
        ).andExpect(request().asyncStarted()).andReturn()

        mockMvc.perform(asyncDispatch(getResult))
            .andExpect(status().isOk)
            .andExpect(content().string("internal-media"))

        mockMvc.perform(
            head("/internal/file/public/$key")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(getToken)),
        ).andExpect(status().isOk)
    }

    @Test
    fun shouldRejectInternalAccessWhenAuthorizationMissingOrInvalid() {
        val key = "videos/1111/hls/missing.m3u8"

        mockMvc.perform(
            get("/internal/file/private/$key"),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_MISSING))

        mockMvc.perform(
            get("/internal/file/private/$key")
                .header(HttpHeaders.AUTHORIZATION, "Bearer bad.token"),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_INVALID))
    }

    @Test
    fun shouldRejectInternalAccessWhenActionOrScopeDoesNotMatch() {
        val key = "videos/1111/hls/master.m3u8"
        val putToken = createMediaInternalToken("public", key, "oss:PutObject")
        val getToken = createMediaInternalToken("public", key, "oss:GetObject")
        val wrongBucket = createMediaInternalToken("private", key, "oss:GetObject")
        val wrongKey = createMediaInternalToken("public", "videos/1111/hls/other.m3u8", "oss:GetObject")

        mockMvc.perform(
            get("/internal/file/public/$key")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(putToken)),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_INVALID))

        mockMvc.perform(
            put("/internal/file/public/$key")
                .contentType(MediaType.TEXT_PLAIN)
                .content("scope")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(getToken)),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_INVALID))

        mockMvc.perform(
            get("/internal/file/public/$key")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(wrongBucket)),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_INVALID))

        mockMvc.perform(
            get("/internal/file/public/$key")
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(wrongKey)),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_INVALID))
    }

    @Test
    fun shouldRejectInternalAccessWhenUsingWriteTokenOrReadSignInsteadOfBearer() {
        val key = "videos/1111/hls/master.m3u8"

        mockMvc.perform(
            put("/internal/file/public/$key")
                .contentType(MediaType.TEXT_PLAIN)
                .content("x")
                .header("X-Write-Token", "some-token"),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_MISSING))

        mockMvc.perform(
            get("/internal/file/public/$key")
                .param("expires", "9999999999")
                .param("sign", "not-used"),
        ).andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.ACCESS_TOKEN_MISSING))
    }

    @Test
    fun shouldAllowPublicReadWithoutSignature() {
        val accessToken = createAccessToken("storage_user_public_read")
        val key = "videos/1111/hls/master.m3u8"
        val writeToken = createWriteToken(accessToken, "public", key)
        val uploadFile = MockMultipartFile("file", "master.m3u8", MediaType.TEXT_PLAIN_VALUE, "#EXTM3U".toByteArray())

        mockMvc.perform(
            multipart("/file/public/$key")
                .file(uploadFile)
                .with { request -> request.method = "PUT"; request }
                .header(HttpHeaders.AUTHORIZATION, testTokenHelper.bearer(writeToken)),
        ).andExpect(status().isOk)

        val result = mockMvc.perform(get("/file/public/$key"))
            .andExpect(request().asyncStarted())
            .andReturn()
        mockMvc.perform(asyncDispatch(result))
            .andExpect(status().isOk)
            .andExpect(content().string("#EXTM3U"))
    }
}
