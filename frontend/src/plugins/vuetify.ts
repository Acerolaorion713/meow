import 'vuetify/styles'
import { createVuetify } from 'vuetify'
import type { ThemeDefinition } from 'vuetify'

export type ThemeMode = 'light' | 'dark'
export type ThemeAccent = 'blue' | 'teal' | 'amber' | 'rose'

const accentPresets: Record<ThemeAccent, { primary: string; secondary: string; accent: string }> = {
    blue: {
        primary: '#2f6df6',
        secondary: '#2563eb',
        accent: '#38bdf8',
    },
    teal: {
        primary: '#0ea5a4',
        secondary: '#14b8a6',
        accent: '#2dd4bf',
    },
    amber: {
        primary: '#f59e0b',
        secondary: '#d97706',
        accent: '#fbbf24',
    },
    rose: {
        primary: '#f43f5e',
        secondary: '#e11d48',
        accent: '#fb7185',
    },
}

const lightBase = {
    background: '#F9FAFB',
    surface: '#FFFFFF',
    surfaceVariant: '#F1F5F9',
    onSurface: '#0F172A',
    onSurfaceVariant: '#475569',
    onBackground: '#111827',
    outline: '#F1F5F9', // 使用更浅的蓝灰色代替原来的 #e2e8f0
}

const darkBase = {
    background: '#0b1020',
    surface: '#111827',
    surfaceVariant: '#1f2937',
    onSurface: '#e5e7eb',
    onSurfaceVariant: '#cbd5f5',
    onBackground: '#f8fafc',
    outline: '#2a3347',
}

function buildTheme(mode: ThemeMode, accent: ThemeAccent): ThemeDefinition {
    const palette = accentPresets[accent]
    const base = mode === 'dark' ? darkBase : lightBase

    return {
        dark: mode === 'dark',
        colors: {
            primary: palette.primary,
            secondary: palette.secondary,
            accent: palette.accent,
            info: '#38bdf8',
            success: '#22c55e',
            warning: '#f59e0b',
            error: '#ef4444',
            background: base.background,
            surface: base.surface,
            'surface-variant': base.surfaceVariant,
            'on-surface': base.onSurface,
            'on-surface-variant': base.onSurfaceVariant,
            'on-background': base.onBackground,
            outline: base.outline,
        },
        variables: {
            'border-opacity': 0.6,
            'high-emphasis-opacity': 1,
            'medium-emphasis-opacity': 0.86,
        },
    }
}

const themes: Record<string, ThemeDefinition> = {}

    ; (Object.keys(accentPresets) as ThemeAccent[]).forEach((accent) => {
        themes[`light-${accent}`] = buildTheme('light', accent)
        themes[`dark-${accent}`] = buildTheme('dark', accent)
    })

export const vuetify = createVuetify({
    icons: {
        defaultSet: 'mdi',
    },
    theme: {
        defaultTheme: 'light-blue', // 默认天蓝色浅色主题
        themes,
    },
    // 下面是需要彻底替换的 defaults 部分
    defaults: {
        VBtn: {
            rounded: 'lg',
            elevation: 0,
            style: 'text-transform: none;',
        },
        VAppBar: {
            elevation: 0,
        },
        VCard: {
            rounded: 'lg',
            elevation: 0,
            border: true,
        },
        VTextField: {
            variant: 'outlined',
            density: 'comfortable',
            rounded: 'lg',
            color: 'primary',
        },
        VChip: {
            rounded: 'lg',
            variant: 'outlined',
            // 关键：通过变量控制边框极其轻微
            style: '--v-border-opacity: 0.12; font-weight: 500;'
        },
        VListItem: {
            rounded: 'lg',
            ripple: false,
            variant: 'text',
        },
    },
})

export const themeOptions = {
    accents: Object.keys(accentPresets) as ThemeAccent[],
    defaultThemeName: 'light-blue',
}
