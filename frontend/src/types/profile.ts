export type ProfileTab = 'learning' | 'saves' | 'notes' | 'submissions' | 'settings'
export type ProfileDetailDialogType = 'likes' | 'followingUsers' | 'followingCommunities'

export type UserRole = 'USER' | 'CREATOR' | 'ADMIN'
export type UserStatus = 'ACTIVE' | 'DISABLED' | 'LOCKED' | 'BANNED'
export type TutorialStatus = 'DRAFT' | 'PUBLISHED' | 'ARCHIVED' | 'DELETED'
export type TutorialReviewStatus = 'DRAFT' | 'PENDING_REVIEW' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN'
export type LearningStatus = 'IN_PROGRESS' | 'COMPLETED'
export type VideoStatus = 'CREATED' | 'UPLOADED' | 'PROCESSING' | 'READY' | 'FAILED' | 'REPLACED' | 'DELETED'
export type ProfileLearningSort = 'LAST_VIEWED_DESC' | 'FIRST_VIEWED_DESC' | 'PROGRESS_DESC'
export type ProfileSavesSort = 'CREATED_DESC' | 'CREATED_ASC'
export type ProfileSubmissionSort = 'CREATED_DESC' | 'UPDATED_DESC' | 'PUBLISHED_DESC'
export type PublicTutorialSort = 'PUBLISHED_DESC' | 'UPDATED_DESC'

export interface PageResultDTO<T> {
    items: T[]
    page: number
    size: number
    total: number
    hasNext: boolean
}

export interface ProfileUserDTO {
    id: number
    username: string
    nickname: string
    email: string
    avatarUrl: string | null
    profileBackgroundUrl: string | null
    role: UserRole
    status: UserStatus
    level: number
    createdAt: string
    updatedAt: string
}

export interface PublicUserDTO {
    id: number
    username: string
    nickname: string
    avatarUrl: string | null
    profileBackgroundUrl: string | null
    level: number
    createdAt: string
}

export interface ProfileStatsDTO {
    learningCount: number
    completedLearningCount: number
    savedTutorialCount: number
    likedTutorialCount: number
    followingUserCount: number
    followingCommunityCount: number
    submissionCount: number
}

export interface PublicUserStatsDTO {
    publishedTutorialCount: number
    followerCount: number
    followingUserCount: number
    followingCommunityCount: number
}

export interface ViewerStateDTO {
    authenticated: boolean
    self: boolean
    followed: boolean
}

export interface AdminState {
    status: UserStatus
    canBan: boolean
    canUnban: boolean
}

export interface UserBriefDTO {
    id: number
    username: string
    nickname: string
    avatarUrl: string | null
    level: number
}

export interface CommunityBriefDTO {
    id: number
    name: string
    slug: string
    description?: string | null
    coverUrl?: string | null
}

export interface TutorialBriefDTO {
    id: number
    title: string
    summary: string | null
    coverUrl: string | null
    status: TutorialStatus
    reviewStatus: TutorialReviewStatus
    publishedAt: string | null
    updatedAt: string
    author: UserBriefDTO
    community: CommunityBriefDTO
}

export interface PublishedTutorialBriefDTO {
    id: number
    title: string
    summary: string | null
    coverUrl: string | null
    publishedAt: string | null
    updatedAt: string
    author: UserBriefDTO
    community: CommunityBriefDTO
}

export interface ProfileResponseDTO {
    user: ProfileUserDTO
    stats: ProfileStatsDTO
}

export interface ProfileLearningDTO {
    tutorialId: number
    tutorial: TutorialBriefDTO
    lastPositionMs: number
    progressPercent: number
    currentStepIndex: number | null
    firstViewedAt: string
    lastViewedAt: string
    completedAt: string | null
    status: LearningStatus
}

export interface ProfileSaveDTO {
    tutorialId: number
    savedAt: string
    tutorial: TutorialBriefDTO
}

export interface ProfileNoteDTO {
    tutorialId: number
    content: string
    contentType: 'MARKDOWN' | 'HTML' | 'TEXT'
    updatedAt: string | null
    tutorial: TutorialBriefDTO
}

export interface ProfileLikeDTO {
    tutorialId: number
    likedAt: string
    tutorial: TutorialBriefDTO
}

export interface ProfileFollowingUserDTO {
    followedAt: string
    user: UserBriefDTO
}

export interface ProfileFollowingCommunityDTO {
    followedAt: string
    community: CommunityBriefDTO
}

export interface ProfilePrimaryVideoDTO {
    id: number
    status: VideoStatus
    playbackType: string
    durationMs: number
    posterUrl?: string | null
}

export interface ProfileSubmissionDTO {
    id: number
    title: string
    summary: string | null
    coverUrl: string | null
    status: TutorialStatus
    reviewStatus: TutorialReviewStatus
    rejectedReason: string | null
    publishedAt: string | null
    createdAt: string
    updatedAt: string
    community: CommunityBriefDTO
    primaryVideo: ProfilePrimaryVideoDTO | null
}

