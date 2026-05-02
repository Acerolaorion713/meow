import { defineStore } from 'pinia'
import { computed, ref, watch } from 'vue'
import type { ThemeAccent, ThemeMode } from '@/plugins/vuetify'

interface ThemeState {
    mode: ThemeMode
    accent: ThemeAccent
}

const STORAGE_KEY = 'meow-theme'

function loadThemeState(): ThemeState {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) {
        return { mode: 'light', accent: 'blue' }
    }

    try {
        const parsed = JSON.parse(raw) as ThemeState
        if (parsed.mode && parsed.accent) {
            return parsed
        }
    } catch {
        return { mode: 'light', accent: 'blue' }
    }

    return { mode: 'light', accent: 'blue' }
}

export const useThemeStore = defineStore('theme', () => {
    const initial = loadThemeState()
    const mode = ref<ThemeMode>(initial.mode)
    const accent = ref<ThemeAccent>(initial.accent)

    const themeName = computed(() => `${mode.value}-${accent.value}`)

    function setMode(nextMode: ThemeMode): void {
        mode.value = nextMode
    }

    function setAccent(nextAccent: ThemeAccent): void {
        accent.value = nextAccent
    }

    function toggleMode(): void {
        mode.value = mode.value === 'light' ? 'dark' : 'light'
    }

    watch(
        () => ({ mode: mode.value, accent: accent.value }),
        (state) => {
            localStorage.setItem(STORAGE_KEY, JSON.stringify(state))
        },
        { deep: true },
    )

    return {
        mode,
        accent,
        themeName,
        setMode,
        setAccent,
        toggleMode,
    }
})
