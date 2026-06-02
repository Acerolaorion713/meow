export type ApiMode = 'mock' | 'real'

const rawApiMode = import.meta.env.VITE_API_MODE ?? 'mock'
const apiMode: ApiMode = rawApiMode === 'real' || rawApiMode === 'mock' ? rawApiMode : 'mock'

if (rawApiMode !== apiMode && import.meta.env.DEV) {
    console.warn(`[Meow] Invalid VITE_API_MODE "${String(rawApiMode)}", fallback to mock.`)
}

export const env = {
    apiMode,
    apiBaseUrl: import.meta.env.VITE_API_BASE_URL ?? '',
    debug: import.meta.env.VITE_DEBUG === 'true',
}

export const isMockMode = env.apiMode === 'mock'
