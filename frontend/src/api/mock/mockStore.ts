/**
 * Mock Runtime State Store
 *
 * Architecture:
 *   public/mock/api/*.json     = mock base DTO data (static reference)
 *   public/mock/media/**        = mock static media assets
 *   src/api/mock/mockStore.ts   = mock runtime state overlay (this file)
 *
 * This file ONLY holds:
 *   - Runtime mutable state: likes, follows, comments, progress, overrides, sessions
 *   - Lightweight computed defaults derived from that state
 *   - In-memory base data for quick mock operations (users, communities, tutorials)
 *
 * Static Markdown content is fetched from public/mock/media/tutorials/101/source.md
 * via getMockTutorialSource() — no inline Markdown strings.
 */

import type { CurrentUserDTO, LoginResponse, UserProfile } from '@/types/auth'
import type { CanvasCommentItem, CanvasCommentPage, CanvasProgressDTO, CanvasWorkspaceViewModel } from '@/types/canvas'
import type {
    CommunityFollowStateDTO,
    CommunityOverviewDTO,
    CommunitySummaryDTO,
    CommunityTutorialDTO,
    CreateCommunityRequest,
} from '@/types/community'
import type {
    AdminReviewDetailDTO,
    AdminReviewOverviewDTO,
    AdminReviewPage,
    AdminReviewQuery,
    AdminReviewRecordDTO,
    AdminStructureCheckDTO,
} from '@/types/adminReview'
import type {
    AuthoringPreviewWorkspaceDTO,
    AuthoringTutorialDetailDTO,
    AuthoringTutorialPage,
    AuthoringTutorialQuery,
    SourceValidationDTO,
    TranscodeStatusDTO,
    UploadPurpose as CreatorUploadPurpose,
    UploadSessionDTO as CreatorUploadSessionDTO,
} from '@/types/creator'
import type { ContinueLearningDTO, HomeTutorialDTO, HomeTutorialQuery } from '@/types/home'
import type { PageResponse } from '@/types/api'
import type {
    PageResultDTO,
    ProfileFollowingCommunityDTO,
    ProfileFollowingUserDTO,
    ProfileLearningDTO,
    ProfileLikeDTO,
    ProfileResponseDTO,
    ProfileSaveDTO,
    ProfileSubmissionDTO,
    PublicUserProfileResponseDTO,
    PublishedTutorialBriefDTO,
    UpdateProfileInput,
} from '@/types/profile'
import type { ResourceDTO, UploadResourceInput, UploadSessionDTO } from '@/types/resource'
import type { SearchQuery, SearchResponseDTO, SearchResultItemDTO } from '@/types/search'

import { MOCK_MEDIA } from '@/api/mock/mockPaths'
import { readMockText } from '@/api/mock/mockFile'

const now = '2026-06-02T10:00:00+08:00'
const coverUrl = MOCK_MEDIA.tutorial101.cover
const avatarAlice = MOCK_MEDIA.avatars.alice
const avatarBob = MOCK_MEDIA.avatars.bob
const markdownUrl = MOCK_MEDIA.tutorial101.source
const videoUrl = MOCK_MEDIA.tutorial101.hls
const posterUrl = MOCK_MEDIA.tutorial101.poster
const subtitleUrl = MOCK_MEDIA.tutorial101.subtitleZhCN

/** Runtime overrides for tutorial source content (session-only). */
export const creatorSourceOverrides = new Map<number, string>()

export async function getMockTutorialSource(tutorialId: number): Promise<string> {
  const override = creatorSourceOverrides.get(tutorialId)
  if (override != null) return override

  if (tutorialId === 101) {
    return readMockText(MOCK_MEDIA.tutorial101.source)
  }

  return ''
}

export function setMockTutorialSource(tutorialId: number, content: string): void {
  creatorSourceOverrides.set(tutorialId, content)
}

function pageOf<T>(items: T[], page = 1, size = 20): PageResponse<T> {
    const start = (page - 1) * size
    return {
        items: items.slice(start, start + size),
        page,
        size,
        total: items.length,
        hasNext: start + size < items.length,
    }
}

