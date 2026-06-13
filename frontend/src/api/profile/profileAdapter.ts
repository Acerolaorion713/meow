import { formatDate, formatDuration, formatRelativeTime } from '@/utils/format'
import { resolveFileUrl } from '@/utils/fileUrl'
import type {
    PageResultDTO,
    ProfileFollowingCommunitiesPageViewModel,
    ProfileFollowingCommunityDTO,
    ProfileFollowingUsersPageViewModel,
    ProfileFollowingUserDTO,
    ProfileHeaderViewModel,
    ProfileLearningDTO,
    ProfileLearningPageViewModel,
    ProfileLikeDTO,
    ProfileLikesPageViewModel,
    ProfileNoteDTO,
    ProfileNotesPageViewModel,
    ProfileResponseDTO,
    ProfileSaveDTO,
    ProfileSavesPageViewModel,
    ProfileSubmissionDTO,
    ProfileSubmissionsPageViewModel,
    PublicProfileHeaderViewModel,
    PublicTutorialItemViewModel,
    PublicUserProfileResponseDTO,
    PublicUserTutorialsPageViewModel,
    PublishedTutorialBriefDTO,
    TutorialReviewStatus,
    TutorialStatus,
    UserRole,
    UserStatus,
    VideoStatus,
} from '@/types/profile'

function roleText(role: UserRole): string {
    const map: Record<UserRole, string> = {
        USER: '普通用户',
        CREATOR: '创作者',
        ADMIN: '管理员',
    }
    return map[role]
}

function statusText(status: UserStatus): string {
    const map: Record<UserStatus, string> = {
        ACTIVE: '正常',
        DISABLED: '已注销',
        LOCKED: '已锁定',
        BANNED: '已封禁',
    }
    return map[status]
}

function learningStatusText(status: ProfileLearningDTO['status']): string {
    return status === 'COMPLETED' ? '已完成' : '进行中'
}

function reviewStatusText(status: TutorialReviewStatus): string {
    const map: Record<TutorialReviewStatus, string> = {
        DRAFT: '草稿',
        PENDING_REVIEW: '待审核',
        APPROVED: '已通过',
        REJECTED: '未通过',
        WITHDRAWN: '已撤回',
    }
    return map[status]
}

function videoStatusText(status: VideoStatus): string {
    const map: Record<VideoStatus, string> = {
        CREATED: '已创建',
        UPLOADED: '已上传',
        PROCESSING: '处理中',
        READY: '已就绪',
        FAILED: '处理失败',
        REPLACED: '已替换',
        DELETED: '已删除',
    }
    return map[status]
}

function safeSummary(value: string | null): string {
    const summary = value?.trim()
    return summary === undefined || summary.length === 0 ? '暂无摘要' : summary
}

function progressPercent(value: number): number {
    return Math.round(Math.min(Math.max(value, 0), 1) * 100)
}

function formatOptionalDate(value: string | null | undefined): string {
    return value ? formatDate(value) : '-'
}

