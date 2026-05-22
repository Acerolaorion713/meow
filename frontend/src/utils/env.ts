export function isMockEnabled(): boolean {
    const value = import.meta.env.VITE_USE_MOCK
    return value !== 'false'
}
