<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import type { ProfileTab } from '@/types/profile'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

interface SidebarLink {
    title: string
    icon: string
    activeIcon: string
    to: string | { path: string; query?: Record<string, string> }
    match: string
    requiresAuth?: boolean
    requiresAdmin?: boolean
}

function profileTabLink(tab: ProfileTab): { path: string; query: Record<string, string> } {
    return {
        path: '/profile',
        query: { tab },
    }
}

const primaryLinks: SidebarLink[] = [
    {
        title: '\u9996\u9875',
        icon: 'mdi-home-outline',
        activeIcon: 'mdi-home',
        to: '/',
        match: 'home',
    },
    {
        title: '\u793e\u533a',
        icon: 'mdi-account-group-outline',
        activeIcon: 'mdi-account-group',
        to: '/community',
        match: 'community',
    },
]

const quickAccessLinks: SidebarLink[] = [
    {
        title: '继续学习',
        icon: 'mdi-play-circle-outline',
        activeIcon: 'mdi-play-circle',
        to: profileTabLink('learning'),
        match: 'learning',
        requiresAuth: true,
    },
    {
        title: '我的收藏',
        icon: 'mdi-bookmark-outline',
        activeIcon: 'mdi-bookmark',
        to: profileTabLink('saves'),
        match: 'saves',
        requiresAuth: true,
    },
    {
        title: '我的笔记',
        icon: 'mdi-note-text-outline',
        activeIcon: 'mdi-note-text',
        to: profileTabLink('notes'),
        match: 'notes',
        requiresAuth: true,
    },
    {
        title: '我的投稿',
        icon: 'mdi-cloud-upload-outline',
        activeIcon: 'mdi-cloud-upload',
        to: profileTabLink('submissions'),
        match: 'submissions',
        requiresAuth: true,
    },
    {
        title: '创作中心',
        icon: 'mdi-pencil-outline',
        activeIcon: 'mdi-pencil',
        to: '/creator',
        match: 'creator',
        requiresAuth: true,
    },
]

const managementLinks: SidebarLink[] = [
    {
        title: '\u4e2a\u4eba\u4e2d\u5fc3',
        icon: 'mdi-account-outline',
        activeIcon: 'mdi-account',
        to: profileTabLink('settings'),
        match: 'profile',
        requiresAuth: true,
    },
    {
        title: '审核中心',
        icon: 'mdi-clipboard-check-outline',
        activeIcon: 'mdi-clipboard-check',
        to: '/admin/reviews',
        match: 'admin',
        requiresAuth: true,
        requiresAdmin: true,
    },
]

const visibleManagementLinks = computed(() =>
    managementLinks.filter((item) => {
        if (item.requiresAdmin) {
            return authStore.user?.role === 'ADMIN'
        }
        return true
    }),
)

const activeKey = computed(() => {
    if (route.path === '/') return 'home'
    if (route.path.startsWith('/community')) return 'community'
    if (route.path === '/profile') {
        const tab = typeof route.query.tab === 'string' ? route.query.tab : 'learning'
        if (tab === 'saves') return 'saves'
        if (tab === 'notes') return 'notes'
        if (tab === 'submissions') return 'submissions'
        if (tab === 'settings') return 'profile'
        return 'learning'
    }
    if (route.path.startsWith('/creator')) return 'creator'
    if (route.path.startsWith('/admin')) return 'admin'
    return ''
})

function navigate(item: SidebarLink): void {
    if (item.requiresAdmin && authStore.user?.role !== 'ADMIN') {
        return
    }

    if (item.requiresAuth && !authStore.isAuthenticated) {
        const target =
            typeof item.to === 'string'
                ? item.to
                : router.resolve({
                      path: item.to.path,
                      query: item.to.query,
                  }).fullPath
        void router.push({
            path: route.path,
            query: {
                ...route.query,
                auth: '1',
                redirect: target,
            },
            hash: route.hash,
        })
        return
    }

    void router.push(item.to)
}
</script>

<template>
    <div class="app-sidebar">
        <v-list nav density="compact" class="sidebar-list" base-color="on-surface-variant" color="primary">
            <v-list-item
                v-for="item in primaryLinks"
                :key="item.title"
                :title="item.title"
                :prepend-icon="activeKey === item.match ? item.activeIcon : item.icon"
                :active="activeKey === item.match"
                rounded="sm"
                :value="item.match"
                class="sidebar-item"
                @click="navigate(item)"
            />
        </v-list>

        <div class="sidebar-section">
            <div class="sidebar-section__label">学习</div>
            <v-list nav density="compact" class="sidebar-list" base-color="on-surface-variant" color="primary">
                <v-list-item
                    v-for="item in quickAccessLinks"
                    :key="item.title"
                    :title="item.title"
                    :prepend-icon="activeKey === item.match ? item.activeIcon : item.icon"
                    :active="activeKey === item.match"
                    rounded="sm"
                    :value="item.match"
                    class="sidebar-item"
                    @click="navigate(item)"
                />
            </v-list>
        </div>

        <div v-if="visibleManagementLinks.length > 0" class="sidebar-section">
            <div class="sidebar-section__label">管理</div>
            <v-list nav density="compact" class="sidebar-list" base-color="on-surface-variant" color="primary">
                <v-list-item
                    v-for="item in visibleManagementLinks"
                    :key="item.title"
                    :title="item.title"
                    :prepend-icon="activeKey === item.match ? item.activeIcon : item.icon"
                    :active="activeKey === item.match"
                    rounded="sm"
                    :value="item.match"
                    class="sidebar-item"
                    @click="navigate(item)"
                />
            </v-list>
        </div>
    </div>
</template>

<style scoped>
.app-sidebar {
    padding: 10px 10px 18px;
}

.sidebar-section + .sidebar-section {
    margin-top: 14px;
}

.sidebar-section__label {
    margin: 10px 10px 6px;
    color: rgba(var(--v-theme-on-surface), 0.52);
    font-size: 11px;
    font-weight: 700;
    letter-spacing: 0.08em;
    text-transform: uppercase;
}
</style>
