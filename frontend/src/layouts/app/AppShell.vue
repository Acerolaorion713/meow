<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useDisplay } from 'vuetify'
import AppTopBar from '@/layouts/app/AppTopBar.vue'
import AppSidebar from '@/layouts/app/AppSidebar.vue'

const { mdAndDown } = useDisplay()
const route = useRoute()
const drawer = ref(false)
const isRail = ref(false)
const viewKey = computed(() => (route.name === 'profile' ? 'profile' : route.fullPath))

watch(
    () => mdAndDown.value,
    (isMobile) => {
        if (isMobile) {
            drawer.value = false
        }
    },
    { immediate: true },
)

watch(
    () => route.fullPath,
    () => {
        drawer.value = false
        isRail.value = route.name === 'creator-preview'
    },
    { immediate: true },
)

function toggleDrawer(): void {
    if (mdAndDown.value) {
        drawer.value = !drawer.value
        return
    }

    isRail.value = !isRail.value
}
</script>

<template>
    <v-layout class="app-layout app-shell">
        <AppTopBar @toggle-drawer="toggleDrawer" />

        <v-navigation-drawer
            :model-value="mdAndDown ? drawer : true"
            :temporary="mdAndDown"
            :permanent="!mdAndDown"
            :rail="!mdAndDown && isRail"
            width="228"
            rail-width="72"
            class="meow-surface"
            @update:model-value="drawer = $event"
        >
            <AppSidebar />
        </v-navigation-drawer>

        <v-main class="app-main">
            <router-view :key="viewKey" />
        </v-main>
    </v-layout>
</template>
