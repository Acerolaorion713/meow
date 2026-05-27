import type { HomeResourceRefDTO } from '@/types/home'

export interface ProfileStatsDTO {
    tutorials: number
    stepsDone: number
    notes: number
    favorites: number
    submissions: number
}

export interface ProfileUserDTO {
    id: number | string
    displayName: string
    username: string
    bio: string
    avatar: HomeResourceRefDTO | null
    cover: HomeResourceRefDTO | null
    stats: ProfileStatsDTO
}

export interface ProfileTutorialDTO {
    id: number | string
    title: string
    summary: string
    cover: HomeResourceRefDTO | null
    author: {
        id: number | string
        nickname: string
        avatar: HomeResourceRefDTO | null
    }
    category: string
    durationMs: number
}

export interface ProfileLearningDTO {
    id: number
    tutorial: ProfileTutorialDTO
    currentStep: number
    totalSteps: number
    lastLearningTime: string
    status: 'IN_PROGRESS' | 'COMPLETED'
}

export interface ProfileNoteDTO {
    id: number
    tutorial: ProfileTutorialDTO
    tags: string[]
    updatedTime: string
    contentSnippet: string
}

export interface ProfileFavoriteDTO {
    id: number
    tutorial: ProfileTutorialDTO
    difficulty: string
    progress: number
    favoriteTime: string
}

export interface ProfileSubmissionDTO {
    id: number | string
    tutorialId: number | string
    title: string
    status: 'DRAFT' | 'PUBLISHED'
    stepCount: number
    lastEdited: string
}

export interface ProfileSettingsDTO {
    learningReminders: boolean
    communityInteractions: boolean
}

export interface ProfileCenterDTO {
    user: ProfileUserDTO
    learning: ProfileLearningDTO[]
    notes: ProfileNoteDTO[]
    favorites: ProfileFavoriteDTO[]
    submissions: ProfileSubmissionDTO[]
    settings: ProfileSettingsDTO
}

export interface ProfileBackendDTO {
    user: {
        id: number | string
        username: string
        nickname: string
        email: string
        avatarUrl: string | null
        role: 'USER' | 'ADMIN'
        status: 'ACTIVE' | 'DISABLED' | 'LOCKED'
    }
    stats: {
        tutorialCount: number
        likedCount: number
        savedCount: number
        followingCount: number
        followerCount: number
    }
    recentLearning: {
        tutorialId: number | string
        title: string
        cover: HomeResourceRefDTO | null
        lastPositionMs: number
        progressPercent: number
        currentStepIndex: number | null
        updatedAt: string
    }[]
    savedTutorials: ProfileFavoriteDTO[]
    createdTutorials: ProfileSubmissionDTO[]
}

export type ProfileCenterViewModel = ProfileCenterDTO
