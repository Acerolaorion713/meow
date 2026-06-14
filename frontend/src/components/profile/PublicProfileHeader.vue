<script setup lang="ts">
import type { PublicProfileHeaderViewModel } from '@/types/profile'

defineProps<{
    profile: PublicProfileHeaderViewModel
    followLoading: boolean
    adminActionLoading?: boolean
    isAdmin?: boolean
}>()

const emit = defineEmits<{
    toggleFollow: []
    ban: []
    unban: []
}>()
</script>

<template>
    <div class="profile-cover public-profile-cover">
        <v-img v-if="profile.profileBackgroundUrl" :src="profile.profileBackgroundUrl" cover class="profile-cover-img" />
    </div>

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
                        <div class="public-profile-actions">
                            <v-btn
                                v-if="!profile.self"
                                :color="profile.followed ? 'on-surface' : 'primary'"
                                :variant="profile.followed ? 'tonal' : 'flat'"
                                :loading="followLoading"
                                @click="emit('toggleFollow')"
                            >
                                {{ profile.followed ? '已关注' : '关注' }}
                            </v-btn>
                            <v-btn
                                v-if="isAdmin && !profile.self && (profile.adminState?.canBan ?? !profile.adminState)"
                                class="public-profile-admin-action"
                                color="error"
                                variant="tonal"
                                :loading="adminActionLoading"
                                @click="emit('ban')"
                            >
                                封禁用户
                            </v-btn>
                            <v-btn
                                v-if="isAdmin && !profile.self && profile.adminState?.canUnban"
                                class="public-profile-admin-action"
                                color="error"
                                variant="tonal"
                                :loading="adminActionLoading"
                                @click="emit('unban')"
                            >
                                解除封禁
                            </v-btn>
                        </div>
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
