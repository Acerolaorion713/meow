<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PublicProfileHeader from '@/components/profile/PublicProfileHeader.vue'
import PublicTutorialGrid from '@/components/profile/PublicTutorialGrid.vue'
import { usePublicProfile } from '@/composables/profile'
import '@/styles/profile.scss'

const route = useRoute()
const router = useRouter()
const userId = computed(() => String(route.params.userId ?? ''))
const publicProfile = usePublicProfile(userId)

function openTutorial(id: number): void {
    void router.push(`/canvas/${String(id)}`)
}

function updateTutorialPage(nextPage: number): void {
    void publicProfile.loadTutorials(nextPage)
}
</script>

<template>
    <v-container fluid class="profile-page pa-0">
        <v-alert v-if="publicProfile.error.value" type="error" variant="tonal" class="ma-6">
            <div class="d-flex align-center justify-space-between ga-4">
                <span>{{ publicProfile.error.value }}</span>
                <v-btn variant="text" color="error" @click="publicProfile.loadPublicProfile">重试</v-btn>
            </div>
        </v-alert>

        <template v-if="publicProfile.loading.value || !publicProfile.profile.value">
            <div class="profile-cover-skeleton" />
            <div class="profile-content">
                <v-card class="profile-summary-card pa-6" variant="flat">
                    <v-skeleton-loader type="avatar, heading, paragraph, actions" />
                </v-card>
            </div>
        </template>

        <template v-else>
            <PublicProfileHeader
                :profile="publicProfile.profile.value"
                :follow-loading="publicProfile.followLoading.value"
                @toggle-follow="publicProfile.toggleFollow"
            />

            <div class="profile-content">
                <PublicTutorialGrid
                    :tutorials="publicProfile.tutorials.value"
                    :total="publicProfile.total.value"
                    :loading="publicProfile.tutorialsLoading.value"
                    :page="publicProfile.page.value"
                    :page-count="publicProfile.pageCount.value"
                    @open-tutorial="openTutorial"
                    @update-page="updateTutorialPage"
                />
            </div>
        </template>
    </v-container>
</template>
