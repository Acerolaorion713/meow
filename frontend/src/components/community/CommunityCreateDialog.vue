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
    <v-dialog :model-value="modelValue" max-width="560" @update:model-value="emit('update:modelValue', $event)">
        <v-card class="community-create-dialog" rounded="xl">
            <v-card-title class="community-create-header">
                <div>
                    <h2 class="meow-heading">创建社区</h2>
                    <p>创建一个教程主题空间，用于聚合相关教程。</p>
                </div>
                <div class="community-create-visual" aria-hidden="true">
                    <div class="community-visual-person community-visual-person--large" />
                    <div class="community-visual-person community-visual-person--small" />
                    <div class="community-visual-sparkle" />
                    <div class="community-visual-cube" />
                </div>
                <v-btn class="community-create-close" icon="mdi-close" variant="text" size="small" @click="closeDialog" />
            </v-card-title>

            <v-card-text>
                <v-form @submit.prevent="emit('submit')">
                    <label class="community-create-label">社区名称 <span>*</span></label>
                    <v-text-field
                        :model-value="form.name"
                        placeholder="请输入社区名称"
                        hint="用于展示给用户看的社区名称。"
                        persistent-hint
                        variant="outlined"
                        density="comfortable"
                        class="community-create-field"
                        :error="Boolean(fieldErrors.name)"
                        :error-messages="fieldErrors.name"
                        @update:model-value="emit('update:field', 'name', String($event))"
                    />

                    <label class="community-create-label">社区 Slug <span>*</span></label>
                    <v-text-field
                        :model-value="form.slug"
                        placeholder="请输入社区 Slug"
                        hint="用于生成社区链接，如 /community/frontend-development"
                        persistent-hint
                        variant="outlined"
                        density="comfortable"
                        class="community-create-field"
                        :error="Boolean(fieldErrors.slug)"
                        :error-messages="fieldErrors.slug"
                        @update:model-value="emit('update:field', 'slug', String($event))"
                        @blur="emit('normalizeSlug')"
                    />

                    <label class="community-create-label">社区简介</label>
                    <v-textarea
                        :model-value="form.description"
                        placeholder="请输入社区简介（选填）"
                        variant="outlined"
                        density="comfortable"
                        rows="4"
                        no-resize
                        counter="200"
                        maxlength="200"
                        class="community-create-field community-create-field--textarea"
                        :error="Boolean(fieldErrors.description)"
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

            <v-card-actions class="community-create-actions">
                <v-spacer />
                <v-btn class="community-create-cancel" variant="outlined" rounded="pill" @click="closeDialog">取消</v-btn>
                <v-btn
                    color="primary"
                    variant="flat"
                    rounded="pill"
                    class="community-create-submit"
                    :loading="loading"
                    @click="emit('submit')"
                >
                    创建社区
                </v-btn>
            </v-card-actions>
        </v-card>
    </v-dialog>
</template>
