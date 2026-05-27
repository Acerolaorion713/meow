export interface ApiResponse<T> {
    code: number
    message: string
    data: T | null
}

export interface PageResponse<T> {
    items: T[]
    page: number
    size: number
    total: number
    hasNext: boolean
}

export type ApiSort = 'RECOMMENDED' | 'LATEST' | 'HOT'
