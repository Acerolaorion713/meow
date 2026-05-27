import type { ProfileBackendDTO, ProfileCenterDTO, ProfileTutorialDTO } from '@/types/profile'

function isProfileCenterDTO(dto: ProfileCenterDTO | ProfileBackendDTO): dto is ProfileCenterDTO {
    return 'learning' in dto
}

function learningTutorial(item: ProfileBackendDTO['recentLearning'][number], user: ProfileBackendDTO['user']): ProfileTutorialDTO {
    return {
        id: item.tutorialId,
        title: item.title,
        summary: '',
        cover: item.cover,
        author: {
            id: user.id,
            nickname: user.nickname,
            avatar: user.avatarUrl ? { resourceId: user.id, url: user.avatarUrl } : null,
        },
        category: 'Tutorial',
        durationMs: 0,
    }
}

export function adaptProfileCenter(dto: ProfileCenterDTO | ProfileBackendDTO): ProfileCenterDTO {
    if (isProfileCenterDTO(dto)) return dto

    return {
        user: {
            id: dto.user.id,
            displayName: dto.user.nickname,
            username: dto.user.username,
            bio: '',
            avatar: dto.user.avatarUrl ? { resourceId: dto.user.id, url: dto.user.avatarUrl } : null,
            cover: null,
            stats: {
                tutorials: dto.stats.tutorialCount,
                stepsDone: dto.recentLearning.length,
                notes: 0,
                favorites: dto.stats.savedCount,
                submissions: dto.stats.tutorialCount,
            },
        },
        learning: dto.recentLearning.map((item, index) => ({
            id: Number(item.tutorialId) || index + 1,
            tutorial: learningTutorial(item, dto.user),
            currentStep: item.currentStepIndex ?? 0,
            totalSteps: 0,
            lastLearningTime: item.updatedAt,
            status: item.progressPercent >= 1 ? 'COMPLETED' : 'IN_PROGRESS',
        })),
        notes: [],
        favorites: dto.savedTutorials,
        submissions: dto.createdTutorials,
        settings: {
            learningReminders: true,
            communityInteractions: true,
        },
    }
}
