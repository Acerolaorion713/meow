<script setup lang="ts">
import { computed, watch } from 'vue'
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
    blue: '#3559c7',
    teal: '#006a6b',
    amber: '#7a5800',
    rose: '#904a5a',
}

const modeToggleIcon = computed(() => (themeStore.mode === 'light' ? 'mdi-weather-night' : 'mdi-white-balance-sunny'))
</script>

<template>
    <v-menu location="bottom end" offset="8">
        <template #activator="{ props }">
            <v-btn v-bind="props" icon variant="text" class="theme-menu-activator" aria-label="主题">
                <v-icon icon="mdi-palette" />
            </v-btn>
        </template>
        <v-card class="theme-menu">
            <div class="theme-menu-header">
                <v-btn
                    icon
                    variant="text"
                    class="theme-mode-toggle"
                    :aria-label="themeStore.mode === 'light' ? '切换深色模式' : '切换浅色模式'"
                    @click="themeStore.toggleMode()"
                >
                    <v-icon :icon="modeToggleIcon" />
                </v-btn>
            </div>

            <div class="theme-color-grid">
                <v-btn
                    v-for="accent in themeOptions.accents"
                    :key="accent"
                    icon
                    :value="accent"
                    :class="['theme-color-swatch', { 'is-active': themeStore.accent === accent }]"
                    :style="{ '--swatch-color': accentColors[accent] }"
                    :aria-label="`主题色 ${accent}`"
                    @click="themeStore.setAccent(accent)"
                />
            </div>
        </v-card>
    </v-menu>
</template>

<style scoped>
.theme-menu-activator {
    width: 40px !important;
    height: 40px !important;
    border-radius: 20px !important;
    color: rgb(var(--v-theme-on-surface-variant)) !important;
    background: rgb(var(--v-theme-surface-container-high)) !important;
    transition:
        background-color 0.18s ease,
        color 0.18s ease;
}

.theme-menu-activator:hover {
    color: rgb(var(--v-theme-on-surface)) !important;
    background: rgb(var(--v-theme-surface-container-highest)) !important;
}

.theme-menu-activator:active {
    background: rgb(var(--v-theme-surface-container)) !important;
}

.theme-menu-activator:disabled {
    opacity: 0.6;
    transform: none;
    box-shadow: none;
}

.theme-menu {
    width: 232px;
    padding: 14px;
    border: 1px solid rgba(var(--v-theme-outline-variant), 1);
    border-radius: 20px !important;
    background: rgb(var(--v-theme-surface-container-high));
    box-shadow: var(--meow-elevation-2);
}

.theme-menu-header {
    display: flex;
    justify-content: flex-end;
    margin-bottom: 12px;
}

.theme-mode-toggle {
    width: 40px !important;
    height: 40px !important;
    border-radius: 20px !important;
    color: rgb(var(--v-theme-on-surface-variant)) !important;
    background: rgb(var(--v-theme-surface-container-low)) !important;
}

.theme-mode-toggle:hover {
    color: rgb(var(--v-theme-on-surface)) !important;
    background: rgb(var(--v-theme-surface-container)) !important;
}

.theme-color-grid {
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    gap: 10px;
}

.theme-color-swatch {
    position: relative;
    width: 42px !important;
    height: 42px !important;
    min-width: 42px !important;
    border-radius: 14px !important;
    border: 1px solid rgba(var(--v-theme-outline-variant), 1) !important;
    background:
        linear-gradient(
            180deg,
            color-mix(in srgb, var(--swatch-color) 22%, white) 0 48%,
            color-mix(in srgb, var(--swatch-color) 10%, rgb(var(--v-theme-surface-container-low))) 48% 100%
        ) !important;
    box-shadow: none;
    transition: border-color 0.18s ease, transform 0.18s ease;
}

.theme-color-swatch:hover {
    transform: translateY(-1px);
}

.theme-color-swatch.is-active {
    border-color: rgb(var(--v-theme-primary)) !important;
    box-shadow: inset 0 0 0 1px rgb(var(--v-theme-primary));
}
</style>
