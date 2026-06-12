package com.meow.media.e2e

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.Tutorials
import com.meow.content.entity.Videos
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.dto.SignedCredentialResponse
import com.meow.credential.service.CredentialService
import com.meow.gateway.internal.mapper.content.ResourcesMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.media.client.MediaClient
import com.meow.media.client.dto.MediaPipelineStatusResult
import com.meow.media.client.dto.SubmitMediaPipelineCommand
import com.meow.media.client.dto.SubmitMediaPipelineResult
import com.meow.media.orchestration.MediaOrchestrationService
import com.meow.media.pipeline.MediaPipelineStatus
import com.meow.resource.dto.CreateUploadSessionRequest
import com.meow.resource.dto.StorageObjectHead
import com.meow.resource.service.ResourceService
import com.meow.resource.service.StorageHeadClient
import com.meow.security.LoginUser
import com.meow.tutorial.authoring.service.TutorialAuthoringService
import com.meow.tutorial.service.TutorialMediaService
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.context.jdbc.Sql.ExecutionPhase

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = ["meow.media.enabled=true"])
@Sql(
    scripts = [TestSql.IDENTITY_SCHEMA, TestSql.CONTENT_SCHEMA, TestSql.RECORD_SCHEMA, TestSql.STORAGE_SCHEMA, TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP, TestSql.STORAGE_CLEANUP],
    executionPhase = ExecutionPhase.BEFORE_TEST_METHOD,
)
@Sql(scripts = [TestSql.IDENTITY_CLEANUP, TestSql.CONTENT_CLEANUP, TestSql.RECORD_CLEANUP, TestSql.STORAGE_CLEANUP], executionPhase = ExecutionPhase.AFTER_TEST_METHOD)
class MediaUploadToWorkspaceE2ETest {
    @Autowired private lateinit var resourceService: ResourceService
    @Autowired private lateinit var tutorialAuthoringService: TutorialAuthoringService
    @Autowired private lateinit var tutorialMediaService: TutorialMediaService
    @Autowired private lateinit var mediaOrchestrationService: MediaOrchestrationService
    @Autowired private lateinit var authTestDataFactory: AuthTestDataFactory
    @Autowired private lateinit var communityTestDataFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper
    @Autowired private lateinit var videosMapper: VideosMapper
    @Autowired private lateinit var resourcesMapper: ResourcesMapper

    @MockBean private lateinit var storageHeadClient: StorageHeadClient
    @MockBean private lateinit var mediaClient: MediaClient
    @MockBean private lateinit var credentialService: CredentialService

    @AfterEach
    fun clearSecurity() {
        SecurityContextHolder.clearContext()
    }

    @org.junit.jupiter.api.BeforeEach
    fun mockCredential() {
        `when`(credentialService.issueResourceCredential(anyCredentialRequest()))
            .thenReturn(SignedCredentialResponse("write-token", java.time.Instant.now().plusSeconds(900).epochSecond, "test-key"))
        `when`(mediaClient.submitPipeline(anySubmitCommand())).thenAnswer { invocation ->
            val command = invocation.getArgument<SubmitMediaPipelineCommand>(0)
            SubmitMediaPipelineResult(command.pipelineId, MediaPipelineStatus.QUEUED, true)
        }
        `when`(mediaClient.getPipelineStatus(anyString())).thenAnswer { invocation ->
            MediaPipelineStatusResult(
                pipelineId = invocation.getArgument(0),
                status = MediaPipelineStatus.SUCCEEDED,
                durationMs = 28433,
                width = 1920,
                height = 1080,
            )
        }
    }

