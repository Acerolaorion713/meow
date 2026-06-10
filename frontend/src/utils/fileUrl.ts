import { API_BASE_URL } from '@/api/env'

export function resolveFileUrl(url: string | null | undefined): string {
    const normalizedUrl = url?.trim()
    if (!normalizedUrl) return ''
    if (/^https?:\/\//i.test(normalizedUrl)) return normalizedUrl

    const browserOrigin = typeof window === 'undefined' ? 'http://localhost' : window.location.origin
    const apiBase = API_BASE_URL.trim() || '/'
    const apiOrigin = new URL(apiBase, browserOrigin).origin
    const filePath = normalizedUrl.startsWith('/') ? normalizedUrl : `/${normalizedUrl}`
    return new URL(filePath, apiOrigin).toString()
}
