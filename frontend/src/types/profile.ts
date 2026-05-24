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

export type ProfileCenterViewModel = ProfileCenterDTO
