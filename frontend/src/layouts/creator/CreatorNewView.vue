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
const flowSteps = [
    { title: '基本信息', description: '先确定标题、摘要和归属社区。', active: true },
    { title: '上传资源', description: '接着上传视频或教程原稿。' },
    { title: '编辑步骤', description: '再补充时间轴和分步骤内容。' },
    { title: '预览提交', description: '最后检查效果并提交审核。' },
]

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
            <div class="creator-intake-header">
                <div>
                    <p class="creator-intake-kicker">Creator Flow</p>
                    <h1 class="text-h5 font-weight-bold mb-2">新建教程草稿</h1>
                    <p class="creator-intake-copy">先完成基础信息，创建后我们会带你继续进入上传、编辑和预览流程。</p>
                </div>
            </div>

            <ol class="creator-intake-steps" aria-label="创作流程">
                <li
                    v-for="(step, index) in flowSteps"
                    :key="step.title"
                    class="creator-intake-step"
                    :class="{ 'creator-intake-step--active': step.active }"
                >
                    <span class="creator-intake-step__index">{{ index + 1 }}</span>
                    <div>
                        <strong>{{ step.title }}</strong>
                        <p>{{ step.description }}</p>
                    </div>
                </li>
            </ol>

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

<style scoped>
.creator-intake-header {
    margin-bottom: 18px;
}

.creator-intake-kicker {
    margin: 0 0 10px;
    color: rgba(var(--v-theme-on-surface), 0.52);
    font-size: 0.78rem;
    font-weight: 700;
    letter-spacing: 0.08em;
    text-transform: uppercase;
}

.creator-intake-copy {
    max-width: 620px;
    margin: 0;
    color: rgba(var(--v-theme-on-surface), 0.68);
    font-size: 0.94rem;
    line-height: 1.6;
}

.creator-intake-steps {
    display: grid;
    gap: 12px;
    margin: 0 0 24px;
    padding: 0;
    list-style: none;
}

.creator-intake-step {
    display: flex;
    gap: 14px;
    align-items: flex-start;
    padding: 14px 16px;
    border: 1px solid rgba(var(--v-theme-outline-variant), 1);
    border-radius: 18px;
    background: rgb(var(--v-theme-surface-container-low));
}

.creator-intake-step--active {
    border-color: rgba(var(--v-theme-primary), 0.34);
    background: rgba(var(--v-theme-primary), 0.07);
}

.creator-intake-step__index {
    display: inline-flex;
    width: 30px;
    height: 30px;
    align-items: center;
    justify-content: center;
    flex: 0 0 auto;
    border-radius: 999px;
    background: rgba(var(--v-theme-on-surface), 0.08);
    color: rgb(var(--v-theme-on-surface));
    font-size: 0.88rem;
    font-weight: 700;
}

.creator-intake-step--active .creator-intake-step__index {
    background: rgb(var(--v-theme-primary));
    color: rgb(var(--v-theme-on-primary));
}

.creator-intake-step strong {
    display: block;
    margin-bottom: 4px;
    color: rgb(var(--v-theme-on-surface));
    font-size: 0.96rem;
}

.creator-intake-step p {
    margin: 0;
    color: rgba(var(--v-theme-on-surface), 0.66);
    font-size: 0.88rem;
    line-height: 1.55;
}
</style>