export const mockUsers: UserProfile[] = [
    {
        id: 1,
        username: 'alice',
        nickname: 'Alice',
        email: 'alice@example.com',
        avatarUrl: avatarAlice,
        role: 'ADMIN',
        status: 'ACTIVE',
        level: 6,
        createdAt: '2026-05-01T10:00:00+08:00',
    },
    {
        id: 2,
        username: 'creator',
        nickname: 'Creator Bob',
        email: 'creator@example.com',
        avatarUrl: avatarBob,
        role: 'CREATOR',
        status: 'ACTIVE',
        level: 4,
        createdAt: '2026-05-02T10:00:00+08:00',
    },
    {
        id: 3,
        username: 'user',
        nickname: 'Learner Chen',
        email: 'user@example.com',
        avatarUrl: null,
        role: 'USER',
        status: 'ACTIVE',
        level: 2,
        createdAt: '2026-05-03T10:00:00+08:00',
    },
]

const fallbackUser: UserProfile = mockUsers[0] ?? {
    id: 0,
    username: 'mock',
    nickname: 'Mock User',
    email: 'mock@example.com',
    avatarUrl: null,
    role: 'USER',
    status: 'ACTIVE',
    level: 1,
    createdAt: now,
}

export const mockCommunities: CommunitySummaryDTO[] = [
    {
        id: 1,
        slug: 'frontend',
        name: 'Frontend',
        description: 'Vue、React、CSS 工程化与前端项目实践',
        coverUrl: MOCK_MEDIA.placeholders.community,
        status: 'ACTIVE',
        followerCount: 128,
        tutorialCount: 32,
        followed: true,
        createdAt: '2026-05-10T10:00:00+08:00',
        updatedAt: now,
        latestTutorialPublishedAt: '2026-06-01T10:00:00+08:00',
    },
    {
        id: 2,
        slug: 'ai-lab',
        name: 'AI Lab',
        description: 'AI 应用、RAG、智能体与工程落地',
        coverUrl: MOCK_MEDIA.placeholders.community,
        status: 'ACTIVE',
        followerCount: 92,
        tutorialCount: 18,
        followed: false,
        createdAt: '2026-05-15T10:00:00+08:00',
        updatedAt: now,
        latestTutorialPublishedAt: '2026-05-30T10:00:00+08:00',
    },
]

const fallbackCommunity: CommunitySummaryDTO = mockCommunities[0] ?? {
    id: 0,
    slug: 'mock-community',
    name: 'Mock Community',
    description: null,
    coverUrl: null,
    status: 'ACTIVE',
    followerCount: 0,
    tutorialCount: 0,
    followed: false,
    createdAt: now,
    updatedAt: now,
    latestTutorialPublishedAt: null,
}

export const mockHomeTutorials: HomeTutorialDTO[] = [
    {
        id: 101,
        title: 'Vue3 交互式播放器实战',
        summary: '从播放器到 Step 同步的完整教程',
        cover: { resourceId: 9001, url: coverUrl },
        durationMs: 720000,
        publishedAt: '2026-05-30T10:00:00+08:00',
        author: { id: 2, nickname: 'Creator Bob', avatar: { resourceId: 2, url: avatarBob } },
        stats: { viewCount: 0, likeCount: 80, commentCount: 12, saveCount: 40 },
        viewerState: { liked: false, saved: true },
    },
    {
        id: 102,
        title: 'RAG 全栈技术从基础到精通',
        summary: '从知识库到 AI 应用落地的完整教程草稿',
        cover: { resourceId: 9002, url: MOCK_MEDIA.placeholders.cover },
        durationMs: 540000,
        publishedAt: '2026-05-28T10:00:00+08:00',
        author: { id: 1, nickname: 'Alice', avatar: { resourceId: 1, url: avatarAlice } },
        stats: { viewCount: 0, likeCount: 45, commentCount: 8, saveCount: 21 },
        viewerState: { liked: true, saved: false },
    },
]

