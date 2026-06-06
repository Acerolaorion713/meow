<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getCommunityPageApi } from '@/api/community'
import { creatorRepository } from '@/api/creator'
import '@/styles/creator.scss'

const route = useRoute()
const router = useRouter()
const saving = ref(false)
const communitiesLoading = ref(false)
const communityItems = ref<{ title: string; value: number | string }[]>([])
const form = reactive<{ title: string; summary: string; communityId: number | string | null }>({ title: '', summary: '', communityId: null })
const initialCommunityId = Number.parseInt(String(route.query.communityId ?? ''), 10)

const canSubmit = computed(() => Boolean(form.title.trim() && form.summary.trim() && form.communityId != null))

async function loadCommunities(): Promise<void> {
    communitiesLoading.value = true
    try {
        const page = await getCommunityPageApi({ view: 'ALL', page: 1, size: 100 })
        communityItems.value = page.items.map((community) => ({
            title: community.name,
            value: community.id,
        }))
        const preferredCommunity = Number.isFinite(initialCommunityId)
            ? communityItems.value.find((community) => Number(community.value) === initialCommunityId)?.value
            : null
        form.communityId = preferredCommunity ?? communityItems.value[0]?.value ?? null
    } finally {
        communitiesLoading.value = false
    }
}

async function submit(): Promise<void> {
    if (form.communityId == null) return
    saving.value = true
    try {
        const tutorial = await creatorRepository.createTutorial({
            title: form.title,
            summary: form.summary,
            communityId: form.communityId,
        })
        await router.push(`/creator/${String(tutorial.id)}/upload`)
    } finally {
        saving.value = false
    }
}

onMounted(() => {
    void loadCommunities()
})
</script>

<template>
    <v-container class="creator-page creator-narrow">
        <v-card class="pa-6" variant="flat">
            <h1 class="text-h5 font-weight-bold mb-4">新建教程草稿</h1>
            <v-form @submit.prevent="submit">
                <v-text-field v-model="form.title" label="标题" required />
                <v-textarea v-model="form.summary" label="简介" required rows="4" />
                <v-select v-model="form.communityId" label="社区" :items="communityItems" :loading="communitiesLoading" required />
                <div class="d-flex justify-end ga-2">
                    <v-btn variant="text" @click="$router.push('/creator')">取消</v-btn>
                    <v-btn color="primary" type="submit" :loading="saving" :disabled="!canSubmit">创建并上传</v-btn>
                </div>
            </v-form>
        </v-card>
    </v-container>
</template>
