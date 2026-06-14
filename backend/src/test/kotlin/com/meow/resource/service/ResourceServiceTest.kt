package com.meow.resource.service

import com.meow.auth.fixture.AuthTestDataFactory
import com.meow.common.exception.ApiErrorCodes
import com.meow.common.exception.BusinessException
import com.meow.common.util.TestSql
import com.meow.community.fixture.CommunityTestDataFactory
import com.meow.content.entity.ResourceUploadSessions
import com.meow.content.entity.Resources
import com.meow.content.entity.Tutorials
import com.meow.content.entity.Videos
import com.meow.credential.dto.IssueResourceCredentialRequest
import com.meow.credential.dto.SignedCredentialResponse
import com.meow.credential.service.CredentialService
import com.meow.gateway.DataGateway
import com.meow.gateway.internal.mapper.content.ResourceUploadSessionsMapper
import com.meow.gateway.internal.mapper.content.ResourcesMapper
import com.meow.gateway.internal.mapper.content.TutorialsMapper
import com.meow.gateway.internal.mapper.content.VideoTracksMapper
import com.meow.gateway.internal.mapper.content.VideosMapper
import com.meow.gateway.internal.mapper.identity.UserMapper
import com.meow.gateway.transaction.CompleteUploadSessionCommand
import com.meow.gateway.transaction.CompleteUploadSessionResult
import com.meow.gateway.transaction.completeUploadSession
import com.meow.profile.dto.ProfileDtos
import com.meow.profile.service.ProfileService
import com.meow.resource.dto.CreateUploadSessionRequest
import com.meow.resource.dto.StorageObjectHead
import com.meow.security.LoginUser
import java.time.OffsetDateTime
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
    @Autowired private lateinit var profileService: ProfileService
    @Autowired private lateinit var dataGateway: DataGateway
    @Autowired private lateinit var authTestDataFactory: AuthTestDataFactory
    @Autowired private lateinit var communityTestDataFactory: CommunityTestDataFactory
    @Autowired private lateinit var tutorialsMapper: TutorialsMapper
    @Autowired private lateinit var videosMapper: VideosMapper
    @Autowired private lateinit var videoTracksMapper: VideoTracksMapper
    @Autowired private lateinit var resourcesMapper: ResourcesMapper
    @Autowired private lateinit var uploadSessionsMapper: ResourceUploadSessionsMapper
    @Autowired private lateinit var userMapper: UserMapper

    @MockBean private lateinit var storageHeadClient: StorageHeadClient
    @MockBean private lateinit var storageObjectClient: StorageObjectClient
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
    fun createAndCompleteSourceVideoUploadShouldAcceptPrimaryVideoOwner() {
        val ids = seedTutorialWithUploadedVideo()
        login(ids.userId)

        val session = resourceService.createUploadSession(
            CreateUploadSessionRequest(
                resourceType = "VIDEO",
                ownerType = "VIDEO",
                ownerId = ids.videoId,
                purpose = "upload_source_video",
                fileName = "source.mp4",
                contentType = "video/mp4",
                sizeBytes = 100,
                sha256 = "abc",
            )
        )
        `when`(storageHeadClient.head(session.uploadUrl)).thenReturn(StorageObjectHead(100, "abc", "video/mp4"))

        val completed = resourceService.completeUploadSession(session.uploadSessionId)

        val video = videosMapper.findById(ids.videoId)
        val resource = resourcesMapper.findByUrl(session.uploadUrl)
        assertThat(session.ownerType).isEqualTo("VIDEO")
        assertThat(session.ownerId).isEqualTo(ids.videoId)
        assertThat(session.uploadUrl).isEqualTo("/file/private/videos/${ids.videoId}/raw/source.mp4")
        assertThat(completed.status).isEqualTo("COMPLETED")
        assertThat(resource?.ownerType).isEqualTo("VIDEO")
        assertThat(resource?.ownerId).isEqualTo(ids.videoId)
        assertThat(resource?.status).isEqualTo("READY")
        assertThat(video?.status).isEqualTo("UPLOADED")
        assertThat(video?.sourceUrl).isEqualTo(session.uploadUrl)
    }

    @Test
    fun authorAndAdminCanCreateSourceVideoUploadSessionButOtherUserCannot() {
        val ids = seedTutorial()

        login(ids.userId)
        assertThat(resourceService.createUploadSession(sourceRequest(ids.tutorialId, sizeBytes = 100, sha256 = "abc")).ownerId)
            .isPositive()

        val admin = authTestDataFactory.createUserWithPassword("resource_admin", "Admin", "resource_admin@test.com", "123456")
        login(admin.id!!, "ADMIN")
        assertThat(resourceService.createUploadSession(sourceRequest(ids.tutorialId, sizeBytes = 100, sha256 = "abc")).ownerId)
            .isPositive()

        val other = authTestDataFactory.createUserWithPassword("resource_other", "Other", "resource_other@test.com", "123456")
        login(other.id!!)
        val error = assertThrows<BusinessException> {
            resourceService.createUploadSession(sourceRequest(ids.tutorialId, sizeBytes = 100, sha256 = "abc"))
        }
        assertThat(error.code).isEqualTo(ApiErrorCodes.FORBIDDEN)
    }

    @Test
    fun authorAndAdminCanCreateSubtitleUploadSessionButOtherUserCannot() {
        val ids = seedTutorialWithUploadedVideo()

        login(ids.userId)
        assertThat(resourceService.createUploadSession(subtitleRequest(ids.videoId, "zh")).ownerId).isEqualTo(ids.videoId)

        val admin = authTestDataFactory.createUserWithPassword("subtitle_admin", "Admin", "subtitle_admin@test.com", "123456")
        login(admin.id!!, "ADMIN")
        assertThat(resourceService.createUploadSession(subtitleRequest(ids.videoId, "en")).ownerId).isEqualTo(ids.videoId)

        val other = authTestDataFactory.createUserWithPassword("subtitle_other", "Other", "subtitle_other@test.com", "123456")
        login(other.id!!)
        val error = assertThrows<BusinessException> {
            resourceService.createUploadSession(subtitleRequest(ids.videoId, "ja"))
        }
        assertThat(error.code).isEqualTo(ApiErrorCodes.FORBIDDEN)
    }

    @Test
    fun createUploadSessionShouldReturnNotFoundForMissingTutorialOrVideo() {
        login(authTestDataFactory.createUserWithPassword("missing_owner", "Missing", "missing_owner@test.com", "123456").id!!)

        val tutorialError = assertThrows<BusinessException> {
            resourceService.createUploadSession(sourceRequest(999999, sizeBytes = 100, sha256 = "abc"))
        }
        val videoError = assertThrows<BusinessException> {
            resourceService.createUploadSession(subtitleRequest(999999, "zh"))
        }

        assertThat(tutorialError.code).isEqualTo(ApiErrorCodes.NOT_FOUND)
        assertThat(videoError.code).isEqualTo(ApiErrorCodes.NOT_FOUND)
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
        assertThat(uploadSessionsMapper.findById(session.uploadSessionId)?.ownerType).isEqualTo("VIDEO")
        assertThat(uploadSessionsMapper.findById(session.uploadSessionId)?.ownerId).isEqualTo(session.ownerId)
        assertThat(resource?.ownerType).isEqualTo("VIDEO")
        assertThat(resource?.ownerId).isEqualTo(session.ownerId)
        assertThat(resource?.status).isEqualTo("READY")
        assertThat(resource?.sizeBytes).isEqualTo(100)
        assertThat(video?.status).isEqualTo("UPLOADED")
        assertThat(video?.sourceUrl).isEqualTo(session.uploadUrl)
        assertThat(video?.sourceUrl).isEqualTo("/file/private/videos/${session.ownerId}/raw/source.mp4")
        assertThat(video?.playbackUrl).isNull()
    }

    @Test
    fun createAndCompleteTutorialSourceUploadShouldUsePrivateCanonicalUrl() {
        val ids = seedTutorial()
        login(ids.userId)
        val session = resourceService.createUploadSession(tutorialSourceRequest(ids.tutorialId, sizeBytes = 7, sha256 = "abc"))
        `when`(storageHeadClient.head(session.uploadUrl)).thenReturn(StorageObjectHead(7, "abc", "text/markdown"))

        val completed = resourceService.completeUploadSession(session.uploadSessionId)

        val tutorial = tutorialsMapper.findById(ids.tutorialId)
        val resource = resourcesMapper.findByUrl(session.uploadUrl)
        assertThat(session.uploadUrl).isEqualTo("/file/private/tutorials/${ids.tutorialId}/source/tutorial.md")
        assertThat(completed.status).isEqualTo("COMPLETED")
        assertThat(tutorial?.sourceUrl).isEqualTo(session.uploadUrl)
        assertThat(tutorial?.publicSourceUrl).isNull()
        assertThat(resource?.url).isEqualTo(session.uploadUrl)
        assertThat(resource?.visibility).isEqualTo("PRIVATE")
        assertThat(resource?.status).isEqualTo("READY")
    }

    @Test
    fun completeUploadSessionShouldRejectDifferentOwner() {
        val ids = seedTutorial()
        login(ids.userId)
        val session = resourceService.createUploadSession(sourceRequest(ids.tutorialId, sizeBytes = 100, sha256 = "abc"))
        val other = authTestDataFactory.createUserWithPassword("complete_other", "Other", "complete_other@test.com", "123456")
        login(other.id!!)

        val error = assertThrows<BusinessException> {
            resourceService.completeUploadSession(session.uploadSessionId)
        }

        assertThat(error.code).isEqualTo(ApiErrorCodes.FORBIDDEN)
    }

    @Test
    fun repeatedSourceUploadSessionsShouldReuseStableResourceWithoutDowngradingReady() {
        val ids = seedTutorial()
        login(ids.userId)
        val first = resourceService.createUploadSession(sourceRequest(ids.tutorialId, sizeBytes = 100, sha256 = "abc"))
        `when`(storageHeadClient.head(first.uploadUrl)).thenReturn(StorageObjectHead(100, "abc", "video/mp4"))
        resourceService.completeUploadSession(first.uploadSessionId)

        val second = resourceService.createUploadSession(sourceRequest(ids.tutorialId, sizeBytes = 200, sha256 = "new-sha"))

        assertThat(second.uploadUrl).isEqualTo(first.uploadUrl)
        assertThat(second.resourceId).isEqualTo(first.resourceId)
        assertThat(resourcesMapper.countByUrl(first.uploadUrl)).isEqualTo(1)
        assertThat(uploadSessionsMapper.countByUrl(first.uploadUrl)).isEqualTo(2)
        val resource = resourcesMapper.findByUrl(first.uploadUrl)
        assertThat(resource?.status).isEqualTo("READY")
        assertThat(resource?.sizeBytes).isEqualTo(100)
        assertThat(resource?.sha256).isEqualTo("abc")
        assertThat(resource?.contentType).isEqualTo("video/mp4")
        assertThat(uploadSessionsMapper.findById(second.uploadSessionId)?.sizeBytes).isEqualTo(200)
        assertThat(uploadSessionsMapper.findById(second.uploadSessionId)?.sha256).isEqualTo("new-sha")
    }

    @Test
    fun createSrtSubtitleUploadShouldBeRejected() {
        val ids = seedTutorialWithUploadedVideo()
        login(ids.userId)

        val error = assertThrows<BusinessException> {
            resourceService.createUploadSession(srtSubtitleRequest(ids.videoId, "zh"))
        }

        assertThat(error.code).isEqualTo(ApiErrorCodes.PARAM_INVALID)
    }

    @Test
    fun createAndCompleteVttSubtitleUploadShouldMarkTrackReady() {
        val ids = seedTutorialWithUploadedVideo()
        login(ids.userId)
        val session = resourceService.createUploadSession(
            CreateUploadSessionRequest(
                resourceType = "SUBTITLE",
                ownerType = "VIDEO",
                ownerId = ids.videoId,
                purpose = "upload_subtitle",
                fileName = "zh-CN.vtt",
                contentType = "text/vtt",
                sizeBytes = 50,
                sha256 = "def",
                metadata = mapOf("language" to "zh-CN", "format" to "vtt", "label" to "Chinese"),
            )
        )
        `when`(storageHeadClient.head(session.uploadUrl)).thenReturn(StorageObjectHead(50, "def", "text/vtt"))
        `when`(storageObjectClient.readText(session.uploadUrl, 1024 * 1024L)).thenReturn("WEBVTT\n\n00:00.000 --> 00:01.000\n字幕")

        resourceService.completeUploadSession(session.uploadSessionId)

        val track = videoTracksMapper.listByVideoId(ids.videoId).single()
        assertThat(session.uploadUrl).isEqualTo("/file/private/videos/${ids.videoId}/raw/subtitles/zh-CN.vtt")
        assertThat(track.kind).isEqualTo("SUBTITLE")
        assertThat(track.status).isEqualTo("READY")
        assertThat(track.rawUrl).isEqualTo(session.uploadUrl)
        assertThat(track.rawUploadedAt).isNotNull()
        assertThat(track.vttUrl).isEqualTo(session.uploadUrl)
        assertThat(track.vttUpdatedAt).isNotNull()
    }

    @Test
    fun completeAvatarUploadShouldNotUpdateUserAvatarUntilProfilePatch() {
        val user = authTestDataFactory.createUserWithPassword("avatar_user", "Avatar User", "avatar_user@test.com", "123456")
        login(user.id!!)
        val session = resourceService.createUploadSession(
            CreateUploadSessionRequest(
                resourceType = "AVATAR",
                ownerType = "USER",
                ownerId = user.id!!,
                purpose = "upload_avatar",
                fileName = "avatar.png",
                contentType = "image/png",
                sizeBytes = 10,
                sha256 = "avatar-sha",
            )
        )
        `when`(storageHeadClient.head(session.uploadUrl)).thenReturn(StorageObjectHead(10, "avatar-sha", "image/png"))

        val completed = resourceService.completeUploadSession(session.uploadSessionId)

        val resource = resourcesMapper.findByUrl(session.uploadUrl)
        assertThat(completed.status).isEqualTo("COMPLETED")
        assertThat(resource?.status).isEqualTo("READY")
        assertThat(userMapper.findById(user.id!!)?.avatarUrl).isNull()

        val updated = profileService.updateProfile(ProfileDtos.UpdateProfileRequest(avatarUrl = session.uploadUrl))

        assertThat(updated.avatarUrl).isEqualTo(session.uploadUrl)
        assertThat(userMapper.findById(user.id!!)?.avatarUrl).isEqualTo(session.uploadUrl)
    }

    @Test
    fun createProfileBackgroundUploadSessionShouldCreatePublicUserImage() {
        val user = authTestDataFactory.createUserWithPassword("bg_user", "Background User", "bg_user@test.com", "123456")
        login(user.id!!)

        val session = resourceService.createUploadSession(profileBackgroundRequest(user.id!!, contentType = "image/jpeg"))

        val resource = resourcesMapper.findByUrl(session.uploadUrl)
        val uploadSession = uploadSessionsMapper.findById(session.uploadSessionId)
        assertThat(session.uploadUrl).isEqualTo("/file/public/users/${user.id}/background.jpg")
        assertThat(session.ownerType).isEqualTo("USER")
        assertThat(session.ownerId).isEqualTo(user.id)
        assertThat(resource?.resourceType).isEqualTo("IMAGE")
        assertThat(resource?.ownerType).isEqualTo("USER")
        assertThat(resource?.ownerId).isEqualTo(user.id)
        assertThat(resource?.visibility).isEqualTo("PUBLIC")
        assertThat(resource?.status).isEqualTo("CREATED")
        assertThat(uploadSession?.purpose).isEqualTo("upload_profile_background")
    }

    @Test
    fun createProfileBackgroundUploadSessionShouldRejectInvalidOwnerTypeAndContentType() {
        val user = authTestDataFactory.createUserWithPassword("bg_invalid", "Invalid", "bg_invalid@test.com", "123456")
        val other = authTestDataFactory.createUserWithPassword("bg_invalid_other", "Other", "bg_invalid_other@test.com", "123456")
        login(user.id!!)

        val ownerError = assertThrows<BusinessException> {
            resourceService.createUploadSession(profileBackgroundRequest(other.id!!))
        }
        val typeError = assertThrows<BusinessException> {
            resourceService.createUploadSession(profileBackgroundRequest(user.id!!).copy(resourceType = "AVATAR"))
        }
        val contentTypeError = assertThrows<BusinessException> {
            resourceService.createUploadSession(profileBackgroundRequest(user.id!!, contentType = "image/gif"))
        }

        assertThat(ownerError.code).isEqualTo(ApiErrorCodes.FORBIDDEN)
        assertThat(typeError.code).isEqualTo(ApiErrorCodes.PARAM_INVALID)
        assertThat(contentTypeError.code).isEqualTo(ApiErrorCodes.PARAM_INVALID)
    }

    @Test
    fun completeProfileBackgroundUploadShouldNotBindUntilProfilePatch() {
        val user = authTestDataFactory.createUserWithPassword("bg_complete", "Background Complete", "bg_complete@test.com", "123456")
        login(user.id!!)
        val session = resourceService.createUploadSession(profileBackgroundRequest(user.id!!, contentType = "image/webp", sha256 = "bg-sha"))
        `when`(storageHeadClient.head(session.uploadUrl)).thenReturn(StorageObjectHead(10, "bg-sha", "image/webp"))

        val completed = resourceService.completeUploadSession(session.uploadSessionId)

        val resource = resourcesMapper.findByUrl(session.uploadUrl)
        assertThat(completed.status).isEqualTo("COMPLETED")
        assertThat(resource?.status).isEqualTo("READY")
        assertThat(resource?.visibility).isEqualTo("PUBLIC")
        assertThat(userMapper.findById(user.id!!)?.profileBackgroundUrl).isNull()

        val updated = profileService.updateProfile(ProfileDtos.UpdateProfileRequest(profileBackgroundUrl = session.uploadUrl))

        assertThat(updated.profileBackgroundUrl).isEqualTo(session.uploadUrl)
        assertThat(userMapper.findById(user.id!!)?.profileBackgroundUrl).isEqualTo(session.uploadUrl)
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

        assertThat(sizeError.code).isEqualTo(ApiErrorCodes.RESOURCE_SIZE_MISMATCH)
        assertThat(shaError.code).isEqualTo(ApiErrorCodes.RESOURCE_SHA256_MISMATCH)
    }

    @Test
    fun completeUploadTransactionShouldRejectMissingResourceAndKeepSessionCreated() {
        val user = authTestDataFactory.createUserWithPassword("missing_resource", "Missing", "missing_resource@test.com", "123456")
        val now = OffsetDateTime.now()
        val session = ResourceUploadSessions(
            id = "missing-resource-session",
            resourceId = null,
            userId = user.id!!,
            resourceType = "VIDEO",
            ownerType = "VIDEO",
            ownerId = 999,
            purpose = "upload_source_video",
            url = "/file/private/videos/999/raw/source.mp4",
            expiresAt = now.plusHours(1),
        )
        uploadSessionsMapper.insert(session)

        val result = dataGateway.transaction.completeUploadSession(CompleteUploadSessionCommand(session.id, 10, "sha", "video/mp4"))

        assertThat(result).isEqualTo(CompleteUploadSessionResult.InvalidState)
        assertThat(uploadSessionsMapper.findById(session.id)?.status).isEqualTo("CREATED")
    }

    @Test
    fun completeUploadTransactionShouldRollbackWhenVideoUpdateDoesNotMatch() {
        val user = authTestDataFactory.createUserWithPassword("bad_video", "Bad", "bad_video@test.com", "123456")
        val resource = Resources(
            url = "/file/private/videos/999/raw/source.mp4",
            resourceType = "VIDEO",
            ownerType = "VIDEO",
            ownerId = 999,
            status = "CREATED",
            createdBy = user.id!!,
        )
        resourcesMapper.insert(resource)
        uploadSessionsMapper.insert(
            ResourceUploadSessions(
                id = "bad-video-session",
                resourceId = resource.id,
                userId = user.id!!,
                resourceType = "VIDEO",
                ownerType = "VIDEO",
                ownerId = 999,
                purpose = "upload_source_video",
                url = resource.url,
                expiresAt = OffsetDateTime.now().plusHours(1),
            )
        )

        val result = dataGateway.transaction.completeUploadSession(CompleteUploadSessionCommand("bad-video-session", 10, "sha", "video/mp4"))

        assertThat(result).isEqualTo(CompleteUploadSessionResult.StatusInvalid)
        assertThat(uploadSessionsMapper.findById("bad-video-session")?.status).isEqualTo("CREATED")
        assertThat(resourcesMapper.findById(resource.id!!)?.status).isEqualTo("CREATED")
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

    private fun subtitleRequest(videoId: Long, language: String) = CreateUploadSessionRequest(
        resourceType = "SUBTITLE",
        ownerType = "VIDEO",
        ownerId = videoId,
        purpose = "upload_subtitle",
        fileName = "$language.vtt",
        contentType = "text/vtt",
        sizeBytes = 50,
        sha256 = "def",
        metadata = mapOf("language" to language, "format" to "vtt", "label" to language),
    )

    private fun srtSubtitleRequest(videoId: Long, language: String) = CreateUploadSessionRequest(
        resourceType = "SUBTITLE",
        ownerType = "VIDEO",
        ownerId = videoId,
        purpose = "upload_subtitle",
        fileName = "$language.srt",
        contentType = "application/x-subrip",
        sizeBytes = 50,
        sha256 = "def",
        metadata = mapOf("language" to language, "format" to "srt", "label" to language),
    )

    private fun tutorialSourceRequest(tutorialId: Long, sizeBytes: Long, sha256: String) = CreateUploadSessionRequest(
        resourceType = "TUTORIAL_SOURCE",
        ownerType = "TUTORIAL",
        ownerId = tutorialId,
        purpose = "upload_tutorial_source",
        fileName = "tutorial.md",
        contentType = "text/markdown",
        sizeBytes = sizeBytes,
        sha256 = sha256,
    )

    private fun profileBackgroundRequest(
        userId: Long,
        contentType: String = "image/png",
        sha256: String = "background-sha",
    ) = CreateUploadSessionRequest(
        resourceType = "IMAGE",
        ownerType = "USER",
        ownerId = userId,
        purpose = "upload_profile_background",
        fileName = "background.png",
        contentType = contentType,
        sizeBytes = 10,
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
