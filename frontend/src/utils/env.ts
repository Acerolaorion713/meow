export function isMockEnabled(): boolean {
    const mode = import.meta.env.VITE_API_MODE
    if (mode) return mode === 'mock'

    const value = import.meta.env.VITE_USE_MOCK
    return value !== 'false'
}
