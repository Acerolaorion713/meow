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
    width: 42px !important;
    height: 42px !important;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.08);
    border-radius: 999px !important;
    color: rgba(var(--v-theme-on-surface), 0.82) !important;
    background: color-mix(in srgb, rgb(var(--v-theme-surface)) 92%, transparent) !important;
    box-shadow: 0 6px 14px rgba(15, 23, 42, 0.045);
    transition:
        border-color 0.18s ease,
        background-color 0.18s ease,
        box-shadow 0.18s ease,
        color 0.18s ease,
        transform 0.18s ease;
}

.theme-menu-activator:hover {
    transform: translateY(-1px);
    border-color: rgba(var(--v-theme-primary), 0.24);
    color: rgb(var(--v-theme-primary)) !important;
    background: rgba(var(--v-theme-primary), 0.06) !important;
    box-shadow: 0 8px 18px rgba(var(--v-theme-primary), 0.08);
}

.theme-menu-activator:active {
    transform: translateY(1px) scale(0.98);
    box-shadow: 0 4px 10px rgba(var(--v-theme-primary), 0.07);
}

.theme-menu-activator:disabled {
    opacity: 0.6;
    transform: none;
    box-shadow: none;
}

.theme-menu {
    width: 336px;
    padding: 28px;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.06);
    border-radius: 22px !important;
    background: color-mix(in srgb, rgb(var(--v-theme-surface)) 98%, transparent);
    box-shadow: 0 18px 42px rgba(15, 23, 42, 0.11);
}

.theme-menu-title {
    margin-bottom: 14px;
    color: rgb(var(--v-theme-on-surface));
    font-size: 1rem;
    font-weight: 900;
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
    min-height: 48px;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.06);
    border-radius: 10px !important;
    color: rgba(var(--v-theme-on-surface), 0.74) !important;
    background: rgba(var(--v-theme-on-surface), 0.025) !important;
    font-weight: 850;
    transition:
        border-color 0.18s ease,
        background-color 0.18s ease,
        color 0.18s ease,
        transform 0.18s ease;
}

.theme-mode-btn:hover {
    transform: translateY(-1px);
    border-color: rgba(var(--v-theme-primary), 0.22);
    color: rgb(var(--v-theme-primary)) !important;
    background: rgba(var(--v-theme-primary), 0.055) !important;
}

.theme-mode-btn:active {
    transform: translateY(1px) scale(0.98);
}

.theme-mode-btn.is-active {
    border-color: rgba(var(--v-theme-primary), 0.64);
    color: rgb(var(--v-theme-primary)) !important;
    background: rgba(var(--v-theme-primary), 0.09) !important;
    box-shadow: inset 0 0 0 1px rgba(var(--v-theme-primary), 0.18);
}

.theme-color-grid {
    display: grid;
    grid-template-columns: repeat(4, 42px);
    gap: 22px;
}

.theme-color-swatch {
    position: relative;
    width: 42px !important;
    height: 42px !important;
    border-radius: 999px !important;
    background: var(--swatch-color) !important;
    box-shadow: 0 8px 18px color-mix(in srgb, var(--swatch-color) 24%, transparent);
    transition:
        box-shadow 0.18s ease,
        transform 0.18s ease;
}

.theme-color-swatch::before {
    position: absolute;
    inset: -5px;
    border: 2px solid transparent;
    border-radius: inherit;
    content: '';
}

.theme-color-swatch:hover {
    transform: translateY(-1px);
}

.theme-color-swatch:active {
    transform: translateY(1px) scale(0.98);
    box-shadow: 0 5px 12px color-mix(in srgb, var(--swatch-color) 18%, transparent);
}

.theme-color-swatch.is-active::before {
    border-color: rgb(var(--v-theme-primary));
    box-shadow: 0 0 0 3px rgba(var(--v-theme-primary), 0.12);
}
</style>
