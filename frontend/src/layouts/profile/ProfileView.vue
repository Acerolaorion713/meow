<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ProfileLearningTab from '@/components/profile/ProfileLearningTab.vue'
import ProfileDetailDialog from '@/components/profile/ProfileDetailDialog.vue'
import ProfileHeader from '@/components/profile/ProfileHeader.vue'
import ProfileNotesTab from '@/components/profile/ProfileNotesTab.vue'
import ProfileSavesTab from '@/components/profile/ProfileSavesTab.vue'
import ProfileSettingsTab from '@/components/profile/ProfileSettingsTab.vue'
import ProfileSubmissionsTab from '@/components/profile/ProfileSubmissionsTab.vue'
import ProfileTabs from '@/components/profile/ProfileTabs.vue'
import { useProfileCenter } from '@/composables/profile'
import { useProfileLearning } from '@/composables/profile'
import { useProfileTabs } from '@/composables/profile'
import type { ProfileDetailDialogType, ProfileTab } from '@/types/profile'
import '@/styles/profile.scss'

const router = useRouter()
const route = useRoute()
const activeTab = ref<ProfileTab>('learning')

const profileTabs: ProfileTab[] = ['learning', 'saves', 'notes', 'submissions', 'settings']

const center = useProfileCenter()
const learning = useProfileLearning(center.refreshProfile)
const tabs = useProfileTabs(center.refreshProfile)

watch(
    () => center.profile.value?.avatarUrl,
    (avatarUrl) => {
        if (typeof avatarUrl !== 'undefined') {
            tabs.resetAvatarDraft(avatarUrl)
        }
    },
    { immediate: true },
)

function openTutorial(id: number): void {
    void router.push(`/canvas/${String(id)}`)
}

function openUser(id: number): void {
    void router.push(`/users/${String(id)}`)
    center.closeDialog()
}

function openCommunity(id: number): void {
    void router.push(`/community/${String(id)}`)
    center.closeDialog()
}

function openDetail(type: ProfileDetailDialogType): void {
    if (type === 'likes') void center.openLikes()
    if (type === 'followingUsers') void center.openFollowingUsers()
    if (type === 'followingCommunities') void center.openFollowingCommunities()
}

function handleLearningManaging(value: boolean): void {
    learning.managing.value = value
    if (!value) learning.clearSelection()
}

function updateLearningPage(nextPage: number): void {
    void learning.loadLearning(nextPage)
}

function updateSavesPage(nextPage: number): void {
    void tabs.loadSaves(nextPage)
}

function updateNotesPage(nextPage: number): void {
    void tabs.loadNotes(nextPage)
}

function updateNotesKeyword(keyword: string): void {
    tabs.notesKeyword.value = keyword
    void tabs.loadNotes(1)
}

function handleNotesManaging(value: boolean): void {
    tabs.setNotesManaging(value)
}

function updateSubmissionsPage(nextPage: number): void {
    void tabs.loadSubmissions(nextPage)
}

function updateDetailPage(nextPage: number): void {
    if (center.activeDialog.value === 'likes') void center.loadLikes(nextPage)
    if (center.activeDialog.value === 'followingUsers') void center.loadFollowingUsers(nextPage)
    if (center.activeDialog.value === 'followingCommunities') void center.loadFollowingCommunities(nextPage)
}

function handleAvatarUpload(file: File): void {
    if (!center.profile.value) return
    void tabs.uploadAvatar(center.profile.value.id, file)
}

function resolveProfileTab(value: unknown): ProfileTab {
    return typeof value === 'string' && profileTabs.includes(value as ProfileTab) ? (value as ProfileTab) : 'learning'
}

watch(
    () => route.query.tab,
    (tab) => {
        const nextTab = resolveProfileTab(tab)
        if (activeTab.value !== nextTab) {
            activeTab.value = nextTab
        }
    },
    { immediate: true },
)

watch(
    activeTab,
    (tab) => {
        if (tab === 'learning') void (learning.page.value === 1 ? learning.loadOnce() : learning.loadLearning(1))
        if (tab === 'saves') void (tabs.savesPage.value === 1 ? tabs.loadSavesOnce() : tabs.loadSaves(1))
        if (tab === 'notes') void (tabs.notesPage.value === 1 ? tabs.loadNotesOnce() : tabs.loadNotes(1))
        if (tab === 'submissions') void (tabs.submissionsPage.value === 1 ? tabs.loadSubmissionsOnce() : tabs.loadSubmissions(1))

        if (route.query.tab === tab) return
        void router.replace({
            path: route.path,
            query: {
                ...route.query,
                tab,
            },
            hash: route.hash,
        })
    },
    { immediate: true },
)
</script>

