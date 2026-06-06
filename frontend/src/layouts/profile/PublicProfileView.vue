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
        <template v-if="publicProfile.loading.value || !publicProfile.profile.value">
            <div class="profile-cover-skeleton" />
            <div class="profile-content">
                <v-card class="profile-summary-card pa-6" variant="flat">
                    <div class="profile-summary-loading">
                        <div class="profile-summary-loading__avatar" />
                        <div class="profile-summary-loading__copy">
                            <div class="profile-summary-loading__line profile-summary-loading__line--title" />
                            <div class="profile-summary-loading__line profile-summary-loading__line--meta" />
                            <div class="profile-summary-loading__line profile-summary-loading__line--body" />
                        </div>
                    </div>
                </v-card>
                <v-card v-if="!publicProfile.loading.value" class="profile-empty-state pa-10 mt-6" variant="flat">
                    <v-icon icon="mdi-account-outline" size="42" />
                    <p>暂时没有可展示的主页内容</p>
                    <v-btn variant="tonal" color="primary" class="mt-4" @click="publicProfile.loadPublicProfile">刷新</v-btn>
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
