import 'vuetify/styles'
import { createVuetify } from 'vuetify'
import type { ThemeDefinition } from 'vuetify'

export type ThemeMode = 'light' | 'dark'
export type ThemeAccent = 'blue' | 'teal' | 'amber' | 'rose'

interface AccentPreset {
    primary: string
    onPrimary: string
    primaryContainer: string
    onPrimaryContainer: string
    secondary: string
    onSecondary: string
    secondaryContainer: string
    onSecondaryContainer: string
    tertiary: string
    onTertiary: string
    tertiaryContainer: string
    onTertiaryContainer: string
    accent: string
    lightBackground: string
    lightSurface: string
    lightSurfaceLow: string
    lightSurfaceContainer: string
    lightSurfaceHigh: string
    lightSurfaceHighest: string
    darkBackground: string
    darkSurface: string
    darkSurfaceLow: string
    darkSurfaceContainer: string
    darkSurfaceHigh: string
    darkSurfaceHighest: string
}

const accentPresets: Record<ThemeAccent, AccentPreset> = {
    blue: {
        primary: '#3559c7',
        onPrimary: '#ffffff',
        primaryContainer: '#dbe1ff',
        onPrimaryContainer: '#00174a',
        secondary: '#565f71',
        onSecondary: '#ffffff',
        secondaryContainer: '#dae2f8',
        onSecondaryContainer: '#131c2b',
        tertiary: '#715573',
        onTertiary: '#ffffff',
        tertiaryContainer: '#fad8fb',
        onTertiaryContainer: '#29132d',
        accent: '#4f6ee8',
        lightBackground: '#f8f9ff',
        lightSurface: '#f8f9ff',
        lightSurfaceLow: '#f2f4fc',
        lightSurfaceContainer: '#eceef7',
        lightSurfaceHigh: '#e7e9f1',
        lightSurfaceHighest: '#e1e3ec',
        darkBackground: '#11131c',
        darkSurface: '#11131c',
        darkSurfaceLow: '#181b24',
        darkSurfaceContainer: '#1d202a',
        darkSurfaceHigh: '#282b35',
        darkSurfaceHighest: '#32353f',
    },
    teal: {
        primary: '#006a6b',
        onPrimary: '#ffffff',
        primaryContainer: '#6ff7f6',
        onPrimaryContainer: '#002020',
        secondary: '#4a6363',
        onSecondary: '#ffffff',
        secondaryContainer: '#cce8e7',
        onSecondaryContainer: '#051f20',
        tertiary: '#4b607c',
        onTertiary: '#ffffff',
        tertiaryContainer: '#d3e4ff',
        onTertiaryContainer: '#041c35',
        accent: '#008788',
        lightBackground: '#f4fdfb',
        lightSurface: '#f4fdfb',
        lightSurfaceLow: '#edf7f5',
        lightSurfaceContainer: '#e7f2ef',
        lightSurfaceHigh: '#e0ece9',
        lightSurfaceHighest: '#d8e5e2',
        darkBackground: '#0f1515',
        darkSurface: '#0f1515',
        darkSurfaceLow: '#171e1e',
        darkSurfaceContainer: '#1c2524',
        darkSurfaceHigh: '#27302f',
        darkSurfaceHighest: '#313a39',
    },
    amber: {
        primary: '#7a5800',
        onPrimary: '#ffffff',
        primaryContainer: '#ffdea6',
        onPrimaryContainer: '#271900',
        secondary: '#6d5e44',
        onSecondary: '#ffffff',
        secondaryContainer: '#f6dfbb',
        onSecondaryContainer: '#251a04',
        tertiary: '#52643c',
        onTertiary: '#ffffff',
        tertiaryContainer: '#d5ebba',
        onTertiaryContainer: '#101f02',
        accent: '#946c00',
        lightBackground: '#fffaf4',
        lightSurface: '#fffaf4',
        lightSurfaceLow: '#f9f3ec',
        lightSurfaceContainer: '#f2ece4',
        lightSurfaceHigh: '#ece6de',
        lightSurfaceHighest: '#e5dfd7',
        darkBackground: '#17130f',
        darkSurface: '#17130f',
        darkSurfaceLow: '#1f1a15',
        darkSurfaceContainer: '#26211b',
        darkSurfaceHigh: '#302c25',
        darkSurfaceHighest: '#3b362f',
    },
    rose: {
        primary: '#904a5a',
        onPrimary: '#ffffff',
        primaryContainer: '#ffd9df',
        onPrimaryContainer: '#3b0718',
        secondary: '#74565d',
        onSecondary: '#ffffff',
        secondaryContainer: '#ffd9df',
        onSecondaryContainer: '#2b151a',
        tertiary: '#7b5732',
        onTertiary: '#ffffff',
        tertiaryContainer: '#ffddb9',
        onTertiaryContainer: '#2d1600',
        accent: '#a95f70',
        lightBackground: '#fff8f8',
        lightSurface: '#fff8f8',
        lightSurfaceLow: '#faf1f2',
        lightSurfaceContainer: '#f3eaeb',
        lightSurfaceHigh: '#ede4e5',
        lightSurfaceHighest: '#e7ddde',
        darkBackground: '#171214',
        darkSurface: '#171214',
        darkSurfaceLow: '#1f191c',
        darkSurfaceContainer: '#271f23',
        darkSurfaceHigh: '#31292d',
        darkSurfaceHighest: '#3b3337',
    },
}

