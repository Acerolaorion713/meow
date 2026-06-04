<script setup lang="ts">
import { computed, useAttrs } from 'vue'

const props = defineProps<{
    modelValue: string
    items: string[]
    placeholder: string
    name: string
}>()

const emit = defineEmits<{
    'update:modelValue': [value: string]
    submit: []
    blur: []
    clearHistory: []
    removeHistory: [value: string]
}>()

const attrs = useAttrs()
const fieldName = computed(() => `meow-${props.name}-search-${Date.now().toString(36)}`)

function stringFromUnknown(value: unknown): string {
    return typeof value === 'string' || typeof value === 'number' || typeof value === 'boolean'
        ? String(value)
        : ''
}

function updateValue(value: unknown): void {
    emit('update:modelValue', stringFromUnknown(value))
}

function itemText(item: unknown): string {
    if (item && typeof item === 'object') {
        const candidate = item as { title?: unknown; value?: unknown; raw?: unknown }
        return stringFromUnknown(candidate.title) || stringFromUnknown(candidate.value) || stringFromUnknown(candidate.raw)
    }
    return stringFromUnknown(item)
}

function listItemProps(itemProps: unknown): Record<string, unknown> {
    const rest = { ...((itemProps ?? {}) as Record<string, unknown>) }
    delete rest.title
    delete rest.value
    return rest
}
</script>

<template>
    <v-combobox
        v-bind="attrs"
        :model-value="modelValue"
        :items="items"
        :placeholder="placeholder"
        :name="fieldName"
        class="search-history-field"
        autocomplete="new-password"
        autocapitalize="off"
        autocorrect="off"
        spellcheck="false"
        data-lpignore="true"
        data-1p-ignore="true"
        data-form-type="other"
        :menu-props="{ contentClass: 'search-history-menu', offset: 10 }"
        @update:model-value="updateValue"
        @keyup.enter="emit('submit')"
        @blur="emit('blur')"
    >
        <template v-if="items.length" #prepend-item>
            <div class="search-history-header">
                <div class="search-history-header__title">
                    <v-icon icon="mdi-history" size="24" />
                    <span>搜索历史</span>
                </div>
                <v-btn class="search-history-clear" variant="text" size="small" @mousedown.prevent @click.stop="emit('clearHistory')">
                    清空历史
                </v-btn>
            </div>
        </template>

        <template #item="{ props: itemProps, item }">
            <v-list-item v-bind="listItemProps(itemProps)" class="search-history-item" rounded="lg">
                <template #prepend>
                    <span class="search-history-item__icon">
                        <v-icon icon="mdi-history" size="22" />
                    </span>
                </template>
                <v-list-item-title>{{ itemText(item) }}</v-list-item-title>
                <template #append>
                    <v-btn
                        class="search-history-remove"
                        icon="mdi-close"
                        variant="text"
                        size="small"
                        @mousedown.prevent
                        @click.stop="emit('removeHistory', itemText(item))"
                    />
                </template>
            </v-list-item>
        </template>

        <template #append-item>
            <div class="search-history-footer">
                <v-icon icon="mdi-magnify" size="24" />
                <span>按</span>
                <kbd>Enter</kbd>
                <span>搜索 "{{ modelValue.trim() }}"</span>
            </div>
        </template>
    </v-combobox>
</template>

<style>
.search-history-menu {
    overflow: hidden;
    border: 1px solid rgba(var(--v-theme-on-surface), 0.08);
    border-radius: 22px !important;
    background: color-mix(in srgb, rgb(var(--v-theme-surface)) 97%, transparent);
    box-shadow: 0 18px 44px rgba(15, 23, 42, 0.16);
    backdrop-filter: blur(18px);
}

.search-history-menu .v-list {
    padding: 0;
    background: transparent;
}

.search-history-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 20px 22px 14px;
    color: rgba(var(--v-theme-on-surface), 0.58);
}

.search-history-header__title {
    display: inline-flex;
    gap: 12px;
    align-items: center;
    font-size: 1.02rem;
    font-weight: 760;
}

.search-history-clear {
    color: rgb(var(--v-theme-primary)) !important;
    font-size: 0.95rem;
    font-weight: 820;
    letter-spacing: 0;
}

.search-history-item {
    min-height: 58px;
    margin: 4px 14px;
    padding-inline: 8px 10px !important;
    color: rgba(var(--v-theme-on-surface), 0.82);
    font-size: 1rem;
    font-weight: 720;
    transition:
        background-color 0.16s ease,
        color 0.16s ease;
}

.search-history-item:hover {
    background: color-mix(in srgb, rgb(var(--v-theme-primary)) 7%, transparent);
    color: rgb(var(--v-theme-on-surface));
}

.search-history-item__icon {
    display: inline-flex;
    width: 38px;
    height: 38px;
    align-items: center;
    justify-content: center;
    border-radius: 50%;
    background: color-mix(in srgb, rgb(var(--v-theme-primary)) 9%, transparent);
    color: rgba(var(--v-theme-on-surface), 0.58);
}

.search-history-remove {
    width: 34px !important;
    height: 34px !important;
    border-radius: 50% !important;
    background: rgba(var(--v-theme-on-surface), 0.06) !important;
    color: rgba(var(--v-theme-on-surface), 0.58) !important;
    transition:
        background-color 0.16s ease,
        color 0.16s ease,
        transform 0.14s ease;
}

.search-history-remove:hover {
    background: rgba(var(--v-theme-on-surface), 0.1) !important;
    color: rgb(var(--v-theme-on-surface)) !important;
}

.search-history-remove:active {
    transform: scale(0.94);
}

.search-history-footer {
    display: flex;
    gap: 10px;
    align-items: center;
    padding: 16px 22px 20px;
    border-top: 1px solid rgba(var(--v-theme-on-surface), 0.08);
    color: rgba(var(--v-theme-on-surface), 0.58);
    font-size: 0.98rem;
    font-weight: 720;
}

.search-history-footer kbd {
    min-width: 54px;
    padding: 4px 10px;
    border: 0;
    border-radius: 8px;
    background: rgba(var(--v-theme-on-surface), 0.06);
    color: rgba(var(--v-theme-on-surface), 0.7);
    font: inherit;
    text-align: center;
    box-shadow: none;
}
</style>
