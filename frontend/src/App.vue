<script setup lang="ts">
import { watch } from 'vue'
import { useTheme } from 'vuetify'
import AuthModal from '@/components/auth/AuthModal.vue'
import { useThemeStore } from '@/stores/theme'

const theme = useTheme()
const themeStore = useThemeStore()

watch(
    () => themeStore.themeName,
    (next) => {
        theme.global.name.value = next
    },
    { immediate: true },
)
</script>

<template>
    <v-app>
        <router-view />
        <AuthModal />
    </v-app>
</template>
