<script setup lang="ts">
import type { SourceValidationDTO } from '@/types/creator'

defineProps<{
    validation: SourceValidationDTO | null
}>()
</script>

<template>
    <v-alert v-if="validation && (validation.errors.length || validation.hints.length)" class="mt-3" type="info" variant="tonal" density="compact">
        <div v-for="item in [...validation.errors, ...validation.hints]" :key="item.code + item.message">
            {{ item.message }}
            <small v-if="item.suggestion" class="d-block">{{ item.suggestion }}</small>
        </div>
    </v-alert>
</template>
