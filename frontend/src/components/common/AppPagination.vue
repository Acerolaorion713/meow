<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(defineProps<{
    page: number
    total: number
    size: number
    disabled?: boolean
    maxVisible?: number
    ariaLabel?: string
}>(), {
    disabled: false,
    maxVisible: 5,
    ariaLabel: '分页导航',
})

const emit = defineEmits<{
    'update:page': [page: number]
    change: [page: number]
}>()

const totalPages = computed(() => Math.max(1, Math.ceil(Math.max(0, props.total) / Math.max(1, props.size))))
const currentPage = computed(() => Math.min(Math.max(1, props.page), totalPages.value))
const visiblePages = computed(() => {
    const maxVisible = Math.max(1, props.maxVisible)
    if (totalPages.value <= maxVisible) {
        return Array.from({ length: totalPages.value }, (_, index) => index + 1)
    }

    const half = Math.floor(maxVisible / 2)
    let start = currentPage.value - half
    let end = currentPage.value + half

    if (start < 1) {
        start = 1
        end = maxVisible
    }

    if (end > totalPages.value) {
        end = totalPages.value
        start = totalPages.value - maxVisible + 1
    }

    return Array.from({ length: end - start + 1 }, (_, index) => start + index)
})

function goToPage(page: number): void {
    const nextPage = Math.min(Math.max(1, page), totalPages.value)
    if (props.disabled || nextPage === currentPage.value) return
    emit('update:page', nextPage)
    emit('change', nextPage)
}
</script>

<template>
    <nav class="app-pagination" :aria-label="ariaLabel">
        <button
            class="app-pagination__button app-pagination__button--icon"
            type="button"
            :disabled="disabled || currentPage <= 1"
            aria-label="上一页"
            @click="goToPage(currentPage - 1)"
        >
            <v-icon icon="mdi-chevron-left" size="20" />
        </button>

        <button
            v-for="visiblePage in visiblePages"
            :key="visiblePage"
            class="app-pagination__button"
            :class="{ 'app-pagination__button--active': visiblePage === currentPage }"
            type="button"
            :disabled="disabled"
            :aria-current="visiblePage === currentPage ? 'page' : undefined"
            :aria-disabled="visiblePage === currentPage ? 'true' : undefined"
            :aria-label="`第 ${visiblePage} 页`"
            @click="goToPage(visiblePage)"
        >
            {{ visiblePage }}
        </button>

        <button
            class="app-pagination__button app-pagination__button--icon"
            type="button"
            :disabled="disabled || currentPage >= totalPages"
            aria-label="下一页"
            @click="goToPage(currentPage + 1)"
        >
            <v-icon icon="mdi-chevron-right" size="20" />
        </button>
    </nav>
</template>

<style scoped>
.app-pagination {
    display: inline-flex;
    height: 44px;
    max-width: 100%;
    align-items: center;
    justify-content: center;
    gap: 4px;
    overflow-x: auto;
    padding: 4px 8px;
    border: 1px solid rgba(var(--v-theme-primary), 0.12);
    border-radius: 999px;
    background: rgba(var(--v-theme-surface), 0.82);
    box-shadow: 0 8px 24px rgba(30, 24, 48, 0.08);
}

.app-pagination__button {
    display: inline-grid;
    width: 32px;
    height: 32px;
    flex: 0 0 auto;
    place-items: center;
    border: 0;
    border-radius: 10px;
    outline: none;
    background: transparent;
    color: rgb(var(--v-theme-on-surface-variant));
    cursor: pointer;
    font: inherit;
    font-size: 0.88rem;
    font-weight: 600;
    letter-spacing: 0;
    line-height: 1;
    transition:
        background-color 0.16s ease,
        color 0.16s ease,
        transform 0.12s ease,
        box-shadow 0.16s ease;
}

.app-pagination__button:hover:not(:disabled, .app-pagination__button--active) {
    background: rgba(var(--v-theme-primary), 0.08);
    color: rgb(var(--v-theme-on-surface));
}

.app-pagination__button:active:not(:disabled) {
    background: rgba(var(--v-theme-primary), 0.14);
    transform: scale(0.96);
}

.app-pagination__button:focus-visible {
    box-shadow: 0 0 0 3px rgba(var(--v-theme-primary), 0.22);
}

.app-pagination__button:disabled {
    color: rgba(var(--v-theme-on-surface-variant), 0.32);
    cursor: default;
}

.app-pagination__button--active,
.app-pagination__button--active:disabled {
    background: rgb(var(--v-theme-primary));
    color: rgb(var(--v-theme-on-primary));
}

@media (max-width: 420px) {
    .app-pagination {
        gap: 2px;
        padding-inline: 6px;
    }

    .app-pagination__button {
        width: 30px;
        height: 30px;
    }
}
</style>