function stripNoteMarkup(content: string, contentType: ProfileNoteDTO['contentType']): string {
    const source = content.trim()
    if (!source) return ''
    if (contentType === 'HTML') {
        return source.replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim()
    }
    return source
        .replace(/```[\s\S]*?```/g, ' ')
        .replace(/`([^`]+)`/g, '$1')
        .replace(/^#{1,6}\s+/gm, '')
        .replace(/!\[([^\]]*)\]\(([^)]+)\)/g, '$1')
        .replace(/\[([^\]]+)\]\(([^)]+)\)/g, '$1')
        .replace(/[*_~>#-]/g, ' ')
        .replace(/\s+/g, ' ')
        .trim()
}

function adaptPage<T, U>(page: PageResultDTO<T>, mapper: (item: T) => U): PageResultDTO<U> {
    return {
        items: page.items.map(mapper),
        page: page.page,
        size: page.size,
        total: page.total,
        hasNext: page.hasNext,
    }
}

export function mapSubmissionStatus(
    status: TutorialStatus,
    reviewStatus: TutorialReviewStatus,
): { text: string; color: string } {
    if (reviewStatus === 'PENDING_REVIEW') return { text: '审核中', color: 'warning' }
    if (status === 'PUBLISHED' && reviewStatus === 'APPROVED') return { text: '已发布', color: 'success' }
    if (reviewStatus === 'REJECTED') return { text: '未通过', color: 'error' }
    if (reviewStatus === 'WITHDRAWN') return { text: '已撤回', color: 'default' }
    if (status === 'ARCHIVED') return { text: '已归档', color: 'default' }
    return { text: '草稿', color: 'default' }
}

export function adaptProfileHeader(dto: ProfileResponseDTO): ProfileHeaderViewModel {
    return {
        id: dto.user.id,
        username: dto.user.username,
        displayName: dto.user.nickname,
        email: dto.user.email,
        avatarUrl: dto.user.avatarUrl ? resolveFileUrl(dto.user.avatarUrl) : null,
        profileBackgroundUrl: dto.user.profileBackgroundUrl ? resolveFileUrl(dto.user.profileBackgroundUrl) : null,
        role: dto.user.role,
        roleText: roleText(dto.user.role),
        level: dto.user.level,
        levelText: `Lv.${String(dto.user.level)}`,
        status: dto.user.status,
        statusText: statusText(dto.user.status),
        joinedText: formatDate(dto.user.createdAt),
        stats: {
            learning: dto.stats.learningCount,
            completed: dto.stats.completedLearningCount,
            saved: dto.stats.savedTutorialCount,
            liked: dto.stats.likedTutorialCount,
            followingUsers: dto.stats.followingUserCount,
            followingCommunities: dto.stats.followingCommunityCount,
            submissions: dto.stats.submissionCount,
        },
    }
}

export function adaptProfileLearningPage(page: PageResultDTO<ProfileLearningDTO>): ProfileLearningPageViewModel {
    return adaptPage(page, (item) => ({
        tutorialId: item.tutorialId,
        title: item.tutorial.title,
        authorName: item.tutorial.author.nickname,
        communityName: item.tutorial.community.name,
        coverUrl: item.tutorial.coverUrl ? resolveFileUrl(item.tutorial.coverUrl) : null,
        lastViewedText: formatRelativeTime(item.lastViewedAt),
        firstViewedText: formatDate(item.firstViewedAt),
        lastPositionText: formatDuration(item.lastPositionMs),
        progress: progressPercent(item.progressPercent),
        currentStepText: item.currentStepIndex === null ? '-' : `Step ${String(item.currentStepIndex)}`,
        status: item.status,
        statusText: learningStatusText(item.status),
    }))
}

export function adaptProfileSavesPage(page: PageResultDTO<ProfileSaveDTO>): ProfileSavesPageViewModel {
    return adaptPage(page, (item) => ({
        tutorialId: item.tutorialId,
        title: item.tutorial.title,
        authorName: item.tutorial.author.nickname,
        communityName: item.tutorial.community.name,
        coverUrl: item.tutorial.coverUrl ? resolveFileUrl(item.tutorial.coverUrl) : null,
        savedAtText: formatRelativeTime(item.savedAt),
    }))
}

export function adaptProfileNotesPage(page: PageResultDTO<ProfileNoteDTO>): ProfileNotesPageViewModel {
    return adaptPage(page, (item) => ({
        tutorialId: item.tutorialId,
        title: item.tutorial.title,
        authorName: item.tutorial.author.nickname,
        communityName: item.tutorial.community.name,
        coverUrl: item.tutorial.coverUrl ? resolveFileUrl(item.tutorial.coverUrl) : null,
        content: item.content,
        previewText: stripNoteMarkup(item.content, item.contentType).slice(0, 180) || '暂无笔记内容',
        updatedAtLabel: item.updatedAt ? formatDate(item.updatedAt) : '-',
        updatedAtText: item.updatedAt ? formatRelativeTime(item.updatedAt) : '-',
        contentType: item.contentType,
    }))
}

export function adaptProfileLikesPage(page: PageResultDTO<ProfileLikeDTO>): ProfileLikesPageViewModel {
    return adaptPage(page, (item) => ({
        tutorialId: item.tutorialId,
        title: item.tutorial.title,
        authorName: item.tutorial.author.nickname,
        coverUrl: item.tutorial.coverUrl ? resolveFileUrl(item.tutorial.coverUrl) : null,
        likedAtText: formatRelativeTime(item.likedAt),
    }))
}

export function adaptProfileFollowingUsersPage(
    page: PageResultDTO<ProfileFollowingUserDTO>,
): ProfileFollowingUsersPageViewModel {
    return adaptPage(page, (item) => ({
        id: item.user.id,
        username: item.user.username,
        displayName: item.user.nickname,
        avatarUrl: item.user.avatarUrl ? resolveFileUrl(item.user.avatarUrl) : null,
        levelText: `Lv.${String(item.user.level)}`,
        followedAtText: formatRelativeTime(item.followedAt),
    }))
}

export function adaptProfileFollowingCommunitiesPage(
    page: PageResultDTO<ProfileFollowingCommunityDTO>,
): ProfileFollowingCommunitiesPageViewModel {
    return adaptPage(page, (item) => ({
        id: item.community.id,
        name: item.community.name,
        slug: item.community.slug,
        description: item.community.description ?? '暂无简介',
        coverUrl: item.community.coverUrl ? resolveFileUrl(item.community.coverUrl) : null,
        followedAtText: formatRelativeTime(item.followedAt),
    }))
}

export function adaptProfileSubmissionsPage(page: PageResultDTO<ProfileSubmissionDTO>): ProfileSubmissionsPageViewModel {
    return adaptPage(page, (item) => {
        const status = mapSubmissionStatus(item.status, item.reviewStatus)
        return {
            id: item.id,
            title: item.title,
            summary: safeSummary(item.summary),
            coverUrl: item.coverUrl ? resolveFileUrl(item.coverUrl) : item.primaryVideo?.posterUrl ? resolveFileUrl(item.primaryVideo.posterUrl) : null,
            communityName: item.community.name,
            status: item.status,
            reviewStatus: item.reviewStatus,
            reviewStatusText: reviewStatusText(item.reviewStatus),
            statusText: status.text,
            statusColor: status.color,
            rejectedReason: item.rejectedReason,
            publishedAtText: formatOptionalDate(item.publishedAt),
            createdAtText: formatDate(item.createdAt),
            updatedAtText: formatRelativeTime(item.updatedAt),
            primaryVideoText: item.primaryVideo
                ? `${videoStatusText(item.primaryVideo.status)} · ${item.primaryVideo.playbackType} · ${formatDuration(item.primaryVideo.durationMs)}`
                : '无主视频',
        }
    })
}

export function adaptPublicUserProfile(dto: PublicUserProfileResponseDTO): PublicProfileHeaderViewModel {
    return {
        id: dto.user.id,
        username: dto.user.username,
        displayName: dto.user.nickname,
        avatarUrl: dto.user.avatarUrl ? resolveFileUrl(dto.user.avatarUrl) : null,
        profileBackgroundUrl: dto.user.profileBackgroundUrl ? resolveFileUrl(dto.user.profileBackgroundUrl) : null,
        levelText: `Lv.${String(dto.user.level)}`,
        joinedText: formatDate(dto.user.createdAt),
        followed: dto.viewerState.followed,
        self: dto.viewerState.self,
        authenticated: dto.viewerState.authenticated,
        adminState: dto.adminState ?? null,
        stats: {
            publishedTutorials: dto.stats.publishedTutorialCount,
            followers: dto.stats.followerCount,
            followingUsers: dto.stats.followingUserCount,
            followingCommunities: dto.stats.followingCommunityCount,
        },
    }
}

function adaptPublicTutorial(item: PublishedTutorialBriefDTO): PublicTutorialItemViewModel {
    return {
        id: item.id,
        title: item.title,
        summary: safeSummary(item.summary),
        coverUrl: item.coverUrl ? resolveFileUrl(item.coverUrl) : null,
        communityName: item.community.name,
        publishedAtText: formatOptionalDate(item.publishedAt),
    }
}

export function adaptPublicUserTutorialsPage(
    page: PageResultDTO<PublishedTutorialBriefDTO>,
): PublicUserTutorialsPageViewModel {
    return adaptPage(page, adaptPublicTutorial)
}
