<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { isProtectedRoute } from '@/router'
import { useAuthStore } from '@/stores/auth'
import ThemeMenu from '@/components/common/ThemeMenu.vue'
import SearchHistoryCombobox from '@/components/common/SearchHistoryCombobox.vue'
import { useSearchHistory } from '@/composables/common'

const emit = defineEmits<(event: 'toggle-drawer') => void>()
const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()

const searchQuery = ref('')
const fallbackAvatarUrl = '/assets/placeholders/avatar.svg'
const {
    history: topbarSearchHistory,
    addHistory: addTopbarSearchHistory,
    removeHistory: removeTopbarSearchHistory,
    clearHistory: clearTopbarSearchHistory,
} = useSearchHistory('meow-search-history:topbar')

watch(
    () => route.query.q,
    (value) => {
        searchQuery.value = typeof value === 'string' ? value : ''
    },
    { immediate: true },
)

function submitSearch(): void {
    const keyword = searchQuery.value.trim()
    if (!keyword) {
        return
    }
    addTopbarSearchHistory(keyword)
    void router.push({ path: '/search', query: { q: keyword, type: 'ALL', sort: 'RELEVANCE', page: '1' } })
}

async function handleLogout(): Promise<void> {
    const redirect = route.fullPath
    const shouldLeave = isProtectedRoute(route)
    await authStore.logout()
    if (shouldLeave) {
        await router.replace({ path: '/', query: { auth: '1', redirect } })
    }
}

function goToProfile(): void {
    void router.push('/profile')
}

function openSearchPage(): void {
    const keyword = searchQuery.value.trim()
    void router.push({
        path: '/search',
        query: keyword ? { q: keyword, type: 'ALL', sort: 'RELEVANCE', page: '1' } : { type: 'ALL', sort: 'RELEVANCE', page: '1' },
    })
}

function openAuthModal(): void {
    const protectedCurrentRoute = isProtectedRoute(route)
    void router.push({
        path: protectedCurrentRoute ? '/' : route.path,
        query: {
            ...(protectedCurrentRoute ? {} : route.query),
            auth: '1',
            redirect: route.fullPath,
        },
        hash: protectedCurrentRoute ? '' : route.hash,
    })
}
</script>

<template>
    <v-app-bar
        class="app-topbar px-2"
        color="surface"
        density="comfortable"
        elevation="0"
        flat
        height="66"
        scroll-behavior="fade-image"
    >
        <v-app-bar-nav-icon @click="emit('toggle-drawer')" />

        <v-btn class="meow-heading text-primary font-weight-bold" variant="text" @click="router.push('/')">
            <v-icon start icon="mdi-video" />
            Meow
        </v-btn>

        <v-spacer />

        <div class="topbar-search d-none d-md-flex align-center">
            <SearchHistoryCombobox
                v-model="searchQuery"
                :items="topbarSearchHistory"
                name="topbar"
                placeholder="搜索教程"
                prepend-inner-icon="mdi-magnify"
                rounded
                hide-details
                variant="solo"
                density="compact"
                class="topbar-search-field"
                clearable
                @submit="submitSearch"
                @clear-history="clearTopbarSearchHistory"
                @remove-history="removeTopbarSearchHistory"
            />
        </div>

        <v-spacer />

        <v-btn class="d-flex d-md-none" variant="text" icon="mdi-magnify" aria-label="搜索" @click="openSearchPage" />

        <v-btn
            v-if="authStore.isAuthenticated"
            class="d-flex d-md-none"
            variant="text"
            icon="mdi-plus"
            aria-label="新建投稿"
            @click="router.push('/creator/new')"
        />

        <v-btn
            v-if="authStore.isAuthenticated"
            class="d-none d-md-flex btn-create mr-3"
            color="primary"
            variant="flat"
            density="comfortable"
            prepend-icon="mdi-plus"
            @click="router.push('/creator/new')"
        >
            新建投稿
        </v-btn>

        <v-btn
            v-if="!authStore.isAuthenticated"
            class="ml-2 btn-signin"
            variant="flat"
            color="primary"
            @click="openAuthModal"
        >
            登录
        </v-btn>

        <v-menu v-else location="bottom end">
            <template #activator="{ props }">
                <v-btn v-bind="props" class="ml-2" variant="text" icon>
                    <v-avatar size="34">
                        <v-img :src="authStore.user?.avatarUrl || fallbackAvatarUrl" />
                    </v-avatar>
                </v-btn>
            </template>
            <v-list class="py-2" min-width="200">
                <v-list-item prepend-icon="mdi-account" title="个人中心" @click="goToProfile" />
                <v-divider class="my-1" />
                <v-list-item prepend-icon="mdi-logout" title="退出登录" @click="handleLogout" />
            </v-list>
        </v-menu>

        <div class="ml-4">
            <ThemeMenu />
        </div>
    </v-app-bar>
</template>

<style scoped>
.app-topbar {
    --v-toolbar-image-opacity: 1;
    border-bottom: 1px solid rgba(var(--v-theme-outline-variant), 1) !important;
    box-shadow: none !important;
}

.btn-create,
.btn-signin {
    min-width: 92px !important;
    height: 40px !important;
    border-radius: 20px !important;
    color: rgb(var(--v-theme-on-primary)) !important;
    font-weight: 500;
    letter-spacing: 0;
    padding-inline: 20px !important;
    transition:
        background-color 0.18s ease,
        color 0.18s ease,
        opacity 0.18s ease;
}

.btn-create:hover,
.btn-signin:hover {
    background: color-mix(in srgb, rgb(var(--v-theme-primary)) 92%, rgb(var(--v-theme-surface))) !important;
}

.btn-create:active,
.btn-signin:active {
    background: color-mix(in srgb, rgb(var(--v-theme-primary)) 88%, rgb(var(--v-theme-surface))) !important;
}

.btn-create:disabled,
.btn-signin:disabled {
    opacity: 0.6;
}

.topbar-search-field :deep(.v-field) {
    border-radius: 28px;
    box-shadow: none;
}
</style>
