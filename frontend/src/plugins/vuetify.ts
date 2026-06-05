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
        primary: '#0b57d0',
        onPrimary: '#ffffff',
        primaryContainer: '#d3e3fd',
        onPrimaryContainer: '#041e49',
        secondary: '#545f71',
        onSecondary: '#ffffff',
        secondaryContainer: '#d8e2f8',
        onSecondaryContainer: '#111c2b',
        tertiary: '#705575',
        onTertiary: '#ffffff',
        tertiaryContainer: '#f7d9fb',
        onTertiaryContainer: '#28132d',
        accent: '#0b57d0',
        lightBackground: '#f8f9ff',
        lightSurface: '#f8f9ff',
        lightSurfaceLow: '#f2f4fb',
        lightSurfaceContainer: '#ebedf5',
        lightSurfaceHigh: '#e5e8f0',
        lightSurfaceHighest: '#dfe2ea',
        darkBackground: '#10131c',
        darkSurface: '#10131c',
        darkSurfaceLow: '#181b24',
        darkSurfaceContainer: '#1d202a',
        darkSurfaceHigh: '#282b34',
        darkSurfaceHighest: '#32353e',
    },
    teal: {
        primary: '#006a60',
        onPrimary: '#ffffff',
        primaryContainer: '#9ff2e3',
        onPrimaryContainer: '#00201c',
        secondary: '#4b635f',
        onSecondary: '#ffffff',
        secondaryContainer: '#cde8e2',
        onSecondaryContainer: '#06201c',
        tertiary: '#456179',
        onTertiary: '#ffffff',
        tertiaryContainer: '#cbe6ff',
        onTertiaryContainer: '#001e31',
        accent: '#006a60',
        lightBackground: '#f4fdfa',
        lightSurface: '#f4fdfa',
        lightSurfaceLow: '#edf7f4',
        lightSurfaceContainer: '#e6f1ed',
        lightSurfaceHigh: '#dfece7',
        lightSurfaceHighest: '#d8e5e0',
        darkBackground: '#0f1514',
        darkSurface: '#0f1514',
        darkSurfaceLow: '#161e1d',
        darkSurfaceContainer: '#1b2523',
        darkSurfaceHigh: '#26302e',
        darkSurfaceHighest: '#303a38',
    },
    amber: {
        primary: '#8a4f00',
        onPrimary: '#ffffff',
        primaryContainer: '#ffddb8',
        onPrimaryContainer: '#2c1600',
        secondary: '#705b40',
        onSecondary: '#ffffff',
        secondaryContainer: '#fae0bb',
        onSecondaryContainer: '#271904',
        tertiary: '#55633a',
        onTertiary: '#ffffff',
        tertiaryContainer: '#d8e9b5',
        onTertiaryContainer: '#141f00',
        accent: '#8a4f00',
        lightBackground: '#fffaf4',
        lightSurface: '#fffaf4',
        lightSurfaceLow: '#f9f2ea',
        lightSurfaceContainer: '#f2ebe2',
        lightSurfaceHigh: '#ece5dc',
        lightSurfaceHighest: '#e6ded5',
        darkBackground: '#17130f',
        darkSurface: '#17130f',
        darkSurfaceLow: '#1f1a15',
        darkSurfaceContainer: '#26211b',
        darkSurfaceHigh: '#302c25',
        darkSurfaceHighest: '#3b362f',
    },
    rose: {
        primary: '#b3261e',
        onPrimary: '#ffffff',
        primaryContainer: '#f9dedc',
        onPrimaryContainer: '#410e0b',
        secondary: '#775651',
        onSecondary: '#ffffff',
        secondaryContainer: '#ffdad4',
        onSecondaryContainer: '#2c1512',
        tertiary: '#705c2e',
        onTertiary: '#ffffff',
        tertiaryContainer: '#f8df95',
        onTertiaryContainer: '#241a00',
        accent: '#b3261e',
        lightBackground: '#fff8f6',
        lightSurface: '#fff8f6',
        lightSurfaceLow: '#faf1ef',
        lightSurfaceContainer: '#f4eae7',
        lightSurfaceHigh: '#eee4e1',
        lightSurfaceHighest: '#e8dddb',
        darkBackground: '#1a1110',
        darkSurface: '#1a1110',
        darkSurfaceLow: '#221918',
        darkSurfaceContainer: '#2a1f1e',
        darkSurfaceHigh: '#352927',
        darkSurfaceHighest: '#403331',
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
            info: '#0b57d0',
            success: '#1e8e3e',
            warning: '#b06000',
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
