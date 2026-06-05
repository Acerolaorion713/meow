<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const authStore = useAuthStore()

defineProps<{
    rail?: boolean
}>()

const mainLinks = [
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
    {
        title: '\u4e2a\u4eba\u4e2d\u5fc3',
        icon: 'mdi-account-outline',
        activeIcon: 'mdi-account',
        to: '/profile',
        match: 'profile',
    },
    {
        title: '创作中心',
        icon: 'mdi-pencil-outline',
        activeIcon: 'mdi-pencil',
        to: '/creator',
        match: 'creator',
    },
    {
        title: '审核中心',
        icon: 'mdi-clipboard-check-outline',
        activeIcon: 'mdi-clipboard-check',
        to: '/admin/reviews',
        match: 'admin',
    },
]

const visibleLinks = computed(() =>
    mainLinks.filter((item) => {
        if (item.match === 'admin') {
            return authStore.user?.role === 'ADMIN'
        }
        if (item.match === 'creator') {
            return authStore.isAuthenticated
        }
        return true
    }),
)

const activeKey = computed(() => {
    if (route.path === '/') return 'home'
    if (route.path.startsWith('/community')) return 'community'
    if (route.path === '/profile') return 'profile'
    if (route.path.startsWith('/creator')) return 'creator'
    if (route.path.startsWith('/admin')) return 'admin'
    return ''
})
</script>

<template>
    <div class="app-sidebar">
        <v-list
            nav
            density="comfortable"
            class="bg-transparent sidebar-list"
            base-color="on-surface-variant"
            color="primary"
        >
            <v-list-item
                v-for="item in visibleLinks"
                :key="item.title"
                :title="rail ? undefined : item.title"
                :prepend-icon="activeKey === item.match ? item.activeIcon : item.icon"
                :to="item.to"
                :active="activeKey === item.match"
                rounded="xl"
                class="sidebar-item"
                :class="{ 'is-rail': rail }"
            />
        </v-list>
    </div>
</template>