export interface PublicUserProfileResponseDTO {
    user: PublicUserDTO
    stats: PublicUserStatsDTO
    viewerState: ViewerStateDTO
    adminState?: AdminState | null
}

export interface UpdateProfileInput {
    nickname?: string
    avatarUrl?: string | null
    profileBackgroundUrl?: string | null
}

export interface ChangePasswordInput {
    currentPassword: string
    newPassword: string
}

export interface DeactivateAccountInput {
    password: string
    confirmText: string
}

export interface PageQuery {
    page?: number
    size?: number
    keyword?: string
}

export interface ProfileLearningQuery extends PageQuery {
    status?: LearningStatus
    sort?: ProfileLearningSort
}

export interface ProfileSavesQuery extends PageQuery {
    sort?: ProfileSavesSort
}

export interface ProfileSubmissionsQuery extends PageQuery {
    status?: TutorialStatus
    reviewStatus?: TutorialReviewStatus
    sort?: ProfileSubmissionSort
}

export interface PublicUserTutorialsQuery extends PageQuery {
    sort?: PublicTutorialSort
}

export interface ProfileHeaderViewModel {
    id: number
    username: string
    displayName: string
    email: string
    avatarUrl: string | null
    profileBackgroundUrl: string | null
    role: UserRole
    roleText: string
    level: number
    levelText: string
    status: UserStatus
    statusText: string
    joinedText: string
    stats: {
        learning: number
        completed: number
        saved: number
        liked: number
        followingUsers: number
        followingCommunities: number
        submissions: number
    }
}

export interface ProfileLearningItemViewModel {
    tutorialId: number
    title: string
    authorName: string
    communityName: string
    coverUrl: string | null
    lastViewedText: string
    firstViewedText: string
    lastPositionText: string
    progress: number
    currentStepText: string
    status: LearningStatus
    statusText: string
}

export interface ProfileNoteItemViewModel {
    tutorialId: number
    title: string
    authorName: string
    communityName: string
    coverUrl: string | null
    content: string
    previewText: string
    updatedAtLabel: string
    updatedAtText: string
    contentType: 'MARKDOWN' | 'HTML' | 'TEXT'
}

export interface ProfileSaveItemViewModel {
    tutorialId: number
    title: string
    authorName: string
    communityName: string
    coverUrl: string | null
    savedAtText: string
}

export interface ProfileLikeItemViewModel {
    tutorialId: number
    title: string
    authorName: string
    coverUrl: string | null
    likedAtText: string
}

export interface ProfileFollowingUserViewModel {
    id: number
    username: string
    displayName: string
    avatarUrl: string | null
    levelText: string
    followedAtText: string
}

export interface ProfileFollowingCommunityViewModel {
    id: number
    name: string
    slug: string
    description: string
    coverUrl: string | null
    followedAtText: string
}

export interface ProfileSubmissionItemViewModel {
    id: number
    title: string
    summary: string
    coverUrl: string | null
    communityName: string
    status: TutorialStatus
    reviewStatus: TutorialReviewStatus
    reviewStatusText: string
    statusText: string
    statusColor: string
    rejectedReason: string | null
    publishedAtText: string
    createdAtText: string
    updatedAtText: string
    primaryVideoText: string
}

export interface PublicProfileHeaderViewModel {
    id: number
    username: string
    displayName: string
    avatarUrl: string | null
    profileBackgroundUrl: string | null
    levelText: string
    joinedText: string
    followed: boolean
    self: boolean
    authenticated: boolean
    adminState?: AdminState | null
    stats: {
        publishedTutorials: number
        followers: number
        followingUsers: number
        followingCommunities: number
    }
}

export interface PublicTutorialItemViewModel {
    id: number
    title: string
    summary: string
    coverUrl: string | null
    communityName: string
    publishedAtText: string
}

export type ProfileLearningPageViewModel = PageResultDTO<ProfileLearningItemViewModel>
export type ProfileNotesPageViewModel = PageResultDTO<ProfileNoteItemViewModel>
export type ProfileSavesPageViewModel = PageResultDTO<ProfileSaveItemViewModel>
export type ProfileLikesPageViewModel = PageResultDTO<ProfileLikeItemViewModel>
export type ProfileFollowingUsersPageViewModel = PageResultDTO<ProfileFollowingUserViewModel>
export type ProfileFollowingCommunitiesPageViewModel = PageResultDTO<ProfileFollowingCommunityViewModel>
export type ProfileSubmissionsPageViewModel = PageResultDTO<ProfileSubmissionItemViewModel>
export type PublicUserTutorialsPageViewModel = PageResultDTO<PublicTutorialItemViewModel>
