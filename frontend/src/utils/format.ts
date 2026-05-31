export function formatDuration(durationMs: number): string {
    const totalSeconds = Math.max(0, Math.floor(durationMs / 1000))
    const hours = Math.floor(totalSeconds / 3600)
    const minutes = Math.floor((totalSeconds % 3600) / 60)
    const seconds = totalSeconds % 60

    if (hours > 0) {
        return `${String(hours)}:${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
    }

    return `${String(minutes)}:${String(seconds).padStart(2, '0')}`
}

export function formatCompactNumber(value: number): string {
    if (value >= 100_000_000) {
        return `${String(Number.parseFloat((value / 100_000_000).toFixed(1)))}\u4ebf`
    }
    if (value >= 10_000) {
        return `${String(Number.parseFloat((value / 10_000).toFixed(value >= 100_000 ? 0 : 1)))}\u4e07`
    }
    if (value >= 1_000) {
        return `${String(Number.parseFloat((value / 1_000).toFixed(1)))}K`
    }
    return String(value)
}

export function formatCount(value = 0): string {
    return formatCompactNumber(value)
}

export function formatViewLabel(value: number): string {
    return `${formatCompactNumber(value)} \u6b21\u89c2\u770b`
}

export function formatMemberLabel(value: number): string {
    return `${formatCompactNumber(value)} \u4f4d\u6210\u5458`
}

export function formatGrowthLabel(value: number): string {
    const percent = Math.round(value * 100)
    return `${percent >= 0 ? '+' : ''}${String(percent)}% \u672c\u5468`
}

export function formatDate(value?: string): string {
    if (!value) return ''
    return new Intl.DateTimeFormat('zh-CN', { year: 'numeric', month: 'short', day: 'numeric' }).format(new Date(value))
}

export function formatRelativeTime(value: string): string {
    const publishedAt = new Date(value)
    const now = new Date()
    const diffMs = now.getTime() - publishedAt.getTime()
    if (Number.isNaN(publishedAt.getTime()) || diffMs < 0) {
        return value
    }

    const minute = 60 * 1000
    const hour = 60 * minute
    const day = 24 * hour
    const month = 30 * day
    const year = 365 * day

    if (diffMs < minute) return '\u521a\u521a'
    if (diffMs < hour) return `${String(Math.max(1, Math.floor(diffMs / minute)))} \u5206\u949f\u524d`
    if (diffMs < day) return `${String(Math.floor(diffMs / hour))} \u5c0f\u65f6\u524d`
    if (diffMs < month) return `${String(Math.floor(diffMs / day))} \u5929\u524d`
    if (diffMs < year) return `${String(Math.floor(diffMs / month))} \u4e2a\u6708\u524d`
    return `${String(Math.floor(diffMs / year))} \u5e74\u524d`
}

export const formatPublishedLabel = formatRelativeTime