export const mockWorkspace: CanvasWorkspaceViewModel = {
    tutorial: {
        id: 101,
        title: 'Vue3 交互式播放器实战',
        summary: '从播放器到 Step 同步的完整教程',
        coverUrl,
        durationMs: 720000,
        publishedAt: '2026-05-30T10:00:00+08:00',
        stats: { viewCount: 0, likeCount: 80, commentCount: 12, saveCount: 40, favoriteCount: 40, shareCount: 0 },
    },
    author: {
        id: 2,
        nickname: 'Creator Bob',
        avatarUrl: avatarBob,
        followerCount: 128,
        followed: false,
        subscriberCount: 128,
        subscribed: false,
    },
    video: {
        id: 501,
        resourceId: 501,
        playbackType: 'HLS',
        playbackUrl: videoUrl,
        posterUrl,
        durationMs: 720000,
        tracks: [{ kind: 'subtitles', label: '中文', srclang: 'zh-CN', url: subtitleUrl, format: 'VTT', default: true }],
        subtitles: [{ kind: 'subtitles', label: '中文', srclang: 'zh-CN', src: subtitleUrl, format: 'VTT', default: true }],
    },
    source: { resourceId: 8001, url: markdownUrl, contentType: 'text/markdown', updatedAt: now },
    tutorialSource: '',
    playerTracks: [{ kind: 'subtitles', label: '中文', srclang: 'zh-CN', src: subtitleUrl, format: 'VTT', default: true }],
    viewerState: {
        liked: false,
        saved: true,
        favorited: true,
        subscribed: false,
        lastPositionMs: 0,
        progressPercent: 0,
        currentStepIndex: 0,
    },
    progress: { lastPositionMs: 0, progressPercent: 0, currentStepIndex: 0, currentTimeMs: 0, updatedAt: now },
}

const comments: CanvasCommentItem[] = [
    {
        id: 1,
        tutorialId: 101,
        parentId: null,
        content: '这个 Step 同步思路很清楚。',
        author: { id: 1, nickname: 'Alice', avatarUrl: avatarAlice },
        createdAt: now,
        updatedAt: now,
        likeCount: 3,
        liked: false,
        replyCount: 0,
        replies: [],
    },
]

function profileTutorial(id = 101) {
    return {
        id,
        title: id === 101 ? 'Vue3 交互式播放器实战' : 'RAG 全栈技术从基础到精通',
        summary: '从播放器到 Step 同步的完整教程',
        coverUrl,
        status: 'PUBLISHED' as const,
        reviewStatus: 'APPROVED' as const,
        publishedAt: '2026-05-30T10:00:00+08:00',
        updatedAt: now,
        author: { id: 2, username: 'creator', nickname: 'Creator Bob', avatarUrl: avatarBob, level: 4 },
        community: { id: 1, name: 'Frontend', slug: 'frontend', description: '前端实践', coverUrl: null },
    }
}