    @Test
    fun uploadCompleteApproveSyncShouldExposePlayableWorkspace() {
        val ids = seedTutorial()
        login(ids.userId, "ADMIN")
        tutorialAuthoringService.putSource(ids.tutorialId, "## Step 1\n[00:00 - 00:01]\nDo it")
        val upload = resourceService.createUploadSession(
            CreateUploadSessionRequest(
                resourceType = "VIDEO",
                ownerType = "TUTORIAL",
                ownerId = ids.tutorialId,
                purpose = "upload_source_video",
                fileName = "source.mp4",
                contentType = "video/mp4",
                sizeBytes = 123,
                sha256 = "sha",
            )
        )
        `when`(storageHeadClient.head(upload.uploadUrl)).thenReturn(StorageObjectHead(123, "sha", "video/mp4"))

        resourceService.completeUploadSession(upload.uploadSessionId)
        assertThat(videosMapper.findById(upload.ownerId)?.status).isEqualTo("UPLOADED")
        val transcode = tutorialAuthoringService.transcode(ids.tutorialId, upload.ownerId)
        assertThat(transcode.status).isEqualTo("PROCESSING")
        mockMediaOutputs(upload.ownerId)
        mediaOrchestrationService.syncPipeline(requireNotNull(transcode.pipelineId))
        assertThat(videosMapper.findById(upload.ownerId)?.status).isEqualTo("READY")
        tutorialAuthoringService.submitReview(ids.tutorialId)

        val approved = tutorialMediaService.approveReview(ids.tutorialId)
        assertThat(approved.videoStatus).isEqualTo("READY")

        val readyVideo = videosMapper.findById(upload.ownerId)
        val workspace = tutorialMediaService.getWorkspace(ids.tutorialId)
        assertThat(readyVideo?.status).isEqualTo("READY")
        assertThat(readyVideo?.playbackUrl).isEqualTo("/file/public/videos/${upload.ownerId}/hls/master.m3u8")
        assertThat(resourcesMapper.findByUrl("/file/public/videos/${upload.ownerId}/hls/master.m3u8")?.status).isEqualTo("READY")
        assertThat(resourcesMapper.findByUrl("/file/public/videos/${upload.ownerId}/poster/cover.jpg")?.status).isEqualTo("READY")
        assertThat(workspace.video?.playbackUrl).isEqualTo("/file/public/videos/${upload.ownerId}/hls/master.m3u8")
        assertThat(workspace.video?.posterUrl).isEqualTo("/file/public/videos/${upload.ownerId}/poster/cover.jpg")
        assertThat(workspace.toString()).doesNotContain("sourceUrl").doesNotContain("rawUrl")
    }

    private fun seedTutorial(): SeedIds {
        val unique = System.nanoTime().toString()
        val user = authTestDataFactory.createUserWithPassword("media_e2e_$unique", "Media E2E", "media_e2e_$unique@test.com", "123456")
        val community = communityTestDataFactory.createCommunity("Media E2E $unique", "media-e2e-$unique", user.id!!)
        val tutorial = Tutorials(communityId = community.id!!, authorUserId = user.id!!, title = "Media E2E Tutorial", summary = "Media E2E summary")
        tutorialsMapper.insert(tutorial)
        val video = Videos(tutorialId = tutorial.id!!, role = "PRIMARY", sortOrder = 0, playbackType = "HLS", status = "CREATED")
        videosMapper.insert(video)
        tutorialsMapper.updatePrimaryVideo(tutorial.id!!, video.id!!)
        return SeedIds(user.id!!, tutorial.id!!)
    }

    private fun login(userId: Long, role: String) {
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(LoginUser(userId, "media-e2e", role), null, emptyList())
    }

    private fun anyCredentialRequest(): IssueResourceCredentialRequest =
        any(IssueResourceCredentialRequest::class.java)
            ?: IssueResourceCredentialRequest("oss:PutObject", "private", "dummy", "1", "upload_source_video")

    private fun anySubmitCommand(): SubmitMediaPipelineCommand =
        any(SubmitMediaPipelineCommand::class.java)
            ?: SubmitMediaPipelineCommand(
                pipelineId = "dummy",
                videoId = 0,
                sourceObject = com.meow.media.client.dto.MediaObjectRef("private", "dummy"),
                outputObject = com.meow.media.client.dto.MediaOutputRef("public", "videos/0/"),
                stages = emptyList(),
            )

    private data class SeedIds(val userId: Long, val tutorialId: Long)

    private fun anyString(): String = any(String::class.java) ?: "dummy"

    private fun mockMediaOutputs(videoId: Long) {
        `when`(storageHeadClient.head("/file/public/videos/$videoId/hls/master.m3u8"))
            .thenReturn(StorageObjectHead(123, null, "application/vnd.apple.mpegurl"))
        `when`(storageHeadClient.head("/file/public/videos/$videoId/poster/cover.jpg"))
            .thenReturn(StorageObjectHead(123, null, "image/jpeg"))
    }
}
