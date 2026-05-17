<script setup lang="ts">
import { ref, watch } from 'vue'
import { useDisplay } from 'vuetify'
import AppTopBar from '@/layouts/app/AppTopBar.vue'
import AppSidebar from '@/layouts/app/AppSidebar.vue'

const { mdAndDown } = useDisplay()
const drawer = ref(!mdAndDown.value)

watch(
    () => mdAndDown.value,
    (isMobile) => {
        drawer.value = !isMobile
    },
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
