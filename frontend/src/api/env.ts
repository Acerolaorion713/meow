export type ApiMode = 'mock' | 'hybrid' | 'real'

function normalizeApiMode(value: unknown): ApiMode {
    return value === 'hybrid' || value === 'real' || value === 'mock' ? value : 'mock'
}

export const API_MODE: ApiMode = normalizeApiMode(import.meta.env.VITE_API_MODE)

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'

export type ApiFeature =
    | 'auth'
    | 'currentUser'
    | 'communities'
    | 'communityFollow'
    | 'homeFeed'
    | 'continueLearning'
    | 'workspace'
    | 'progress'
    | 'resourceUpload'
    | 'mediaPipeline'
    | 'comments'
    | 'tutorialLike'
    | 'tutorialSave'
    | 'userFollow'
    | 'profile'
    | 'notes'
    | 'communityTutorials'

const REAL_READY_FEATURES = new Set<ApiFeature>([
    'auth',
    'currentUser',
    'communities',
    'communityFollow',
    'homeFeed',
    'continueLearning',
    'workspace',
    'progress',
    'resourceUpload',
    'mediaPipeline',
])

export function isMockMode(): boolean {
    return API_MODE === 'mock'
}

export function isHybridMode(): boolean {
    return API_MODE === 'hybrid'
}

export function isRealMode(): boolean {
    return API_MODE === 'real'
}

export function shouldUseRealApi(feature: ApiFeature): boolean {
    if (API_MODE === 'real') return true
    if (API_MODE === 'mock') return false
    return REAL_READY_FEATURES.has(feature)
}