export const mockStore = {
    login(account: string): LoginResponse {
        const user = mockUsers.find((item) => item.username === account || item.email === account) ?? fallbackUser
        return {
            accessToken: `mock-access-${user.role.toLowerCase()}`,
            refreshToken: `mock-refresh-${String(user.id)}`,
            tokenType: 'Bearer',
            expiresIn: 7200,
            user,
        }
    },
    register(): void {
        void now
    },
    getCurrentUser(): CurrentUserDTO {
        return fallbackUser
    },
    getHomeTutorials(query: HomeTutorialQuery = {}): PageResponse<HomeTutorialDTO> {
        const items = [...mockHomeTutorials]
        if (query.sort === 'HOT') items.sort((a, b) => b.stats.likeCount - a.stats.likeCount)
        if (query.sort === 'LATEST') items.sort((a, b) => b.publishedAt.localeCompare(a.publishedAt))
        return pageOf(items, query.page ?? 1, query.size ?? 20)
    },
    getContinueLearning(): ContinueLearningDTO {
        return {
            tutorialId: 101,
            title: 'Vue3 交互式播放器实战',
            summary: '上次学习到播放器事件同步',
            cover: { resourceId: 9001, url: coverUrl },
            author: { id: 2, nickname: 'Creator Bob', avatar: { resourceId: 2, url: avatarBob } },
            durationMs: 720000,
            lastPositionMs: 132000,
            progressPercent: 18,
            currentStepIndex: 1,
            updatedAt: now,
        }
    },
    getCommunityOverview(): CommunityOverviewDTO {
        return {
            communityCount: mockCommunities.length,
            tutorialCount: mockCommunities.reduce((sum, item) => sum + item.tutorialCount, 0),
            followCount: mockCommunities.reduce((sum, item) => sum + item.followerCount, 0),
        }
    },
    getCommunities(params: { view?: string; page?: number; size?: number } = {}): PageResponse<CommunitySummaryDTO> {
        let items = [...mockCommunities]
        if (params.view === 'FOLLOWED') items = items.filter((item) => item.followed)
        if (params.view === 'HOT') items.sort((a, b) => b.followerCount - a.followerCount)
        return pageOf(items, params.page ?? 1, params.size ?? 24)
    },
    createCommunity(payload: CreateCommunityRequest): CommunitySummaryDTO {
        const community: CommunitySummaryDTO = {
            id: mockCommunities.length + 1,
            slug: payload.slug,
            name: payload.name,
            description: payload.description ?? null,
            coverUrl: null,
            status: 'ACTIVE',
            followerCount: 1,
            tutorialCount: 0,
            followed: true,
            createdAt: now,
            updatedAt: now,
            latestTutorialPublishedAt: null,
        }
        mockCommunities.unshift(community)
        return community
    },
    getCommunityDetail(communityIdOrSlug: string | number): CommunitySummaryDTO {
        return mockCommunities.find((item) => String(item.id) === String(communityIdOrSlug) || item.slug === String(communityIdOrSlug)) ?? fallbackCommunity
    },
    getCommunityTutorials(page = 1, size = 20): PageResponse<CommunityTutorialDTO> {
        return pageOf(
            mockHomeTutorials.map((item) => ({
                ...item,
                cover: item.cover
                    ? {
                        resourceId: typeof item.cover.resourceId === 'number' ? item.cover.resourceId : Number(item.cover.resourceId),
                        url: item.cover.url,
                    }
                    : null,
                author: {
                    ...item.author,
                    id: typeof item.author.id === 'number' ? item.author.id : Number(item.author.id),
                    avatar: item.author.avatar
                        ? {
                            resourceId: typeof item.author.avatar.resourceId === 'number' ? item.author.avatar.resourceId : Number(item.author.avatar.resourceId),
                            url: item.author.avatar.url,
                        }
                        : null,
                },
                community: { id: 1, slug: 'frontend', name: 'Frontend' },
            })),
            page,
            size,
        )
    },
    followCommunity(communityIdOrSlug: string | number, followed: boolean): CommunityFollowStateDTO {
        const community = this.getCommunityDetail(communityIdOrSlug)
        if (community.followed !== followed) {
            community.followerCount += followed ? 1 : -1
        }
        community.followed = followed
        return { communityId: typeof community.id === 'number' ? community.id : Number(community.id), followed, followerCount: community.followerCount }
    },
    getWorkspace(): CanvasWorkspaceViewModel {
        return { ...mockWorkspace }
    },
    updateProgress(tutorialId: string | number, payload: CanvasProgressDTO): CanvasProgressDTO {
        mockWorkspace.progress = { ...mockWorkspace.progress, ...payload, currentTimeMs: payload.lastPositionMs, updatedAt: now }
        return { tutorialId, lastPositionMs: payload.lastPositionMs, progressPercent: payload.progressPercent, currentStepIndex: payload.currentStepIndex, updatedAt: now }
    },
    getComments(page = 1, size = 20): CanvasCommentPage {
        return { ...pageOf(comments, page, size), hasMore: comments.length > page * size }
    },
    createComment(tutorialId: string | number, content: string): CanvasCommentItem {
        const item: CanvasCommentItem = {
            id: Date.now(),
            tutorialId,
            parentId: null,
            content,
            author: { id: 1, nickname: 'Alice', avatarUrl: avatarAlice },
            createdAt: now,
            updatedAt: now,
            likeCount: 0,
            replyCount: 0,
            replies: [],
        }
        comments.unshift(item)
        return item
    },
    toggleTutorialState(kind: 'liked' | 'saved', value: boolean) {
        if (mockWorkspace.viewerState) mockWorkspace.viewerState[kind] = value
        if (kind === 'saved' && mockWorkspace.viewerState) mockWorkspace.viewerState.favorited = value
        return kind === 'liked'
            ? { tutorialId: mockWorkspace.tutorial.id, liked: value, likeCount: mockWorkspace.tutorial.stats.likeCount }
            : { tutorialId: mockWorkspace.tutorial.id, saved: value, saveCount: mockWorkspace.tutorial.stats.saveCount }
    },
    toggleUserFollow(userId: string | number, followed: boolean) {
        if (String(mockWorkspace.author.id) === String(userId)) {
            mockWorkspace.author.followed = followed
            mockWorkspace.author.subscribed = followed
        }
        return { userId, followed, followerCount: mockWorkspace.author.followerCount ?? 0 }
    },
    getProfile(): ProfileResponseDTO {
        return {
            user: { ...fallbackUser, role: 'ADMIN', status: 'ACTIVE', avatarUrl: avatarAlice, updatedAt: now },
            stats: { learningCount: 2, completedLearningCount: 1, savedTutorialCount: 2, likedTutorialCount: 2, followingUserCount: 1, followingCommunityCount: 1, submissionCount: 3 },
        }
    },
    updateProfile(input: UpdateProfileInput) {
        Object.assign(fallbackUser, input)
        return { ...this.getProfile().user }
    },
    getProfileLearning(): PageResultDTO<ProfileLearningDTO> {
        return pageOf([{ tutorialId: 101, tutorial: profileTutorial(), lastPositionMs: 132000, progressPercent: 18, currentStepIndex: 1, firstViewedAt: now, lastViewedAt: now, completedAt: null, status: 'IN_PROGRESS' }], 1, 20)
    },
    getProfileSaves(): PageResultDTO<ProfileSaveDTO> {
        return pageOf([{ tutorialId: 101, savedAt: now, tutorial: profileTutorial() }], 1, 20)
    },
    getProfileLikes(): PageResultDTO<ProfileLikeDTO> {
        return pageOf([{ tutorialId: 101, likedAt: now, tutorial: profileTutorial() }], 1, 20)
    },
    getProfileFollowingUsers(): PageResultDTO<ProfileFollowingUserDTO> {
        return pageOf([{ followedAt: now, user: { id: 2, username: 'creator', nickname: 'Creator Bob', avatarUrl: avatarBob, level: 4 } }], 1, 20)
    },
    getProfileFollowingCommunities(): PageResultDTO<ProfileFollowingCommunityDTO> {
        return pageOf([{ followedAt: now, community: { id: 1, name: 'Frontend', slug: 'frontend', description: '前端实践', coverUrl: null } }], 1, 20)
    },
    getProfileSubmissions(): PageResultDTO<ProfileSubmissionDTO> {
        return pageOf(
            authoringTutorials.map((item) => ({
                id: Number(item.id),
                title: item.title,
                summary: item.summary,
                coverUrl: item.coverUrl,
                status: item.status === 'PUBLISHED' || item.status === 'ARCHIVED' ? item.status : 'DRAFT',
                reviewStatus: item.reviewStatus,
                rejectedReason: (item as { rejectedReason?: string | null }).rejectedReason ?? null,
                publishedAt: item.status === 'PUBLISHED' ? now : null,
                createdAt: item.createdAt,
                updatedAt: item.updatedAt,
                community: { id: Number(item.community.id), name: item.community.name, slug: item.community.slug },
                primaryVideo: item.primaryVideo
                    ? {
                        id: Number(item.primaryVideo.id),
                        status: item.primaryVideo.status as never,
                        playbackType: item.primaryVideo.playbackType,
                        durationMs: item.primaryVideo.durationMs ?? 0,
                    }
                    : null,
            })),
            1,
            20,
        )
    },
    getPublicUser(userId: string | number): PublicUserProfileResponseDTO {
        const user = mockUsers.find((item) => String(item.id) === String(userId)) ?? mockUsers[1] ?? fallbackUser
        return {
            user: { id: user.id, username: user.username, nickname: user.nickname, avatarUrl: user.avatarUrl ?? null, level: user.level, createdAt: user.createdAt },
            stats: { publishedTutorialCount: 2, followerCount: 128, followingUserCount: 8, followingCommunityCount: 4 },
            viewerState: { authenticated: true, self: user.id === 1, followed: user.id !== 1 },
        }
    },
    getPublicUserTutorials(): PageResultDTO<PublishedTutorialBriefDTO> {
        return pageOf(mockHomeTutorials.map((item) => ({ id: Number(item.id), title: item.title, summary: item.summary, coverUrl: item.cover?.url ?? null, publishedAt: item.publishedAt, updatedAt: now, author: { id: 2, username: 'creator', nickname: 'Creator Bob', avatarUrl: avatarBob, level: 4 }, community: { id: 1, name: 'Frontend', slug: 'frontend' } })), 1, 20)
    },
    search(query: SearchQuery): SearchResponseDTO {
        const items: SearchResultItemDTO[] = [
            ...mockHomeTutorials.map((tutorial) => ({ id: `tutorial-${String(tutorial.id)}`, type: 'TUTORIAL' as const, score: 90, matchedFields: ['TITLE' as const], tutorial: { id: tutorial.id, title: tutorial.title, summary: tutorial.summary, coverUrl: tutorial.cover?.url ?? null, durationMs: tutorial.durationMs, publishedAt: tutorial.publishedAt, author: { id: tutorial.author.id, nickname: tutorial.author.nickname, avatarUrl: tutorial.author.avatar?.url ?? null }, stats: tutorial.stats, viewerState: tutorial.viewerState } })),
            { id: 'user-2', type: 'USER' as const, score: 80, matchedFields: ['NICKNAME' as const], user: { id: 2, username: 'creator', nickname: 'Creator Bob', avatarUrl: avatarBob, level: 'Lv.4', tutorialCount: 2, followerCount: 128, followed: false } },
            ...mockCommunities.map((community) => ({ id: `community-${String(community.id)}`, type: 'COMMUNITY' as const, score: 70, matchedFields: ['COMMUNITY_NAME' as const], community: { id: community.id, slug: community.slug, name: community.name, description: community.description ?? '', avatarUrl: community.coverUrl, tutorialCount: community.tutorialCount, followerCount: community.followerCount, followed: community.followed } })),
        ].filter((item) => query.type === 'ALL' || item.type === query.type)
        return { keyword: query.q, type: query.type, sort: query.sort, page: pageOf(items, query.page, query.size) }
    },
    createResourceSession(file: File, input: UploadResourceInput): UploadSessionDTO {
        const id = `mock-upload-${String(Date.now())}`
        return { uploadSessionId: id, resourceId: Date.now(), resourceType: input.resourceType, ownerType: input.ownerType, ownerId: input.ownerId, purpose: input.purpose, url: URL.createObjectURL(file), uploadUrl: URL.createObjectURL(file), writeToken: null, fileName: file.name, contentType: file.type || null, sizeBytes: file.size, sha256: null, status: 'CREATED', writeTokenExpiresAt: null, expiresAt: now }
    },
}

