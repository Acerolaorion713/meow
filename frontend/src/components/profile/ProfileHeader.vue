<script setup lang="ts">
import type { ProfileUserDTO } from '@/types/profile'

defineProps<{
    user: ProfileUserDTO
}>()

const emit = defineEmits<{
    edit: []
}>()
</script>

<template>
    <div class="profile-cover">
        <v-img :src="user.cover?.url" cover class="profile-cover-img" />
        <v-btn icon="mdi-camera-outline" color="white" variant="tonal" class="profile-cover-action" />
    </div>

    <div class="profile-content">
        <v-card class="profile-summary-card pa-5 pa-sm-7" variant="flat">
            <div class="profile-summary">
                <div class="profile-avatar-wrap">
                    <v-avatar size="144" class="profile-avatar">
                        <v-img :src="user.avatar?.url" />
                    </v-avatar>
                    <v-btn icon="mdi-camera-outline" color="primary" class="profile-avatar-action" size="small" />
                </div>

                <div class="profile-info">
                    <div class="profile-title-row">
                        <div>
                            <h1 class="meow-heading profile-name">{{ user.displayName }}</h1>
                            <div class="profile-username">{{ user.username }}</div>
                        </div>
                        <v-btn color="on-surface" variant="flat" @click="emit('edit')">
                            &#32534;&#36753;&#36164;&#26009;
                        </v-btn>
                    </div>

                    <p class="profile-bio">{{ user.bio }}</p>

                    <div class="profile-stats">
                        <div class="profile-stat">
                            <strong>{{ user.stats.tutorials }}</strong>
                            <span>&#25945;&#31243;</span>
                        </div>
                        <div class="profile-stat">
                            <strong>{{ user.stats.stepsDone }}</strong>
                            <span>&#24050;&#23398;&#27493;&#39588;</span>
                        </div>
                        <div class="profile-stat">
                            <strong>{{ user.stats.notes }}</strong>
                            <span>&#31508;&#35760;</span>
                        </div>
                        <div class="profile-stat">
                            <strong>{{ user.stats.favorites }}</strong>
                            <span>&#25910;&#34255;</span>
                        </div>
                        <div class="profile-stat is-primary">
                            <strong>{{ user.stats.submissions }}</strong>
                            <span>&#25237;&#31295;</span>
                        </div>
                    </div>
                </div>
            </div>
        </v-card>
    </div>
</template>
