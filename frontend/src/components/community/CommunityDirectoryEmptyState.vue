<script setup lang="ts">
import { computed } from 'vue'
import type { CommunityListView } from '@/types/community'

const props = defineProps<{
    view: CommunityListView
    authRequired?: boolean
    searching?: boolean
}>()

const emit = defineEmits<{
    login: []
}>()

const isFollowingView = computed(() => props.view === 'FOLLOWED')
const hasSearch = computed(() => Boolean(props.searching))
</script>

<template>
    <div v-if="authRequired" class="community-directory-empty">
        <v-icon icon="mdi-account-heart-outline" size="34" />
        <h2>登录后查看你关注的社区</h2>
        <p>登录后，你关注的社区会显示在这里。</p>
        <v-btn color="primary" rounded="pill" @click="emit('login')">去登录</v-btn>
    </div>

    <div v-else class="community-directory-empty">
        <v-icon icon="mdi-compass-off-outline" size="34" />
        <h2>{{ hasSearch ? '没有找到匹配的社区' : isFollowingView ? '你还没有关注社区' : '暂无社区' }}</h2>
        <p>
            {{
                hasSearch
                    ? '试试更短的关键词，或者切换到其他社区分类看看。'
                    : isFollowingView
                    ? '进入社区详情页后可以关注感兴趣的社区。'
                    : '社区会用于组织教程主题，后续你可以从这里发现相关教程。'
            }}
        </p>
    </div>
</template>