const authoringTutorials: AuthoringTutorialDetailDTO[] = [
    {
        id: 101,
        title: 'Vue3 交互式播放器实战',
        summary: '从播放器到 Step 同步的完整教程',
        status: 'DRAFT',
        reviewStatus: 'DRAFT',
        community: { id: 1, name: 'Frontend', slug: 'frontend' },
        coverUrl,
        primaryVideo: { id: 501, status: 'READY', playbackType: 'HLS', playbackUrl: videoUrl, posterUrl, durationMs: 720000 },
        hasSource: true,
        hasSubtitle: true,
        updatedAt: now,
        createdAt: '2026-05-30T10:00:00+08:00',
        tracks: [{ id: 7001, kind: 'SUBTITLE', language: 'zh-CN', label: '中文', url: subtitleUrl, status: 'READY' }],
    },
    {
        id: 102,
        title: 'RAG 全栈技术从基础到精通',
        summary: '从知识库到 AI 应用落地的完整教程草稿',
        status: 'PENDING_REVIEW',
        reviewStatus: 'PENDING_REVIEW',
        community: { id: 2, name: 'AI Lab', slug: 'ai-lab' },
        coverUrl: null,
        primaryVideo: { id: 502, status: 'READY', playbackType: 'HLS', playbackUrl: videoUrl, posterUrl, durationMs: 540000 },
        hasSource: true,
        hasSubtitle: false,
        updatedAt: now,
        createdAt: '2026-05-29T10:00:00+08:00',
        tracks: [],
    },
]

