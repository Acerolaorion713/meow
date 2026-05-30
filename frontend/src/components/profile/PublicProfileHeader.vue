<script setup lang="ts">
import type { PublicProfileHeaderViewModel } from '@/types/profile'

defineProps<{
    profile: PublicProfileHeaderViewModel
    followLoading: boolean
}>()

const emit = defineEmits<{
    toggleFollow: []
}>()
</script>

<template>
    <div class="profile-cover public-profile-cover" />

    <div class="profile-content">
        <v-card class="profile-summary-card pa-5 pa-sm-7" variant="flat">
            <div class="profile-summary">
                <div class="profile-avatar-wrap">
                    <v-avatar size="144" class="profile-avatar">
                        <v-img :src="profile.avatarUrl || undefined" />
                    </v-avatar>
                </div>

                <div class="profile-info">
                    <div class="profile-title-row">
                        <div>
                            <div class="profile-name-line">
                                <h1 class="meow-heading profile-name">{{ profile.displayName }}</h1>
                                <v-chip color="primary" size="small" variant="tonal">{{ profile.levelText }}</v-chip>
                            </div>
                            <div class="profile-username">@{{ profile.username }}</div>
                        </div>
                        <v-btn
                            v-if="!profile.self"
                            :color="profile.followed ? 'on-surface' : 'primary'"
                            :variant="profile.followed ? 'tonal' : 'flat'"
                            :loading="followLoading"
                            @click="emit('toggleFollow')"
                        >
                            {{ profile.followed ? '已关注' : '关注' }}
                        </v-btn>
                    </div>

                    <div class="profile-readonly-line">注册于 {{ profile.joinedText }}</div>

                    <div class="profile-stats">
                        <div class="profile-stat">
                            <strong>{{ profile.stats.publishedTutorials }}</strong>
                            <span>发布教程</span>
                        </div>
                        <div class="profile-stat">
                            <strong>{{ profile.stats.followers }}</strong>
                            <span>粉丝</span>
                        </div>
                        <div class="profile-stat">
                            <strong>{{ profile.stats.followingUsers }}</strong>
                            <span>关注用户</span>
                        </div>
                        <div class="profile-stat">
                            <strong>{{ profile.stats.followingCommunities }}</strong>
                            <span>关注社区</span>
                        </div>
                    </div>
                </div>
            </div>
        </v-card>
    </div>
</template>
