<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useDisplay } from 'vuetify'
import AppTopBar from '@/layouts/app/AppTopBar.vue'
import AppSidebar from '@/layouts/app/AppSidebar.vue'

const SIDEBAR_RAIL_KEY = 'meow-sidebar-rail'
const { mdAndDown } = useDisplay()
const route = useRoute()
const drawer = ref(!mdAndDown.value)
const isRail = ref(false)
const shouldAutoCollapseSidebar = computed(() => route.name === 'canvas' || route.name === 'creator-preview')

if (typeof window !== 'undefined') {
    isRail.value = window.localStorage.getItem(SIDEBAR_RAIL_KEY) === '1'
}

watch(
    () => [mdAndDown.value, route.path] as const,
    ([isMobile]) => {
        if (isMobile) {
            drawer.value = false
            return
        }

        drawer.value = !shouldAutoCollapseSidebar.value
    },
    { immediate: true },
)

watch(isRail, (value) => {
    if (typeof window !== 'undefined') {
        window.localStorage.setItem(SIDEBAR_RAIL_KEY, value ? '1' : '0')
    }
})

function toggleDrawer(): void {
    if (mdAndDown.value) {
        drawer.value = !drawer.value
        return
    }

    if (shouldAutoCollapseSidebar.value) {
        drawer.value = !drawer.value
        return
    }

    isRail.value = !isRail.value
}
</script>

<template>
    <v-app class="app-shell">
        <v-layout class="app-layout">
            <AppTopBar @toggle-drawer="toggleDrawer" />

            <v-navigation-drawer
                v-model="drawer"
                :temporary="mdAndDown"
                :rail="!mdAndDown && isRail"
                width="228"
                rail-width="84"
                class="meow-surface"
            >
                <AppSidebar :rail="!mdAndDown && isRail" />
            </v-navigation-drawer>

            <v-main class="app-main">
                <router-view />
            </v-main>
        </v-layout>
    </v-app>
</template>
