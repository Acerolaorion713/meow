<script setup lang="ts">
import type { SearchQuery } from '@/types/search'

defineProps<{
    query: SearchQuery
    tabs: readonly { value: string; label: string; icon?: string }[]
    sorts: readonly { value: string; label: string }[]
}>()

const emit = defineEmits<{
    updateQuery: [patch: Partial<SearchQuery>]
}>()
</script>

<template>
    <section class="search-toolbar">
        <div class="search-toolbar__group">
            <p class="search-toolbar__label">当前搜索范围</p>
            <div class="search-pills" role="tablist">
                <v-btn
                    v-for="tab in tabs"
                    :key="tab.value"
                    :color="query.type === tab.value ? 'surface-variant' : undefined"
                    :variant="query.type === tab.value ? 'flat' : 'outlined'"
                    class="search-pill"
                    :class="{ 'search-pill--active': query.type === tab.value }"
                    @click="emit('updateQuery', { type: tab.value as SearchQuery['type'], page: 1 })"
                >
                    <v-icon v-if="tab.icon" :icon="tab.icon" size="22" />
                    {{ tab.label }}
                </v-btn>
            </div>
            <div class="search-toolbar__future">
                <v-chip size="small" variant="tonal" color="primary" prepend-icon="mdi-code-tags">
                    步骤 / 代码检索即将开放
                </v-chip>
            </div>
        </div>
        <div class="search-toolbar__group search-toolbar__group--sort">
            <p class="search-toolbar__label">排序方式</p>
            <v-select
                :model-value="query.sort"
                :items="sorts"
                item-title="label"
                item-value="value"
                density="compact"
                variant="outlined"
                hide-details
                class="search-sort"
                menu-icon="mdi-filter-variant"
                @update:model-value="emit('updateQuery', { sort: $event as SearchQuery['sort'], page: 1 })"
            />
        </div>
    </section>
</template>
