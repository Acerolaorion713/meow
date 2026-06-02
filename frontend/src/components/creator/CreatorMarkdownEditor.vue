<script setup lang="ts">
defineProps<{
    source: string
}>()

const emit = defineEmits<{
    'update:source': [value: string]
}>()
</script>

<template>
    <v-textarea
        :model-value="source"
        class="markdown-editor"
        rows="20"
        hide-details
        variant="plain"
        placeholder="Write Markdown..."
        @update:model-value="emit('update:source', String($event))"
    />
</template>
