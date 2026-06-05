<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useDisplay } from 'vuetify'
import AppTopBar from '@/layouts/app/AppTopBar.vue'
import AppSidebar from '@/layouts/app/AppSidebar.vue'

const SIDEBAR_RAIL_KEY = 'meow-sidebar-rail'
const { mdAndDown } = useDisplay()
const route = useRoute()
const drawer = ref(false)
const isRail = ref(false)

if (typeof window !== 'undefined') {
    isRail.value = window.localStorage.getItem(SIDEBAR_RAIL_KEY) === '1'
}

watch(
    () => mdAndDown.value,
    (isMobile) => {
        if (isMobile) {
            drawer.value = false
        }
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

    isRail.value = !isRail.value
}
</script>

<template>
    <v-app class="app-shell">
        <v-layout class="app-layout">
            <AppTopBar @toggle-drawer="toggleDrawer" />

            <v-navigation-drawer
                :model-value="mdAndDown ? drawer : true"
                :temporary="mdAndDown"
                :permanent="!mdAndDown"
                :rail="!mdAndDown && isRail"
                width="228"
                class="meow-surface"
                @update:model-value="drawer = $event"
            >
                <AppSidebar />
            </v-navigation-drawer>

            <v-main class="app-main">
                <router-view :key="route.fullPath" />
            </v-main>
        </v-layout>
    </v-app>
</template>
