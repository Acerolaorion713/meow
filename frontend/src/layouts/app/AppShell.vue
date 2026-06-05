<script setup lang="ts">
import { ref, watch } from 'vue'
import { useDisplay } from 'vuetify'
import AppTopBar from '@/layouts/app/AppTopBar.vue'
import AppSidebar from '@/layouts/app/AppSidebar.vue'

const { mdAndDown } = useDisplay()
const drawer = ref(false)

watch(
    () => mdAndDown.value,
    (isMobile) => {
        if (isMobile) {
            drawer.value = false
        }
    },
    { immediate: true },
)

function toggleDrawer(): void {
    if (mdAndDown.value) drawer.value = !drawer.value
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
                :rail="!mdAndDown"
                :expand-on-hover="!mdAndDown"
                width="228"
                rail-width="84"
                class="meow-surface"
                @update:model-value="drawer = $event"
            >
                <AppSidebar />
            </v-navigation-drawer>

            <v-main class="app-main">
                <router-view />
            </v-main>
        </v-layout>
    </v-app>
</template>
