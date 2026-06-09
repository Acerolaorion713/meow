<script setup lang="ts">
import { computed } from 'vue'
import type { CreatorUploadForm } from '@/types/creator'

const props = defineProps<{
    form: CreatorUploadForm
    communitiesLoading?: boolean
    communityItems?: { title: string; value: number }[]
}>()

const emit = defineEmits<{
    'update:form': [form: CreatorUploadForm]
}>()

const title = computed({
    get: () => props.form.title,
    set: (value: string) => {
        emit('update:form', { ...props.form, title: value })
    },
})

const summary = computed({
    get: () => props.form.summary,
    set: (value: string) => {
        emit('update:form', { ...props.form, summary: value })
    },
})

const communityId = computed({
    get: () => props.form.communityId,
    set: (value: number) => {
        emit('update:form', { ...props.form, communityId: value })
    },
})
</script>

<template>
    <v-card class="creator-flow-card" variant="flat">
        <h2>基础信息</h2>
        <label>标题 <span>*</span></label>
        <v-text-field v-model="title" class="creator-md-field" hide-details variant="outlined" density="comfortable" />
        <label>简介 <span>*</span></label>
        <v-textarea v-model="summary" class="creator-md-field creator-summary-field" variant="outlined" rows="7" no-resize maxlength="500" counter />
        <label>所属社区 <span>*</span></label>
        <v-select
            v-model="communityId"
            :items="communityItems ?? [{ title: 'Frontend', value: 3 }, { title: 'AI 应用实验室', value: 4 }]"
            :loading="communitiesLoading"
            class="creator-md-field"
            hide-details
            variant="outlined"
        />
    </v-card>
</template>
