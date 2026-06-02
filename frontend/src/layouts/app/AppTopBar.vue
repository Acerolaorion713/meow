<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import ThemeMenu from '@/components/common/ThemeMenu.vue'

const emit = defineEmits<(event: 'toggle-drawer') => void>()
const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()

const searchQuery = ref('')

watch(
    () => route.query.q,
    (value) => {
        searchQuery.value = typeof value === 'string' ? value : ''
    },
    { immediate: true },
)

function submitSearch(): void {
    if (!searchQuery.value.trim()) {
        return
    }
    void router.push({ path: '/search', query: { q: searchQuery.value, type: 'ALL', sort: 'RELEVANCE', page: '1' } })
}

async function handleLogout(): Promise<void> {
    await authStore.logout()
    await router.push('/auth')
}

function goToProfile(): void {
    void router.push('/profile')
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
            <v-text-field
                v-model="searchQuery"
                placeholder="Search tutorials..."
                prepend-inner-icon="mdi-magnify"
                rounded
                hide-details
                variant="solo"
                density="compact"
                class="topbar-search-field"
                @keyup.enter="submitSearch"
            >
                <template #append-inner>
                    <v-btn
                        icon="mdi-magnify"
                        variant="text"
                        size="small"
                        density="comfortable"
                        class="topbar-search-button"
                        aria-label="搜索"
                        @click.stop="submitSearch"
                    />
                </template>
            </v-text-field>
        </div>

        <v-spacer />

        <v-btn class="d-none d-md-flex btn-create mr-3" variant="text" density="comfortable" prepend-icon="mdi-plus" @click="router.push('/creator/new')">
            Create
        </v-btn>

        <ThemeMenu />

        <v-btn
v-if="!authStore.isAuthenticated" class="ml-2 btn-signin" variant="flat" color="primary"
            @click="router.push('/auth')">
            Sign In
        </v-btn>

        <v-menu v-else location="bottom end">
            <template #activator="{ props }">
                <v-btn v-bind="props" class="ml-2" variant="text" icon>
                    <v-avatar size="34">
                        <v-img :src="authStore.user?.avatarUrl || 'https://i.pravatar.cc/150?img=32'" />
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
