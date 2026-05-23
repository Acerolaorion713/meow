package com.meow.resource.service

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.BusinessException
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.Tutorials
import com.meow.content.entity.Videos
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.dto.SignedCredentialResponse
import com.meow.credential.service.CredentialService
import com.meow.gateway.internal.mapper.content.ResourceUploadSessionsMapper
import com.meow.gateway.internal.mapper.content.ResourcesMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideoTracksMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.resource.dto.CreateUploadSessionRequest
import com.meow.resource.dto.StorageObjectHead
import com.meow.security.LoginUser
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase

@SpringBootTest
@ActiveProfiles("test")
@Sql(
    scripts = [TestSql.IDENTITY_SCHEMA, TestSql.CONTENT_SCHEMA, TestSql.RECORD_SCHEMA, TestSql.STORAGE_SCHEMA, TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP, TestSql.STORAGE_CLEANUP],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
)
@Sql(scripts = [TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP, TestSql.STORAGE_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class ResourceServiceTest {
    @Autowired private lateinit var resourceService: ResourceService
    @Autowired private lateinit var authTestDataFactory: AuthTestDataFactory
    @Autowired private lateinit var communityTestDataFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper
    @Autowired private lateinit var videosMapper: VideosMapper
    @Autowired private lateinit var videoTracksMapper: VideoTracksMapper
    @Autowired private lateinit var resourcesMapper: ResourcesMapper
    @Autowired private lateinit var uploadSessionsMapper: ResourceUploadSessionsMapper

    @MockBean private lateinit var storageHeadClient: StorageHeadClient
    @MockBean private lateinit var credentialService: CredentialService

    @AfterEach
    fun clearSecurity() {
        SecurityContextHolder.clearContext()
    }

    @org.junit.jupiter.api.BeforeEach
    fun mockCredential() {
        `when`(credentialService.issueResourceCredential(anyCredentialRequest()))
            .thenReturn(SignedCredentialResponse("write-token", java.time.Instant.now().plusSeconds(900).epochSecond, "test-key"))
    }

    @Test
    fun createSourceVideoUploadSessionShouldCreatePrimaryVideoAndStableResource() {
        val ids = seedTutorial()
        login(ids.userId)

        val session = resourceService.createUploadSession(
            CreateUploadSessionRequest(
                resourceType = "VIDEO",
                ownerType = "TUTORIAL",
                ownerId = ids.tutorialId,
                purpose = "upload_source_video",
                fileName = "Source.MP4",
                contentType = "video/mp4",
                sizeBytes = 100,
                sha256 = "abc",
            )
        )

        val tutorial = tutorialsMapper.findById(ids.tutorialId)
        val video = videosMapper.findById(session.ownerId)
        val resource = resourcesMapper.findByUrl(session.uploadUrl)
        assertThat(tutorial?.primaryVideoId).isEqualTo(session.ownerId)
        assertThat(video?.status).isEqualTo("CREATED")
        assertThat(session.uploadUrl).isEqualTo("/file/private/videos/${session.ownerId}/raw/source.mp4")
        assertThat(resource?.status).isEqualTo("CREATED")
        assertThat(uploadSessionsMapper.findById(session.uploadSessionId)?.resourceId).isEqualTo(resource?.id)
    }

    @Test
    fun completeSourceVideoUploadShouldMarkResourceReadyAndVideoUploadedOnly() {
        val ids = seedTutorial()
        login(ids.userId)
        val session = resourceService.createUploadSession(sourceRequest(ids.tutorialId, sizeBytes = 100, sha256 = "abc"))
        `when`(storageHeadClient.head(session.uploadUrl)).thenReturn(StorageObjectHead(100, "abc", "video/mp4"))

        val completed = resourceService.completeUploadSession(session.uploadSessionId)

        val video = videosMapper.findById(session.ownerId)
        val resource = resourcesMapper.findByUrl(session.uploadUrl)
        assertThat(completed.status).isEqualTo("COMPLETED")
        assertThat(resource?.status).isEqualTo("READY")
        assertThat(resource?.sizeBytes).isEqualTo(100)
        assertThat(video?.status).isEqualTo("UPLOADED")
        assertThat(video?.sourceUrl).isEqualTo(session.uploadUrl)
        assertThat(video?.playbackUrl).isNull()
    }

    @Test
    fun createAndCompleteSubtitleUploadShouldOnlyUploadRawSubtitle() {
        val ids = seedTutorialWithUploadedVideo()
        login(ids.userId)
        val session = resourceService.createUploadSession(
            CreateUploadSessionRequest(
                resourceType = "SUBTITLE",
                ownerType = "VIDEO",
                ownerId = ids.videoId,
                purpose = "upload_subtitle",
                fileName = "zh.srt",
                contentType = "application/x-subrip",
                sizeBytes = 50,
                sha256 = "def",
                metadata = mapOf("language" to "zh", "format" to "srt", "label" to "Chinese"),
            )
        )
        `when`(storageHeadClient.head(session.uploadUrl)).thenReturn(StorageObjectHead(50, "def", "application/x-subrip"))

        resourceService.completeUploadSession(session.uploadSessionId)

        val track = videoTracksMapper.listByVideoId(ids.videoId).single()
        assertThat(session.uploadUrl).isEqualTo("/file/private/videos/${ids.videoId}/raw/subtitles/zh.srt")
        assertThat(track.kind).isEqualTo("SUBTITLE")
        assertThat(track.status).isEqualTo("UPLOADED")
        assertThat(track.rawUrl).isEqualTo(session.uploadUrl)
        assertThat(track.vttUrl).isNull()
    }

    @Test
    fun completeUploadShouldRejectSizeAndShaMismatch() {
        val ids = seedTutorial()
        login(ids.userId)
        val sizeSession = resourceService.createUploadSession(sourceRequest(ids.tutorialId, sizeBytes = 100, sha256 = "abc"))
        `when`(storageHeadClient.head(sizeSession.uploadUrl)).thenReturn(StorageObjectHead(99, "abc", "video/mp4"))
        val sizeError = assertThrows<BusinessException> { resourceService.completeUploadSession(sizeSession.uploadSessionId) }

        val shaSession = resourceService.createUploadSession(sourceRequest(ids.tutorialId, sizeBytes = 100, sha256 = "abc"))
        `when`(storageHeadClient.head(shaSession.uploadUrl)).thenReturn(StorageObjectHead(100, "zzz", "video/mp4"))
        val shaError = assertThrows<BusinessException> { resourceService.completeUploadSession(shaSession.uploadSessionId) }

        assertThat(sizeError.code).isEqualTo(40934)
        assertThat(shaError.code).isEqualTo(40935)
    }

    private fun sourceRequest(tutorialId: Long, sizeBytes: Long, sha256: String) = CreateUploadSessionRequest(
        resourceType = "VIDEO",
        ownerType = "TUTORIAL",
        ownerId = tutorialId,
        purpose = "upload_source_video",
        fileName = "source.mp4",
        contentType = "video/mp4",
        sizeBytes = sizeBytes,
        sha256 = sha256,
    )

    private fun seedTutorial(): SeedIds {
        val unique = System.nanoTime().toString()
        val user = authTestDataFactory.createUserWithPassword("resource_$unique", "Resource", "resource_$unique@test.com", "123456")
        val community = communityTestDataFactory.createCommunity("Resource $unique", "resource-$unique", user.id!!)
        val tutorial = Tutorials(communityId = community.id!!, authorUserId = user.id!!, title = "Resource Tutorial")
        tutorialsMapper.insert(tutorial)
        return SeedIds(user.id!!, tutorial.id!!, 0)
    }

    private fun seedTutorialWithUploadedVideo(): SeedIds {
        val ids = seedTutorial()
        val video = Videos(tutorialId = ids.tutorialId, sourceUrl = "/file/private/videos/x/source.mp4", status = "UPLOADED")
        videosMapper.insert(video)
        tutorialsMapper.updatePrimaryVideo(ids.tutorialId, video.id!!)
        return ids.copy(videoId = video.id!!)
    }

    private fun login(userId: Long, role: String = "USER") {
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(LoginUser(userId, "test", role), null, emptyList())
    }

    private fun anyCredentialRequest(): IssueResourceCredentialRequest =
        org.mockito.ArgumentMatchers.any(IssueResourceCredentialRequest::class.java)
            ?: IssueResourceCredentialRequest("oss:PutObject", "private", "dummy", "1", "upload_source_video")

    private data class SeedIds(val userId: Long, val tutorialId: Long, val videoId: Long)
}
