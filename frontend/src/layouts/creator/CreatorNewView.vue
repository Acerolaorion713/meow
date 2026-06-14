<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getCommunityPageApi } from '@/api/community'
import { creatorRepository } from '@/api/creator'
import { getApiErrorMessage } from '@/utils/api'
import { resolveCreatorStepRoute, TEMP_CREATOR_SUMMARY, TEMP_CREATOR_TITLE, writeCreatorDraftStep } from '@/utils/creatorFlow'
import '@/styles/creator.scss'

const route = useRoute()
const router = useRouter()
const loading = ref(true)
const error = reactive({
    show: false,
    message: '',
})

async function createAndEnterUpload(): Promise<void> {
    loading.value = true
    error.show = false
    try {
        const queryCommunityId = Number.parseInt(String(route.query.communityId ?? ''), 10)
        const page = await getCommunityPageApi({ view: 'ALL', page: 1, size: 100 })
        const preferred = Number.isFinite(queryCommunityId)
            ? page.items.find((community) => Number(community.id) === queryCommunityId)?.id
            : null
        const communityId = preferred ?? page.items[0]?.id
        if (communityId == null) {
            error.message = '暂时没有可投稿的社区'
            error.show = true
            return
        }

        const tutorial = await creatorRepository.createTutorial({
            title: TEMP_CREATOR_TITLE,
            summary: TEMP_CREATOR_SUMMARY,
            communityId,
        })
        writeCreatorDraftStep(tutorial.id, 'UPLOAD')
        await router.replace(resolveCreatorStepRoute(tutorial.id, 'UPLOAD'))
    } catch (caught) {
        error.message = getApiErrorMessage(caught, '新建投稿失败，请稍后再试')
        error.show = true
    } finally {
        loading.value = false
    }
}

onMounted(() => {
    void createAndEnterUpload()
})
</script>

<template>
    <v-container class="creator-page creator-narrow">
        <v-card class="creator-flow-card" variant="flat">
            <div class="d-flex flex-column align-center justify-center ga-4 py-8 text-center">
                <v-progress-circular v-if="loading" color="primary" indeterminate size="42" width="4" />
                <div>
                    <h1 class="text-h5 font-weight-bold mb-2">正在创建投稿草稿</h1>
                    <p class="meow-muted ma-0">创建完成后会直接进入素材上传页。</p>
                </div>
                <v-alert v-if="error.show" type="warning" variant="tonal" class="w-100">
                    <div class="d-flex align-center justify-space-between ga-4">
                        <span>{{ error.message }}</span>
                        <v-btn variant="text" color="warning" :loading="loading" @click="createAndEnterUpload">重试</v-btn>
                    </div>
                </v-alert>
                <v-btn v-if="error.show" variant="text" @click="router.replace('/creator')">返回创作中心</v-btn>
            </div>
        </v-card>
    </v-container>
</template>