const lightBase = {
    background: '#fcfcff',
    surface: '#fcfcff',
    surfaceBright: '#fcfcff',
    surfaceDim: '#d9d9e0',
    surfaceContainerLowest: '#ffffff',
    surfaceContainerLow: '#f6f6fc',
    surfaceContainer: '#f0f0f7',
    surfaceContainerHigh: '#ebebf1',
    surfaceContainerHighest: '#e5e5ec',
    surfaceVariant: '#e2e2ec',
    onSurface: '#1b1b21',
    onSurfaceVariant: '#45464f',
    onBackground: '#1b1b21',
    outline: '#757680',
    outlineVariant: '#c5c6d0',
    inverseSurface: '#303036',
    inverseOnSurface: '#f2f0f7',
    inversePrimary: '#b7c4ff',
    shadow: '#000000',
    scrim: '#000000',
    surfaceTint: '#3559c7',
    error: '#ba1a1a',
    onError: '#ffffff',
    errorContainer: '#ffdad6',
    onErrorContainer: '#410002',
}

const darkBase = {
    background: '#131318',
    surface: '#131318',
    surfaceBright: '#39393f',
    surfaceDim: '#131318',
    surfaceContainerLowest: '#0e0e13',
    surfaceContainerLow: '#1b1b21',
    surfaceContainer: '#1f1f25',
    surfaceContainerHigh: '#2a292f',
    surfaceContainerHighest: '#34343a',
    surfaceVariant: '#45464f',
    onSurface: '#e4e2e9',
    onSurfaceVariant: '#c5c6d0',
    onBackground: '#e4e2e9',
    outline: '#8f9099',
    outlineVariant: '#45464f',
    inverseSurface: '#e4e2e9',
    inverseOnSurface: '#303036',
    inversePrimary: '#3559c7',
    shadow: '#000000',
    scrim: '#000000',
    surfaceTint: '#b7c4ff',
    error: '#ffb4ab',
    onError: '#690005',
    errorContainer: '#93000a',
    onErrorContainer: '#ffdad6',
}

function buildTheme(mode: ThemeMode, accent: ThemeAccent): ThemeDefinition {
    const palette = accentPresets[accent]
    const base = mode === 'dark' ? darkBase : lightBase
    const baseColors =
        mode === 'dark'
            ? {
                  background: palette.darkBackground,
                  surface: palette.darkSurface,
                  surfaceContainerLow: palette.darkSurfaceLow,
                  surfaceContainer: palette.darkSurfaceContainer,
                  surfaceContainerHigh: palette.darkSurfaceHigh,
                  surfaceContainerHighest: palette.darkSurfaceHighest,
              }
            : {
                  background: palette.lightBackground,
                  surface: palette.lightSurface,
                  surfaceContainerLow: palette.lightSurfaceLow,
                  surfaceContainer: palette.lightSurfaceContainer,
                  surfaceContainerHigh: palette.lightSurfaceHigh,
                  surfaceContainerHighest: palette.lightSurfaceHighest,
              }

    return {
        dark: mode === 'dark',
        colors: {
            primary: palette.primary,
            'on-primary': palette.onPrimary,
            'primary-container': palette.primaryContainer,
            'on-primary-container': palette.onPrimaryContainer,
            secondary: palette.secondary,
            'on-secondary': palette.onSecondary,
            'secondary-container': palette.secondaryContainer,
            'on-secondary-container': palette.onSecondaryContainer,
            tertiary: palette.tertiary,
            'on-tertiary': palette.onTertiary,
            'tertiary-container': palette.tertiaryContainer,
            'on-tertiary-container': palette.onTertiaryContainer,
            accent: palette.accent,
            info: '#38bdf8',
            success: '#22c55e',
            warning: '#f59e0b',
            error: base.error,
            'on-error': base.onError,
            'error-container': base.errorContainer,
            'on-error-container': base.onErrorContainer,
            background: baseColors.background,
            surface: baseColors.surface,
            'surface-bright': base.surfaceBright,
            'surface-dim': base.surfaceDim,
            'surface-container-lowest': base.surfaceContainerLowest,
            'surface-container-low': baseColors.surfaceContainerLow,
            'surface-container': baseColors.surfaceContainer,
            'surface-container-high': baseColors.surfaceContainerHigh,
            'surface-container-highest': baseColors.surfaceContainerHighest,
            'surface-variant': base.surfaceVariant,
            'on-surface': base.onSurface,
            'on-surface-variant': base.onSurfaceVariant,
            'on-background': base.onBackground,
            outline: base.outline,
            'outline-variant': base.outlineVariant,
            'inverse-surface': base.inverseSurface,
            'inverse-on-surface': base.inverseOnSurface,
            'inverse-primary': base.inversePrimary,
            shadow: base.shadow,
            scrim: base.scrim,
            'surface-tint': base.surfaceTint,
        },
        variables: {
            'border-opacity': 1,
            'high-emphasis-opacity': 1,
            'medium-emphasis-opacity': 0.8,
        },
    }
}

const themes: Record<string, ThemeDefinition> = {}

;(Object.keys(accentPresets) as ThemeAccent[]).forEach((accent) => {
    themes[`light-${accent}`] = buildTheme('light', accent)
    themes[`dark-${accent}`] = buildTheme('dark', accent)
})

export const vuetify = createVuetify({
    icons: {
        defaultSet: 'mdi',
    },
    theme: {
        defaultTheme: 'light-blue',
        themes,
    },
    defaults: {
        VBtn: {
            rounded: 'xl',
            elevation: 0,
            style: 'text-transform: none;',
        },
        VAppBar: {
            elevation: 0,
        },
        VCard: {
            rounded: 'xl',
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
            rounded: 'xl',
            variant: 'outlined',
            style: '--v-border-opacity: 0.12; font-weight: 500;',
        },
        VListItem: {
            rounded: 'xl',
            ripple: false,
            variant: 'text',
        },
    },
})

export const themeOptions = {
    accents: Object.keys(accentPresets) as ThemeAccent[],
    defaultThemeName: 'light-blue',
}
