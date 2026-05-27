const KEY = 'meow-mock-interactions'

interface InteractionState {
    liked: Record<string, boolean>
    saved: Record<string, boolean>
    followed: Record<string, boolean>
}

function readState(): InteractionState {
    const raw = localStorage.getItem(KEY)
    return raw ? (JSON.parse(raw) as InteractionState) : { liked: {}, saved: {}, followed: {} }
}

function writeState(state: InteractionState): void {
    localStorage.setItem(KEY, JSON.stringify(state))
}

export function setMockTutorialLike(tutorialId: string | number, liked: boolean) {
    const state = readState()
    state.liked[String(tutorialId)] = liked
    writeState(state)
    return Promise.resolve({ tutorialId, liked, likeCount: liked ? 13 : 12 })
}

export function setMockTutorialSave(tutorialId: string | number, saved: boolean) {
    const state = readState()
    state.saved[String(tutorialId)] = saved
    writeState(state)
    return Promise.resolve({ tutorialId, saved, saveCount: saved ? 9 : 8 })
}

export function setMockUserFollow(userId: string | number, followed: boolean) {
    const state = readState()
    state.followed[String(userId)] = followed
    writeState(state)
    return Promise.resolve({ userId, followed, followerCount: followed ? 57 : 56 })
}
