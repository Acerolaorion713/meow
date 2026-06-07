<script setup lang="ts">
import type { AdminReviewDetailDTO } from '@/types/adminReview'
import { formatMs } from '@/utils/time'

defineProps<{
    detail: AdminReviewDetailDTO
}>()
</script>

<template>
    <div class="admin-detail-info-grid">
        <v-card class="admin-detail-info-card" variant="flat">
            <h3>基础信息</h3>
            <dl>
                <div>
                    <dt>创作者</dt>
                    <dd>{{ detail.creator.nickname }}</dd>
                </div>
                <div>
                    <dt>社区</dt>
                    <dd class="admin-linkish">{{ detail.community.name }}</dd>
                </div>
                <div>
                    <dt>时长</dt>
                    <dd>{{ formatMs(detail.video.durationMs) }}</dd>
                </div>
                <div>
                    <dt>提交时间</dt>
                    <dd>{{ detail.tutorial.submittedAt }}</dd>
                </div>
            </dl>
        </v-card>
        <v-card class="admin-detail-info-card" variant="flat">
            <h3>简介</h3>
            <p>{{ detail.tutorial.summary }}</p>
        </v-card>
    </div>
</template>
