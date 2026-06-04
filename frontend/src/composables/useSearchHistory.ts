import { ref } from 'vue'

const MAX_HISTORY_ITEMS = 10

function normalizeKeyword(value: unknown): string {
    if (typeof value === 'string' || typeof value === 'number' || typeof value === 'boolean') {
        return String(value).trim()
    }
    return ''
}

function loadItems(storageKey: string): string[] {
    try {
        const raw = localStorage.getItem(storageKey)
        if (!raw) return []
        const parsed: unknown = JSON.parse(raw)
        if (!Array.isArray(parsed)) return []
        return parsed.map(normalizeKeyword).filter(Boolean).slice(0, MAX_HISTORY_ITEMS)
    } catch {
        return []
    }
}

function saveItems(storageKey: string, items: string[]): void {
    localStorage.setItem(storageKey, JSON.stringify(items.slice(0, MAX_HISTORY_ITEMS)))
}

export function useSearchHistory(storageKey: string) {
    const history = ref<string[]>(loadItems(storageKey))

    function addHistory(value: unknown): void {
        const keyword = normalizeKeyword(value)
        if (!keyword) return
        const next = [keyword, ...history.value.filter((item) => item.toLowerCase() !== keyword.toLowerCase())].slice(0, MAX_HISTORY_ITEMS)
        history.value = next
        saveItems(storageKey, next)
    }

    function removeHistory(value: unknown): void {
        const keyword = normalizeKeyword(value)
        if (!keyword) return
        const next = history.value.filter((item) => item.toLowerCase() !== keyword.toLowerCase())
        history.value = next
        saveItems(storageKey, next)
    }

    function clearHistory(): void {
        history.value = []
        localStorage.removeItem(storageKey)
    }

    return {
        history,
        addHistory,
        removeHistory,
        clearHistory,
    }
}
