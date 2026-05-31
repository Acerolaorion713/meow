import { request } from '@/utils/api'

export function likeRealTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: true; likeCount: number }> {
    return request<{ tutorialId: string | number; liked: true; likeCount: number }>(
        `/api/tutorials/${String(tutorialId)}/like`,
        { method: 'POST' },
    )
}

export function unlikeRealTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; liked: false; likeCount: number }> {
    return request<{ tutorialId: string | number; liked: false; likeCount: number }>(
        `/api/tutorials/${String(tutorialId)}/like`,
        { method: 'DELETE' },
    )
}

export function saveRealTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: true; saveCount: number }> {
    return request<{ tutorialId: string | number; saved: true; saveCount: number }>(
        `/api/tutorials/${String(tutorialId)}/save`,
        { method: 'POST' },
    )
}

export function unsaveRealTutorial(
    tutorialId: string | number,
): Promise<{ tutorialId: string | number; saved: false; saveCount: number }> {
    return request<{ tutorialId: string | number; saved: false; saveCount: number }>(
        `/api/tutorials/${String(tutorialId)}/save`,
        { method: 'DELETE' },
    )
}

export function followRealUser(
    userId: string | number,
): Promise<{ userId: string | number; followed: true; followerCount: number }> {
    return request<{ userId: string | number; followed: true; followerCount: number }>(
        `/api/users/${String(userId)}/follow`,
        { method: 'POST' },
    )
}

export function unfollowRealUser(
    userId: string | number,
): Promise<{ userId: string | number; followed: false; followerCount: number }> {
    return request<{ userId: string | number; followed: false; followerCount: number }>(
        `/api/users/${String(userId)}/follow`,
        { method: 'DELETE' },
    )
}
