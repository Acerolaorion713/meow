<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useDisplay } from 'vuetify'
import AppTopBar from '@/layouts/app/AppTopBar.vue'
import AppSidebar from '@/layouts/app/AppSidebar.vue'

const { mdAndDown } = useDisplay()
const route = useRoute()
const drawer = ref(!mdAndDown.value)
const shouldAutoCollapseSidebar = computed(() => route.name === 'canvas' || route.name === 'creator-preview')

watch(
    () => [mdAndDown.value, route.path] as const,
    ([isMobile]) => {
        drawer.value = !isMobile && !shouldAutoCollapseSidebar.value
    },
    { immediate: true },
)

function toggleDrawer(): void {
    drawer.value = !drawer.value
}
</script>

<template>
    <v-app class="app-shell">
        <v-layout class="app-layout">
            <AppTopBar @toggle-drawer="toggleDrawer" />

            <v-navigation-drawer
                v-model="drawer"
                :temporary="mdAndDown"
                width="228"
                class="meow-surface"
            >
                <AppSidebar />
            </v-navigation-drawer>

            <v-main class="app-main">
                <router-view />
            </v-main>
        </v-layout>
    </v-app>
</template>
