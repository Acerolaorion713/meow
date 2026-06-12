<script setup lang="ts">
import { ref } from 'vue'
import SearchCommunityCard from '@/components/search/SearchCommunityCard.vue'
import SearchToolbar from '@/components/search/SearchToolbar.vue'
import SearchTutorialCard from '@/components/search/SearchTutorialCard.vue'
import SearchUserCard from '@/components/search/SearchUserCard.vue'
import { followCommunityApi, unfollowCommunityApi } from '@/api/community'
import { followPublicUser, unfollowPublicUser } from '@/api/profile'
import { useSearchResults } from '@/composables/search'
import { useAuthStore } from '@/stores/auth'
import { useRoute, useRouter } from 'vue-router'
import type { CommunitySearchDTO, UserSearchDTO } from '@/types/search'
import '@/styles/search.scss'

const { query, page, view, loading, updateQuery } = useSearchResults()
const authStore = useAuthStore()
const route = useRoute()
const router = useRouter()
const togglingUsers = ref<Set<string>>(new Set())
const togglingCommunities = ref<Set<string>>(new Set())

const tabs = [
    { value: 'ALL', label: '全部', icon: 'mdi-view-grid-outline' },
    { value: 'TUTORIAL', label: '教程', icon: 'mdi-book-open-variant' },
    { value: 'USER', label: '作者', icon: 'mdi-account-outline' },
    { value: 'COMMUNITY', label: '社区', icon: 'mdi-account-group-outline' },
] as const

const sorts = [
    { value: 'RELEVANCE', label: '相关度优先' },
    { value: 'LATEST', label: '最新发布' },
    { value: 'HOT', label: '最热推荐' },
] as const

function requireLogin(): boolean {
    if (authStore.isAuthenticated) return true
    void router.push({
        path: route.path,
        query: { ...route.query, auth: '1', redirect: route.fullPath },
        hash: route.hash,
    })
    return false
}

function setUserToggling(id: string | number, active: boolean): void {
    const next = new Set(togglingUsers.value)
    if (active) next.add(String(id))
    else next.delete(String(id))
    togglingUsers.value = next
}

function setCommunityToggling(id: string | number, active: boolean): void {
    const next = new Set(togglingCommunities.value)
    if (active) next.add(String(id))
    else next.delete(String(id))
    togglingCommunities.value = next
}

async function toggleUserSubscribe(user: UserSearchDTO): Promise<void> {
    if (!requireLogin()) return
    setUserToggling(user.id, true)
    try {
        const result = user.viewerState?.followed ? await unfollowPublicUser(user.id) : await followPublicUser(user.id)
        user.viewerState = { followed: result.followed, self: String(authStore.user?.id ?? '') === String(user.id) }
        user.stats.followerCount = result.followerCount
    } finally {
        setUserToggling(user.id, false)
    }
}

async function toggleCommunityFollow(community: CommunitySearchDTO): Promise<void> {
    if (!requireLogin()) return
    const key = community.slug || String(community.id)
    setCommunityToggling(key, true)
    try {
        const result = community.followed
            ? await unfollowCommunityApi(community.slug || community.id)
            : await followCommunityApi(community.slug || community.id)
        community.followed = result.followed
        community.stats.followerCount = result.followerCount
    } finally {
        setCommunityToggling(key, false)
    }
}
</script>

<template>
    <v-container class="search-page" fluid>
        <div class="search-hero">
            <p class="search-kicker">Global Search</p>
            <h1 class="search-title">搜索 "{{ query.q || '全部内容' }}" 的结果</h1>
            <p class="search-subtitle">
                当前支持检索教程、作者与社区。步骤内容、代码片段和报错信息的深度检索即将开放。
            </p>
        </div>

        <SearchToolbar :query="query" :tabs="tabs" :sorts="sorts" @update-query="updateQuery" />

        <div v-if="loading" class="search-loading">
            <v-progress-linear
                color="primary"
                bg-color="surface-container"
                height="6"
                indeterminate
                rounded
                class="search-loading-bar"
            />
        </div>

        <section v-else class="search-results">
            <v-empty-state v-if="page.total === 0" icon="mdi-magnify-close" title="没有找到结果" text="换一个关键词或切换类型试试。" />

            <SearchTutorialCard
                v-for="tutorial in view.tutorials"
                :key="`tutorial-${tutorial.id}`"
                :tutorial="tutorial"
                @open="$router.push(`/canvas/${tutorial.id}`)"
            />

            <SearchUserCard
                v-for="user in view.users"
                :key="`user-${user.id}`"
                :user="user"
                :loading="togglingUsers.has(String(user.id))"
                @open="$router.push(`/users/${user.id}`)"
                @toggle-subscribe="toggleUserSubscribe"
            />

            <SearchCommunityCard
                v-for="community in view.communities"
                :key="`community-${community.id}`"
                :community="community"
                :loading="togglingCommunities.has(community.slug || String(community.id))"
                @open="$router.push(`/community/${community.slug}`)"
                @toggle-follow="toggleCommunityFollow"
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
