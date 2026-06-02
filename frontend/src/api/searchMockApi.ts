import type { SearchQuery, SearchResponseDTO, SearchResultItemDTO } from '@/types/search'

async function loadResults(): Promise<SearchResultItemDTO[]> {
    const response = await fetch('/mock/search/search-results.json')
    if (!response.ok) throw new Error('搜索 mock 数据加载失败')
    return (await response.json()) as SearchResultItemDTO[]
}

function matchesKeyword(item: SearchResultItemDTO, keyword: string): boolean {
    const q = keyword.trim().toLowerCase()
    if (!q) return true
    const haystack = [
        item.tutorial?.title,
        item.tutorial?.summary,
        item.tutorial?.author.nickname,
        item.user?.nickname,
        item.user?.username,
        item.community?.name,
        item.community?.description,
    ]
        .filter((value): value is string => typeof value === 'string')
        .join(' ')
        .toLowerCase()
    return haystack.includes(q)
}

export async function searchMockApi(query: SearchQuery): Promise<SearchResponseDTO> {
    const all = await loadResults()
    const filtered = all
        .filter((item) => query.type === 'ALL' || item.type === query.type)
        .filter((item) => matchesKeyword(item, query.q))
        .sort((a, b) => {
            if (query.sort === 'HOT') {
                const hotA = a.tutorial?.stats.likeCount ?? a.user?.followerCount ?? a.community?.followerCount ?? 0
                const hotB = b.tutorial?.stats.likeCount ?? b.user?.followerCount ?? b.community?.followerCount ?? 0
                return hotB - hotA
            }
            if (query.sort === 'LATEST') {
                return (b.tutorial?.publishedAt ?? '').localeCompare(a.tutorial?.publishedAt ?? '')
            }
            return b.score - a.score
        })
    const start = (query.page - 1) * query.size
    const items = filtered.slice(start, start + query.size)
    return {
        keyword: query.q,
        type: query.type,
        sort: query.sort,
        page: {
            items,
            page: query.page,
            size: query.size,
            total: filtered.length,
            hasNext: start + query.size < filtered.length,
        },
    }
}
