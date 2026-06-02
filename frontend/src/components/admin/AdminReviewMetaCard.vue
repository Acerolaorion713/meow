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
            <h3>Basic Info</h3>
            <dl>
                <div>
                    <dt>Creator</dt>
                    <dd>{{ detail.author.nickname }}</dd>
                </div>
                <div>
                    <dt>Community</dt>
                    <dd class="admin-linkish">{{ detail.community.name }}</dd>
                </div>
                <div>
                    <dt>Duration</dt>
                    <dd>{{ formatMs(detail.durationMs) }}</dd>
                </div>
                <div>
                    <dt>Submitted</dt>
                    <dd>{{ detail.submittedAt }}</dd>
                </div>
            </dl>
        </v-card>
        <v-card class="admin-detail-info-card" variant="flat">
            <h3>Summary</h3>
            <p>{{ detail.summary }}</p>
        </v-card>
    </div>
</template>