const fallbackAuthoringTutorial: AuthoringTutorialDetailDTO = authoringTutorials[0] ?? {
    id: 0,
    title: 'Mock Tutorial',
    summary: 'Mock summary',
    status: 'DRAFT',
    reviewStatus: 'DRAFT',
    community: { id: 1, name: 'Frontend', slug: 'frontend' },
    coverUrl: null,
    primaryVideo: null,
    hasSource: false,
    hasSubtitle: false,
    updatedAt: now,
    createdAt: now,
    tracks: [],
}

export const creatorMockStore = {
    list(query: AuthoringTutorialQuery): AuthoringTutorialPage {
        const keyword = query.keyword?.trim().toLowerCase()
        const filtered = authoringTutorials.filter((item) => {
            const statusMatch = !query.status || query.status === 'ALL' || item.status === query.status || item.reviewStatus === query.status
            const keywordMatch = !keyword || `${item.title} ${item.summary}`.toLowerCase().includes(keyword)
            return statusMatch && keywordMatch
        })
        return pageOf(filtered, query.page, query.size)
    },
    detail(id: string | number): AuthoringTutorialDetailDTO {
        return authoringTutorials.find((item) => String(item.id) === String(id)) ?? fallbackAuthoringTutorial
    },
    create(payload: { title: string; summary: string; communityId: string | number }): AuthoringTutorialDetailDTO {
        const base = fallbackAuthoringTutorial
        const tutorial: AuthoringTutorialDetailDTO = { ...base, id: Date.now(), title: payload.title, summary: payload.summary, community: { id: payload.communityId, name: 'Frontend', slug: 'frontend' }, status: 'DRAFT', reviewStatus: 'DRAFT', createdAt: now, tracks: base.tracks }
        authoringTutorials.unshift(tutorial)
        return tutorial
    },
    async getSource(id: string | number): Promise<string> {
        return getMockTutorialSource(Number(id))
    },
    saveSource(id: string | number, content: string): void {
        setMockTutorialSource(Number(id), content)
    },
    validate(content: string): SourceValidationDTO {
        const stepCount = content.split('\n').filter((line) => line.startsWith('## ')).length
        const errors = stepCount === 0 ? [{ code: 'NO_STEP', message: '至少需要一个二级标题 Step。', stepIndex: null }] : []
        const hints = [{ code: 'COVER_OPTIONAL', message: '封面可选，不影响提交。', stepIndex: null }]
        return { valid: errors.length === 0, stepCount, errors, hints }
    },
    transcode(videoId: string | number, ready = false): TranscodeStatusDTO {
        return { videoId, status: ready ? 'READY' : 'PROCESSING', pipeline: { status: ready ? 'READY' : 'PROCESSING', progress: ready ? 100 : 42, message: ready ? '视频已就绪' : 'mock 转码处理中' } }
    },
    uploadSession(purpose: CreatorUploadPurpose): CreatorUploadSessionDTO {
        return { uploadSessionId: `${purpose}-${String(Date.now())}`, uploadUrl: videoUrl, resourceId: Date.now(), status: 'PENDING' }
    },
    preview(): AuthoringPreviewWorkspaceDTO {
        return { ...(mockWorkspace as unknown as AuthoringPreviewWorkspaceDTO), ready: true, blockers: [] }
    },
    submit(id: string | number): void {
        const tutorial = this.detail(id)
        tutorial.status = 'PENDING_REVIEW'
        tutorial.reviewStatus = 'PENDING_REVIEW'
    },
    withdraw(id: string | number): void {
        const tutorial = this.detail(id)
        tutorial.status = 'WITHDRAWN'
        tutorial.reviewStatus = 'WITHDRAWN'
    },
}