<template>
    <v-container fluid class="profile-page pa-0">
        <template v-if="!center.profile.value">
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
                <div v-if="center.loading.value" class="profile-panel-loading mt-6">
                    <v-progress-linear
                        color="primary"
                        bg-color="surface-container"
                        height="6"
                        indeterminate
                        rounded
                        class="profile-panel-loading__bar"
                    />
                    <div v-for="index in 3" :key="index" class="profile-panel-loading__row" />
                </div>
                <v-card v-else class="profile-empty-state pa-10 mt-6" variant="flat">
                    <v-icon icon="mdi-account-circle-outline" size="42" />
                    <p>暂时没有可展示的个人内容</p>
                    <v-btn variant="tonal" color="primary" class="mt-4" @click="center.refreshProfile">刷新</v-btn>
                </v-card>
            </div>
        </template>

        <template v-else>
            <ProfileHeader
                :profile="center.profile.value"
                :local-cover-url="center.localCoverUrl.value"
                :cover-error="center.coverError.value"
                @edit-profile="activeTab = 'settings'"
                @upload-cover="center.uploadLocalCover"
                @reset-cover="center.resetLocalCover"
                @update-tab="activeTab = $event"
                @open-stat-detail="openDetail"
            />

            <div class="profile-content">
                <ProfileTabs v-model:active-tab="activeTab" />

                <v-window v-model="activeTab" class="profile-window">
                    <v-window-item value="learning">
                        <ProfileLearningTab
                            :items="learning.items.value"
                            :loading="learning.loading.value"
                            :error="learning.error.value"
                            :managing="learning.managing.value"
                            :selected-ids="learning.selectedTutorialIds.value"
                            :all-selected="learning.allSelected.value"
                            :page="learning.page.value"
                            :total="learning.total.value"
                            :size="learning.size.value"
                            :has-next="learning.hasNext.value"
                            @open-tutorial="openTutorial"
                            @reload="learning.loadLearning"
                            @update-managing="handleLearningManaging"
                            @toggle-select="learning.toggleSelect"
                            @toggle-select-all="learning.toggleSelectAll"
                            @delete-one="learning.deleteOne"
                            @batch-delete="learning.batchDelete"
                            @clear-all="learning.clearAll"
                            @update-page="updateLearningPage"
                        />
                    </v-window-item>

                    <v-window-item value="saves">
                        <ProfileSavesTab
                            :saves="tabs.saves.value"
                            :loading="tabs.savesLoading.value"
                            :error="tabs.savesError.value"
                            :page="tabs.savesPage.value"
                            :total="tabs.savesTotal.value"
                            :size="tabs.savesSize.value"
                            :has-next="tabs.savesHasNext.value"
                            @open-tutorial="openTutorial"
                            @reload="tabs.loadSaves"
                            @unsave="tabs.unsave"
                            @update-page="updateSavesPage"
                        />
                    </v-window-item>

                    <v-window-item value="notes">
                        <ProfileNotesTab
                            :notes="tabs.notes.value"
                            :loading="tabs.notesLoading.value"
                            :error="tabs.notesError.value"
                            :page="tabs.notesPage.value"
                            :total="tabs.notesTotal.value"
                            :size="tabs.notesSize.value"
                            :has-next="tabs.notesHasNext.value"
                            :keyword="tabs.notesKeyword.value"
                            :managing="tabs.notesManaging.value"
                            :selected-ids="tabs.selectedNoteTutorialIds.value"
                            :all-selected="tabs.allNotesSelected.value"
                            @open-tutorial="openTutorial"
                            @reload="tabs.loadNotes"
                            @update-page="updateNotesPage"
                            @update-keyword="updateNotesKeyword"
                            @update-managing="handleNotesManaging"
                            @toggle-select="tabs.toggleNoteSelection"
                            @toggle-select-all="tabs.toggleSelectAllNotes"
                            @delete-one="tabs.removeNote"
                            @batch-delete="tabs.batchRemoveNotes"
                            @clear-all="tabs.clearAllNotes"
                        />
                    </v-window-item>

                    <v-window-item value="submissions">
                        <ProfileSubmissionsTab
                            :submissions="tabs.submissions.value"
                            :loading="tabs.submissionsLoading.value"
                            :error="tabs.submissionsError.value"
                            :page="tabs.submissionsPage.value"
                            :total="tabs.submissionsTotal.value"
                            :size="tabs.submissionsSize.value"
                            :has-next="tabs.submissionsHasNext.value"
                            @reload="tabs.loadSubmissions"
                            @update-page="updateSubmissionsPage"
                        />
                    </v-window-item>

                    <v-window-item value="settings">
                        <ProfileSettingsTab
                            :profile="center.profile.value"
                            :loading="tabs.settingsLoading.value"
                            :error="tabs.settingsError.value"
                            :success="tabs.settingsSuccess.value"
                            :avatar-url-draft="tabs.avatarUrlDraft.value"
                            @save-profile="tabs.saveProfile"
                            @upload-avatar="handleAvatarUpload"
                            @clear-avatar="tabs.clearAvatar"
                            @change-password="tabs.changePassword"
                            @deactivate="tabs.deactivate"
                        />
                    </v-window-item>
                </v-window>
            </div>
        </template>

        <ProfileDetailDialog
            :active-dialog="center.activeDialog.value"
            :likes="center.likes.value"
            :likes-page="center.likesPage.value"
            :likes-total="center.likesTotal.value"
            :likes-size="center.likesSize.value"
            :following-users="center.followingUsers.value"
            :following-users-page="center.followingUsersPage.value"
            :following-users-total="center.followingUsersTotal.value"
            :following-users-size="center.followingUsersSize.value"
            :following-communities="center.followingCommunities.value"
            :following-communities-page="center.followingCommunitiesPage.value"
            :following-communities-total="center.followingCommunitiesTotal.value"
            :following-communities-size="center.followingCommunitiesSize.value"
            :loading="center.dialogLoading.value"
            :error="center.dialogError.value"
            @close="center.closeDialog"
            @open-tutorial="openTutorial"
            @open-user="openUser"
            @open-community="openCommunity"
            @update-page="updateDetailPage"
        />
    </v-container>
</template>
