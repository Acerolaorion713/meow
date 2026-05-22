<script setup lang="ts">
import { watch } from 'vue'
import { useTheme } from 'vuetify'
import { useThemeStore } from '@/stores/theme'
import { themeOptions } from '@/plugins/vuetify'

const theme = useTheme()
const themeStore = useThemeStore()

watch(
    () => themeStore.themeName,
    (next) => {
        theme.global.name.value = next
    },
    { immediate: true },
)

const accentColors: Record<string, string> = {
    blue: '#2f6df6',
    teal: '#0ea5a4',
    amber: '#f59e0b',
    rose: '#f43f5e',
}
</script>

<template>
    <v-menu location="bottom end" offset="6">
        <template #activator="{ props }">
            <v-btn v-bind="props" icon variant="text">
                <v-icon icon="mdi-palette" />
            </v-btn>
        </template>
        <v-card class="theme-menu pa-4">
            <div class="text-subtitle-2 mb-2">Mode</div>
            <v-btn-toggle
                v-model="themeStore.mode"
                density="comfortable"
                rounded
                class="mb-4"
                mandatory
            >
                <v-btn value="light">Light</v-btn>
                <v-btn value="dark">Dark</v-btn>
            </v-btn-toggle>

            <div class="text-subtitle-2 mb-2">Accent</div>
            <div class="theme-color-grid">
                <v-btn
                    v-for="accent in themeOptions.accents"
                    :key="accent"
                    icon
                    :value="accent"
                    :class="['theme-color-swatch', { 'is-active': themeStore.accent === accent }]"
                    :style="{ backgroundColor: accentColors[accent] }"
                    @click="themeStore.setAccent(accent)"
                />
            </div>
        </v-card>
    </v-menu>
</template>

<style scoped>
.theme-menu {
    width: 260px;
}

.theme-color-grid {
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    gap: 10px;
}

.theme-color-swatch {
    width: 36px;
    height: 36px;
    border-radius: 12px;
    border: 2px solid transparent;
}

.theme-color-swatch.is-active {
    border-color: rgba(var(--v-theme-on-surface), 0.65);
}
</style>