const structureCheck: AdminStructureCheckDTO = {
    valid: true,
    errorCount: 0,
    warningCount: 1,
    issues: [{ level: 'WARNING', code: 'STEP_TIMESTAMP_MISSING', message: 'Step 2 缺少精确时间戳', stepIndex: 2 }],
    parsedSteps: [
        { stepIndex: 1, title: '播放器初始化', timeStartMs: 0, timeEndMs: 120000, brief: '创建播放器组件', issues: [] },
        { stepIndex: 2, title: 'Step 同步', timeStartMs: null, timeEndMs: null, brief: '同步教程步骤', issues: [] },
    ],
}

export const adminMockStore = {
    overview(): AdminReviewOverviewDTO {
        return { pendingCount: 1, approvedCount: 1, rejectedCount: 1 }
    },
    list(query: AdminReviewQuery): AdminReviewPage {
        const items = authoringTutorials
            .filter((item) => ['PENDING_REVIEW', 'APPROVED', 'REJECTED'].includes(item.reviewStatus))
            .map((item) => ({ id: item.id, title: item.title, summary: item.summary, reviewStatus: item.reviewStatus as never, author: { id: 2, nickname: 'Creator Bob', avatarUrl: avatarBob }, community: item.community, durationMs: item.primaryVideo?.durationMs ?? 0, submittedAt: item.updatedAt, coverUrl: item.coverUrl }))
            .filter((item) => query.reviewStatus === 'ALL' || item.reviewStatus === query.reviewStatus)
        return pageOf(items, query.page, query.size)
    },
    detail(id: string | number): Omit<AdminReviewDetailDTO, 'sourceMarkdown'> {
        const tutorial = creatorMockStore.detail(id)
        return { id: tutorial.id, title: tutorial.title, summary: tutorial.summary, reviewStatus: 'PENDING_REVIEW', author: { id: 2, nickname: 'Creator Bob', avatarUrl: avatarBob }, community: tutorial.community, durationMs: tutorial.primaryVideo?.durationMs ?? 0, submittedAt: tutorial.updatedAt, coverUrl: tutorial.coverUrl, video: { id: 501, playbackType: 'HLS', playbackUrl: videoUrl, posterUrl, durationMs: 720000, tracks: [{ kind: 'SUBTITLE', language: 'zh-CN', label: '中文', url: subtitleUrl }] }, structureCheck, reviewRecords: this.records() }
    },
    structure(): AdminStructureCheckDTO {
        return structureCheck
    },
    records(): AdminReviewRecordDTO[] {
        return [{ id: 1, action: 'SUBMIT', operatorName: 'Creator Bob', reason: null, createdAt: now }]
    },
    approve(id: string | number): void {
        const tutorial = creatorMockStore.detail(id)
        tutorial.status = 'PUBLISHED'
        tutorial.reviewStatus = 'APPROVED'
    },
    reject(id: string | number, reason: string): void {
        const tutorial = creatorMockStore.detail(id)
        tutorial.status = 'REJECTED'
        tutorial.reviewStatus = 'REJECTED'
        ;(tutorial as { rejectedReason?: string }).rejectedReason = reason
    },
}

export function mockResourceFromSession(session: UploadSessionDTO): ResourceDTO {
    return {
        id: session.resourceId ?? Date.now(),
        resourceType: session.resourceType,
        url: session.url,
        contentType: session.contentType,
        sizeBytes: session.sizeBytes,
        visibility: session.resourceType === 'AVATAR' || session.resourceType === 'IMAGE' ? 'PUBLIC' : 'PRIVATE',
        status: 'READY',
    }
}
