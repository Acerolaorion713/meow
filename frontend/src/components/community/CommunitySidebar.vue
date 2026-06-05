<script setup lang="ts">
import { reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import type { CommunitySidebarViewModel } from '@/types/community'

const props = defineProps<{
    community: CommunitySidebarViewModel
    followLoading?: boolean
}>()

const emit = defineEmits<{
    toggleFollow: []
}>()

const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()
const snackbar = reactive({
    show: false,
    message: '',
    color: 'warning',
})

function handleFollowClick(): void {
    if (!authStore.isAuthenticated) {
        snackbar.message = '登录后才能关注社区'
        snackbar.show = true
        return
    }
    emit('toggleFollow')
}

function goLogin(): void {
    void router.push({
        path: route.path,
        query: { ...route.query, auth: '1', redirect: `/community/${props.community.slug}` },
        hash: route.hash,
    })
}

function submitTutorial(): void {
    void router.push({
        path: '/creator/new',
        query: {
            communityId: String(props.community.id),
            communitySlug: props.community.slug,
            communityName: props.community.name,
        },
    })
}
</script>

<template>
    <aside class="community-side-column">
        <v-card class="community-widget community-about-card pa-5" variant="flat">
            <div class="community-about-heading">
                <div class="community-avatar community-sidebar-avatar size-lg" :class="`is-${community.tone}`">
                    <v-img
                        v-if="community.iconUrl"
                        :src="community.iconUrl"
                        :alt="community.name"
                        cover
                        eager
                        width="54"
                        height="54"
                    />
                    <span v-else>{{ community.iconText }}</span>
                </div>
                <div>
                    <h2 class="text-h6 meow-heading">{{ community.name }}</h2>
                    <p class="community-slug">/community/{{ community.slug }}</p>
                </div>
            </div>

            <p class="community-about-description">{{ community.description }}</p>

            <v-btn
                block
                class="community-follow-btn"
                :class="{ 'is-followed': community.followed }"
                :color="community.followed ? 'surface-variant' : 'on-surface'"
                variant="flat"
                rounded="lg"
                :loading="followLoading"
                @click="handleFollowClick"
            >
                <span class="follow-default">{{ community.followed ? '已关注' : '关注社区' }}</span>
                <span v-if="community.followed" class="follow-hover">取消关注</span>
            </v-btn>

            <div class="community-stats">
                <div class="community-stat">
                    <v-icon icon="mdi-account-heart-outline" size="20" />
                    <div>
                        <strong>{{ community.followerLabel.replace(' 关注', '') }}</strong>
                        <span>关注</span>
                    </div>
                </div>
                <div class="community-stat">
                    <v-icon icon="mdi-book-open-variant-outline" size="20" />
                    <div>
                        <strong>{{ community.tutorialLabel.replace(' 教程', '') }}</strong>
                        <span>教程</span>
                    </div>
                </div>
                <div class="community-stat">
                    <v-icon icon="mdi-calendar-month-outline" size="20" />
                    <span>{{ community.createdLabel }}</span>
                </div>
            </div>
        </v-card>

        <v-card class="community-widget community-submit-card pa-5" variant="flat">
            <div class="widget-heading">
                <v-icon icon="mdi-send-outline" color="primary" size="18" />
                <h3>投稿到这个社区</h3>
            </div>
            <p>
                分享你的操作流程，发布结构化教程，帮助其他学习者复现完整过程。
            </p>
            <v-btn
                block
                color="primary"
                variant="flat"
                rounded="lg"
                prepend-icon="mdi-file-document-plus-outline"
                @click="submitTutorial"
            >
                投稿教程
            </v-btn>
        </v-card>

        <v-snackbar v-model="snackbar.show" :color="snackbar.color" location="top right">
            {{ snackbar.message }}
            <template #actions>
                <v-btn variant="text" @click="goLogin">去登录</v-btn>
            </template>
        </v-snackbar>
    </aside>
</template>

<style scoped>
.community-sidebar-avatar {
    background: rgb(var(--v-theme-surface-container-high));
}
</style>
