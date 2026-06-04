<script setup lang="ts">
import type { CommunityOverviewViewModel } from '@/types/community'
import { formatCompactNumber } from '@/utils/format'

defineProps<{
    overview: CommunityOverviewViewModel
}>()

defineEmits<{
    create: []
}>()
</script>

<template>
    <header class="community-directory-hero">
        <div class="community-directory-hero-copy">
            <div class="community-hero-icon">
                <v-icon icon="mdi-compass-outline" size="26" />
            </div>
            <div>
                <h1 class="text-h5 meow-heading">探索社区</h1>
                <p class="text-body-2 meow-muted">
                    关注感兴趣的社区，浏览其中的结构化教程，并进入可执行学习流程。
                </p>
                <div class="community-hero-stats">
                    <span>{{ overview.communityCount }} 个社区</span>
                    <span>{{ formatCompactNumber(overview.tutorialCount) }} 个教程</span>
                    <span>{{ formatCompactNumber(overview.followCount) }} 次关注</span>
                </div>
            </div>
        </div>
        <v-btn
            class="community-create-btn"
            prepend-icon="mdi-folder-plus-outline"
            color="primary"
            variant="flat"
            rounded="pill"
            @click="$emit('create')"
        >
            创建社区
        </v-btn>
        <v-icon class="community-hero-watermark" icon="mdi-compass-outline" size="148" />
    </header>
</template>
