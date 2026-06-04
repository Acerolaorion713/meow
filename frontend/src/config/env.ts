export const env = {
    apiBaseUrl: import.meta.env.VITE_API_BASE_URL ?? '',
    debug: import.meta.env.VITE_DEBUG === 'true',
}
