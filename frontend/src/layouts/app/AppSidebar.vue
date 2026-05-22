<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()

const mainLinks = [
    { title: '首页', icon: 'mdi-home-outline', activeIcon: 'mdi-home', to: '/', match: 'home' },
    {
        title: '社区',
        icon: 'mdi-account-group-outline',
        activeIcon: 'mdi-account-group',
        to: '/category/community',
        match: 'community',
    },
    { title: '个人中心', icon: 'mdi-account-outline', activeIcon: 'mdi-account', to: '/profile', match: 'profile' },
    {
        title: '个人中心 Mock',
        icon: 'mdi-account-box-outline',
        activeIcon: 'mdi-account-box',
        to: '/profile-mock',
        match: 'profile-mock',
    },
]

const activeKey = computed(() => {
    if (route.path === '/') return 'home'
    if (route.path.startsWith('/category')) return 'community'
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

        <div class="sidebar-footer">
            <div class="sidebar-footer-links">
                About Press Copyright Contact us Creators Advertise Developers
            </div>
            <div class="sidebar-footer-links">
                Terms Privacy Policy &amp; Safety How Meow works Test new features
            </div>
            <div class="sidebar-copyright">© 2026 Meow LLC</div>
        </div>
    </div>
</template>
