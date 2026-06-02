<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { creatorRepository } from '@/api/creatorRepository'
import '@/styles/creator.scss'

const router = useRouter()
const saving = ref(false)
const form = reactive({ title: '', summary: '', communityId: 3 })

async function submit(): Promise<void> {
    saving.value = true
    try {
        const tutorial = await creatorRepository.createTutorial(form)
        await router.push(`/creator/${String(tutorial.id)}/upload`)
    } finally {
        saving.value = false
    }
}
</script>

<template>
    <v-container class="creator-page creator-narrow">
        <v-card class="pa-6" variant="flat">
            <h1 class="text-h5 font-weight-bold mb-4">新建教程草稿</h1>
            <v-form @submit.prevent="submit">
                <v-text-field v-model="form.title" label="标题" required />
                <v-textarea v-model="form.summary" label="简介" required rows="4" />
                <v-select v-model="form.communityId" label="社区" :items="[{ title: '前端创作营', value: 3 }, { title: 'AI 应用实验室', value: 4 }]" required />
                <div class="d-flex justify-end ga-2">
                    <v-btn variant="text" @click="$router.push('/creator')">取消</v-btn>
                    <v-btn color="primary" type="submit" :loading="saving" :disabled="!form.title || !form.summary">创建并上传</v-btn>
                </div>
            </v-form>
        </v-card>
    </v-container>
</template>
