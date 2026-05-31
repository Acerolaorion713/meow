<script setup lang="ts">
import type { CreateCommunityRequest } from '@/types/community'

defineProps<{
    modelValue: boolean
    form: CreateCommunityRequest
    fieldErrors: {
        name?: string
        slug?: string
        description?: string
        general?: string
    }
    loading?: boolean
}>()

const emit = defineEmits<{
    'update:modelValue': [value: boolean]
    'update:field': [field: keyof CreateCommunityRequest, value: string]
    submit: []
    cancel: []
    normalizeSlug: []
}>()

function closeDialog(): void {
    emit('update:modelValue', false)
    emit('cancel')
}
</script>

<template>
    <v-dialog :model-value="modelValue" max-width="520" @update:model-value="emit('update:modelValue', $event)">
        <v-card class="community-create-dialog" rounded="xl">
            <v-card-title class="d-flex align-start justify-space-between ga-4">
                <div>
                    <h2 class="text-h6 meow-heading">创建社区</h2>
                    <p class="text-body-2 meow-muted">创建一个教程主题空间，用于聚合相关教程。</p>
                </div>
                <v-btn icon="mdi-close" variant="text" size="small" @click="closeDialog" />
            </v-card-title>

            <v-card-text>
                <v-form @submit.prevent="emit('submit')">
                    <v-text-field
                        :model-value="form.name"
                        label="社区名称 *"
                        placeholder="例如：Frontend Development"
                        hint="用于展示给用户看的社区名称。"
                        persistent-hint
                        variant="outlined"
                        density="comfortable"
                        :error-messages="fieldErrors.name"
                        @update:model-value="emit('update:field', 'name', String($event))"
                    />

                    <v-text-field
                        :model-value="form.slug"
                        label="社区标识 slug *"
                        placeholder="例如：frontend-development"
                        hint="用于生成社区链接：/community/frontend-development"
                        persistent-hint
                        variant="outlined"
                        density="comfortable"
                        class="mt-4"
                        :error-messages="fieldErrors.slug"
                        @update:model-value="emit('update:field', 'slug', String($event))"
                        @blur="emit('normalizeSlug')"
                    />

                    <v-textarea
                        :model-value="form.description"
                        label="社区简介"
                        placeholder="简单说明这个社区会聚合哪些教程。"
                        variant="outlined"
                        density="comfortable"
                        rows="3"
                        no-resize
                        counter="500"
                        class="mt-4"
                        :error-messages="fieldErrors.description"
                        @update:model-value="emit('update:field', 'description', String($event))"
                    />

                    <v-alert
                        v-if="fieldErrors.general"
                        type="error"
                        variant="tonal"
                        density="compact"
                        class="mt-2"
                    >
                        {{ fieldErrors.general }}
                    </v-alert>
                </v-form>
            </v-card-text>

            <v-card-actions class="px-6 pb-6">
                <v-spacer />
                <v-btn variant="text" rounded="pill" @click="closeDialog">取消</v-btn>
                <v-btn
                    color="on-surface"
                    variant="flat"
                    rounded="pill"
                    :loading="loading"
                    @click="emit('submit')"
                >
                    创建社区
                </v-btn>
            </v-card-actions>
        </v-card>
    </v-dialog>
</template>
