<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import ThemeMenu from '@/components/common/ThemeMenu.vue'
import SearchHistoryCombobox from '@/components/common/SearchHistoryCombobox.vue'
import { useSearchHistory } from '@/composables/useSearchHistory'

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
    await authStore.logout()
    openAuthModal()
}

function goToProfile(): void {
    void router.push('/profile')
}

function openAuthModal(): void {
    void router.push({
        path: route.path,
        query: {
            ...route.query,
            auth: '1',
            redirect: route.fullPath,
        },
        hash: route.hash,
    })
}
</script>

<template>
    <v-app-bar class="app-topbar px-2" color="surface" density="comfortable" elevation="0" flat height="66">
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

        <v-btn class="d-none d-md-flex btn-create mr-3" color="primary" variant="flat" density="comfortable" prepend-icon="mdi-plus" @click="router.push('/creator/new')">
            Create
        </v-btn>

        <ThemeMenu />

        <v-btn
            v-if="!authStore.isAuthenticated"
            class="ml-2 btn-signin"
            variant="flat"
            color="primary"
            @click="openAuthModal"
        >
            Sign In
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
                <v-list-item prepend-icon="mdi-account" title="Personal Center" @click="goToProfile" />
                <v-divider class="my-1" />
                <v-list-item prepend-icon="mdi-logout" title="Sign Out" @click="handleLogout" />
            </v-list>
        </v-menu>
    </v-app-bar>
</template>

<style scoped>
.app-topbar {
    border-bottom: 1px solid rgba(var(--v-theme-on-surface), 0.06) !important;
    box-shadow: 0 2px 12px rgba(15, 23, 42, 0.04) !important;
}

.btn-create,
.btn-signin {
    min-width: 92px !important;
    height: 40px !important;
    border-radius: 999px !important;
    color: #fff !important;
    font-weight: 850;
    letter-spacing: 0;
    padding-inline: 16px !important;
    box-shadow: 0 8px 18px rgba(var(--v-theme-primary), 0.24);
    transition:
        background-color 0.18s ease,
        box-shadow 0.18s ease,
        opacity 0.18s ease,
        transform 0.18s ease;
}

.btn-create:hover,
.btn-signin:hover {
    transform: translateY(-1px);
    box-shadow: 0 10px 22px rgba(var(--v-theme-primary), 0.3);
}

.btn-create:active,
.btn-signin:active {
    transform: translateY(1px) scale(0.98);
    box-shadow: 0 5px 12px rgba(var(--v-theme-primary), 0.2);
}

.btn-create:disabled,
.btn-signin:disabled {
    opacity: 0.6;
    box-shadow: none;
    transform: none;
}

.topbar-search-field :deep(.v-field) {
    border-radius: 999px;
    box-shadow: 0 6px 18px rgba(15, 23, 42, 0.055);
}
</style>
