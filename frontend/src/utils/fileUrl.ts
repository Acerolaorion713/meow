import { API_BASE_URL } from '@/api/env'

export function resolveFileUrl(url: string | null | undefined): string {
    if (!url) return ''
    if (/^https?:\/\//i.test(url)) return url

    const base = /^https?:\/\//i.test(API_BASE_URL) ? API_BASE_URL : new URL(API_BASE_URL || '/', window.location.origin).toString()
    return new URL(url, base).toString()
}
