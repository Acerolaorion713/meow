<script setup lang="ts">
import SearchCommunityCard from '@/components/search/SearchCommunityCard.vue'
import SearchToolbar from '@/components/search/SearchToolbar.vue'
import SearchTutorialCard from '@/components/search/SearchTutorialCard.vue'
import SearchUserCard from '@/components/search/SearchUserCard.vue'
import { useSearchResults } from '@/composables/useSearchResults'
import '@/styles/search.scss'

const { query, page, view, loading, error, updateQuery, load } = useSearchResults()

const tabs = [
    { value: 'ALL', label: '全部' },
    { value: 'TUTORIAL', label: '教程' },
    { value: 'USER', label: '作者' },
    { value: 'COMMUNITY', label: '社区' },
] as const

const sorts = [
    { value: 'RELEVANCE', label: '相关度优先' },
    { value: 'LATEST', label: '最新发布' },
    { value: 'HOT', label: '最热推荐' },
] as const
</script>

<template>
    <v-container class="search-page" fluid>
        <h1 class="search-title">搜索 "{{ query.q || '全部内容' }}" 的结果</h1>

        <SearchToolbar :query="query" :tabs="tabs" :sorts="sorts" @update-query="updateQuery" />

        <v-alert v-if="error" type="error" variant="tonal" class="mb-4" :text="error">
            <template #append><v-btn variant="text" @click="load">重试</v-btn></template>
        </v-alert>
        <v-skeleton-loader v-if="loading" type="article, article, article" />

        <section v-else class="search-results">
            <v-empty-state v-if="page.total === 0" icon="mdi-magnify-close" title="没有找到结果" text="换一个关键词或切换类型试试。" />

            <SearchTutorialCard
                v-for="tutorial in view.tutorials"
                :key="`tutorial-${tutorial.id}`"
                :tutorial="tutorial"
                @click="$router.push(`/canvas/${tutorial.id}`)"
            />

            <SearchUserCard
                v-for="user in view.users"
                :key="`user-${user.id}`"
                :user="user"
                @click="$router.push(`/users/${user.id}`)"
                @navigate="$router.push(`/users/${user.id}`)"
            />

            <SearchCommunityCard
                v-for="community in view.communities"
                :key="`community-${community.id}`"
                :community="community"
                @click="$router.push(`/community/${community.slug}`)"
                @navigate="$router.push(`/community/${community.slug}`)"
            />
        </section>

        <v-pagination
            v-if="page.total > query.size"
            :model-value="query.page"
            :length="Math.ceil(page.total / query.size)"
            class="mt-4"
            @update:model-value="updateQuery({ page: $event })"
        />
    </v-container>
</template>
