<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()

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
        title: '\u4e2a\u4eba\u4e2d\u5fc3 Mock',
        icon: 'mdi-account-box-outline',
        activeIcon: 'mdi-account-box',
        to: '/profile-mock',
        match: 'profile-mock',
    },
]

const activeKey = computed(() => {
    if (route.path === '/') return 'home'
    if (route.path.startsWith('/community')) return 'community'
    if (route.path === '/profile-mock') return 'profile-mock'
    if (route.path === '/profile') return 'profile'
    return ''
})
</script>

<template>
    <div class="app-sidebar">
        <v-list nav density="comfortable" class="bg-transparent sidebar-list">
            <v-list-item
                v-for="item in mainLinks"
                :key="item.title"
                :title="item.title"
                :prepend-icon="activeKey === item.match ? item.activeIcon : item.icon"
                :to="item.to"
                :active="activeKey === item.match"
                class="sidebar-item"
            />
        </v-list>
    </div>
</template>
