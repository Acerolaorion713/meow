<script setup lang="ts">
import { useRouter } from 'vue-router'
import ProfileFavoritesTab from '@/components/profile/ProfileFavoritesTab.vue'
import ProfileHeader from '@/components/profile/ProfileHeader.vue'
import ProfileLearningTab from '@/components/profile/ProfileLearningTab.vue'
import ProfileNotesTab from '@/components/profile/ProfileNotesTab.vue'
import ProfileSettingsTab from '@/components/profile/ProfileSettingsTab.vue'
import ProfileSubmissionsTab from '@/components/profile/ProfileSubmissionsTab.vue'
import ProfileTabs from '@/components/profile/ProfileTabs.vue'
import { useProfileCenter } from '@/composables/useProfileCenter'
import '@/styles/profile.scss'

const router = useRouter()

const {
    activeTab,
    isLoading,
    errorMessage,
    user,
    learning,
    notes,
    favorites,
    submissions,
    settings,
    loadProfile,
} = useProfileCenter()

function openTutorial(id: string | number): void {
    void router.push(`/canvas/${String(id)}`)
}
</script>

<template>
    <v-container fluid class="profile-page pa-0">
        <v-alert v-if="errorMessage" type="error" variant="tonal" class="ma-6">
            <div class="d-flex align-center justify-space-between ga-4">
                <span>{{ errorMessage }}</span>
                <v-btn variant="text" color="error" @click="loadProfile">&#37325;&#35797;</v-btn>
            </div>
        </v-alert>

        <template v-if="isLoading || !user">
            <div class="profile-cover-skeleton" />
            <div class="profile-content">
                <v-card class="profile-summary-card pa-6" variant="flat">
                    <v-skeleton-loader type="avatar, heading, paragraph, actions" />
                </v-card>
                <v-skeleton-loader class="mt-6" type="table" />
            </div>
        </template>

        <template v-else>
            <ProfileHeader :user="user" @edit="activeTab = 'settings'" />

            <div class="profile-content">
                <ProfileTabs v-model:active-tab="activeTab" />

                <v-window v-model="activeTab" class="profile-window">
                    <v-window-item value="learning">
                        <ProfileLearningTab :learning="learning" @open-tutorial="openTutorial" />
                    </v-window-item>

                    <v-window-item value="notes">
                        <ProfileNotesTab :notes="notes" @open-tutorial="openTutorial" />
                    </v-window-item>

                    <v-window-item value="favorites">
                        <ProfileFavoritesTab :favorites="favorites" @open-tutorial="openTutorial" />
                    </v-window-item>

                    <v-window-item value="submissions">
                        <ProfileSubmissionsTab :submissions="submissions" @open-tutorial="openTutorial" />
                    </v-window-item>

                    <v-window-item value="settings">
                        <ProfileSettingsTab :user="user" :settings="settings" />
                    </v-window-item>
                </v-window>
            </div>
        </template>
    </v-container>
</template>
