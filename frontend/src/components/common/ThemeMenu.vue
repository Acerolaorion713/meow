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
    blue: '#3559c7',
    teal: '#006a6b',
    amber: '#7a5800',
    rose: '#904a5a',
}
</script>

<template>
    <v-menu location="bottom end" offset="8">
        <template #activator="{ props }">
            <v-btn v-bind="props" icon variant="text" class="theme-menu-activator" aria-label="主题">
                <v-icon icon="mdi-palette" />
            </v-btn>
        </template>
        <v-card class="theme-menu">
            <div class="theme-menu-title">主题</div>
            <div class="theme-mode-row">
                <v-btn
                    class="theme-mode-btn"
                    :class="{ 'is-active': themeStore.mode === 'light' }"
                    variant="text"
                    prepend-icon="mdi-white-balance-sunny"
                    @click="themeStore.setMode('light')"
                >
                    浅色
                </v-btn>
                <v-btn
                    class="theme-mode-btn"
                    :class="{ 'is-active': themeStore.mode === 'dark' }"
                    variant="text"
                    prepend-icon="mdi-weather-night"
                    @click="themeStore.setMode('dark')"
                >
                    深色
                </v-btn>
            </div>

            <div class="theme-menu-title theme-menu-title--spaced">主题色</div>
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
    width: 320px;
    padding: 24px;
    border: 1px solid rgba(var(--v-theme-outline-variant), 1);
    border-radius: 28px !important;
    background: rgb(var(--v-theme-surface-container-high));
    box-shadow: var(--meow-elevation-2);
}

.theme-menu-title {
    margin-bottom: 14px;
    color: rgb(var(--v-theme-on-surface));
    font-size: 1rem;
    font-weight: 500;
}

.theme-menu-title--spaced {
    margin-top: 24px;
}

.theme-mode-row {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
}

.theme-mode-btn {
    min-height: 40px;
    border: 1px solid rgba(var(--v-theme-outline-variant), 1);
    border-radius: 20px !important;
    color: rgb(var(--v-theme-on-surface-variant)) !important;
    background: rgb(var(--v-theme-surface-container-low)) !important;
    font-weight: 500;
    transition:
        border-color 0.18s ease,
        background-color 0.18s ease,
        color 0.18s ease;
}

.theme-mode-btn:hover {
    color: rgb(var(--v-theme-on-surface)) !important;
    background: rgb(var(--v-theme-surface-container)) !important;
}

.theme-mode-btn:active {
    background: rgb(var(--v-theme-surface-container-high)) !important;
}

.theme-mode-btn.is-active {
    border-color: transparent;
    color: rgb(var(--v-theme-on-secondary-container)) !important;
    background: rgb(var(--v-theme-secondary-container)) !important;
}

.theme-color-grid {
    display: grid;
    grid-template-columns: repeat(4, 42px);
    gap: 20px;
}

.theme-color-swatch {
    position: relative;
    width: 42px !important;
    height: 42px !important;
    min-width: 42px;
    border-radius: 16px !important;
    background: var(--swatch-color) !important;
    box-shadow: none;
    transition:
        outline-color 0.18s ease,
        transform 0.18s ease;
}

.theme-color-swatch::before {
    position: absolute;
    inset: -6px;
    border: 2px solid transparent;
    border-radius: inherit;
    content: '';
}

.theme-color-swatch:hover {
    transform: none;
}

.theme-color-swatch:active {
    transform: scale(0.98);
}

.theme-color-swatch.is-active::before {
    border-color: rgb(var(--v-theme-on-surface));
}
</style>
