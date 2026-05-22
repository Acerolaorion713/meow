<script setup lang="ts">
import { useRouter } from 'vue-router'
import { useProfileCenter, type ProfileTab } from '@/composables/useProfileCenter'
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

const tabs: Array<{ value: ProfileTab; title: string; icon: string }> = [
    { value: 'learning', title: 'My Learning', icon: 'mdi-book-open-page-variant-outline' },
    { value: 'notes', title: 'My Notes', icon: 'mdi-note-text-outline' },
    { value: 'favorites', title: 'My Favorites', icon: 'mdi-heart-outline' },
    { value: 'submissions', title: 'My Submissions', icon: 'mdi-cloud-upload-outline' },
    { value: 'settings', title: 'Account Settings', icon: 'mdi-cog-outline' },
]

function openTutorial(id: number): void {
    void router.push(`/canvas/${String(id)}`)
}

function progressPercent(currentStep: number, totalSteps: number): number {
    if (totalSteps <= 0) return 0
    return Math.round((currentStep / totalSteps) * 100)
}
</script>

<template>
    <v-container fluid class="profile-page pa-0">
        <v-alert v-if="errorMessage" type="error" variant="tonal" class="ma-6">
            <div class="d-flex align-center justify-space-between ga-4">
                <span>{{ errorMessage }}</span>
                <v-btn variant="text" color="error" @click="loadProfile">Retry</v-btn>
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
                                <v-btn color="on-surface" variant="flat" @click="activeTab = 'settings'">
                                    Edit Profile
                                </v-btn>
                            </div>

                            <p class="profile-bio">{{ user.bio }}</p>

                            <div class="profile-stats">
                                <div class="profile-stat">
                                    <strong>{{ user.stats.tutorials }}</strong>
                                    <span>Tutorials</span>
                                </div>
                                <div class="profile-stat">
                                    <strong>{{ user.stats.stepsDone }}</strong>
                                    <span>Steps Done</span>
                                </div>
                                <div class="profile-stat">
                                    <strong>{{ user.stats.notes }}</strong>
                                    <span>Notes</span>
                                </div>
                                <div class="profile-stat">
                                    <strong>{{ user.stats.favorites }}</strong>
                                    <span>Favorites</span>
                                </div>
                                <div class="profile-stat is-primary">
                                    <strong>{{ user.stats.submissions }}</strong>
                                    <span>Submissions</span>
                                </div>
                            </div>
                        </div>
                    </div>
                </v-card>

                <v-tabs v-model="activeTab" class="profile-tabs" color="primary" show-arrows>
                    <v-tab v-for="tab in tabs" :key="tab.value" :value="tab.value" class="profile-tab">
                        <v-icon start :icon="tab.icon" />
                        {{ tab.title }}
                    </v-tab>
                </v-tabs>

                <v-window v-model="activeTab" class="profile-window">
                    <v-window-item value="learning">
                        <div class="profile-list">
                            <v-card
                                v-for="item in learning"
                                :key="item.id"
                                class="learning-card pa-4 pa-sm-5"
                                variant="flat"
                                link
                                @click="openTutorial(item.tutorial.id)"
                            >
                                <v-img :src="item.tutorial.cover?.url" cover class="learning-cover">
                                    <v-chip class="ma-3" color="surface" size="small" variant="flat">
                                        {{ item.tutorial.category }}
                                    </v-chip>
                                </v-img>
                                <div class="learning-body">
                                    <div class="learning-heading">
                                        <h3>{{ item.tutorial.title }}</h3>
                                        <v-chip
                                            :color="item.status === 'COMPLETED' ? 'success' : 'primary'"
                                            variant="tonal"
                                            size="small"
                                            :prepend-icon="
                                                item.status === 'COMPLETED' ? 'mdi-check-circle-outline' : 'mdi-play-outline'
                                            "
                                        >
                                            {{ item.status === 'COMPLETED' ? 'Completed' : 'In Progress' }}
                                        </v-chip>
                                    </div>
                                    <div class="profile-meta">
                                        <span><v-icon icon="mdi-clock-outline" /> Last learning: {{ item.lastLearningTime }}</span>
                                        <span><v-icon icon="mdi-chart-bar" /> Step {{ item.currentStep }} of {{ item.totalSteps }}</span>
                                    </div>
                                    <div class="learning-progress">
                                        <div>
                                            <span>Overall Progress</span>
                                            <strong>{{ progressPercent(item.currentStep, item.totalSteps) }}%</strong>
                                        </div>
                                        <v-progress-linear
                                            :model-value="progressPercent(item.currentStep, item.totalSteps)"
                                            height="8"
                                            rounded
                                            :color="item.status === 'COMPLETED' ? 'success' : 'primary'"
                                        />
                                    </div>
                                    <v-btn color="primary" class="learning-action" append-icon="mdi-chevron-right">
                                        {{ item.status === 'COMPLETED' ? 'Review Tutorial' : 'Continue Learning' }}
                                    </v-btn>
                                </div>
                            </v-card>
                        </div>
                    </v-window-item>

                    <v-window-item value="notes">
                        <div class="notes-grid">
                            <v-card
                                v-for="note in notes"
                                :key="note.id"
                                class="note-card pa-5"
                                variant="flat"
                                link
                                @click="openTutorial(note.tutorial.id)"
                            >
                                <div class="note-time"><v-icon icon="mdi-clock-outline" />{{ note.updatedTime }}</div>
                                <h3><v-icon icon="mdi-book-open-outline" color="primary" />{{ note.tutorial.title }}</h3>
                                <div class="note-quote">{{ note.contentSnippet }}</div>
                                <div class="note-footer">
                                    <div class="tag-row">
                                        <v-chip v-for="tag in note.tags" :key="tag" size="x-small" prepend-icon="mdi-tag-outline">
                                            {{ tag }}
                                        </v-chip>
                                    </div>
                                    <v-btn variant="text" color="primary" size="small" append-icon="mdi-open-in-new">
                                        View Tutorial
                                    </v-btn>
                                </div>
                            </v-card>
                        </div>
                    </v-window-item>

                    <v-window-item value="favorites">
                        <div class="favorites-grid">
                            <v-card
                                v-for="favorite in favorites"
                                :key="favorite.id"
                                class="favorite-card"
                                variant="flat"
                                link
                                @click="openTutorial(favorite.tutorial.id)"
                            >
                                <v-img :src="favorite.tutorial.cover?.url" cover aspect-ratio="16/9">
                                    <div class="favorite-media-actions">
                                        <v-btn icon="mdi-heart" color="error" variant="tonal" size="small" />
                                    </div>
                                    <v-chip class="ma-3" size="small" color="black" prepend-icon="mdi-medal-outline">
                                        {{ favorite.difficulty }}
                                    </v-chip>
                                </v-img>
                                <div class="pa-4">
                                    <h3>{{ favorite.tutorial.title }}</h3>
                                    <div class="profile-meta mt-2">
                                        <span>{{ favorite.tutorial.author.nickname }}</span>
                                    </div>
                                    <div class="favorite-progress">
                                        <span>Favorited {{ favorite.favoriteTime }}</span>
                                        <strong>{{ favorite.progress }}% Done</strong>
                                    </div>
                                    <v-btn color="on-surface" variant="flat" block>
                                        {{ favorite.progress > 0 ? 'Continue' : 'Start Learning' }}
                                    </v-btn>
                                </div>
                            </v-card>
                        </div>
                    </v-window-item>

                    <v-window-item value="submissions">
                        <v-card class="submission-card" variant="flat">
                            <div class="submission-header">
                                <h3>Your Tutorials</h3>
                                <v-btn color="primary" variant="text" prepend-icon="mdi-plus">Create New</v-btn>
                            </div>
                            <v-list class="bg-transparent">
                                <v-list-item
                                    v-for="submission in submissions"
                                    :key="submission.id"
                                    class="submission-row"
                                    @click="openTutorial(submission.tutorialId)"
                                >
                                    <template #title>
                                        <div class="submission-title">
                                            {{ submission.title }}
                                            <v-chip
                                                size="x-small"
                                                :color="submission.status === 'PUBLISHED' ? 'success' : undefined"
                                                variant="tonal"
                                            >
                                                {{ submission.status === 'PUBLISHED' ? 'Published' : 'Draft' }}
                                            </v-chip>
                                        </div>
                                    </template>
                                    <template #subtitle>
                                        {{ submission.stepCount }} Steps · Last edited: {{ submission.lastEdited }}
                                    </template>
                                    <template #append>
                                        <div class="submission-actions">
                                            <v-btn variant="outlined" size="small">Preview</v-btn>
                                            <v-btn color="on-surface" variant="flat" size="small">Edit Content</v-btn>
                                        </div>
                                    </template>
                                </v-list-item>
                            </v-list>
                        </v-card>
                    </v-window-item>

                    <v-window-item value="settings">
                        <div class="settings-stack">
                            <v-card class="settings-card pa-5 pa-sm-7" variant="flat">
                                <h3><v-icon icon="mdi-account-outline" color="primary" /> Profile Information</h3>
                                <div class="settings-grid">
                                    <v-text-field label="Display Name" :model-value="user.displayName" />
                                    <v-text-field label="Username" :model-value="user.username" />
                                </div>
                                <v-textarea label="Bio" :model-value="user.bio" rows="3" />
                                <v-btn color="primary">Save Profile</v-btn>

                                <v-divider class="my-7" />

                                <h3><v-icon icon="mdi-key-outline" /> Change Password</h3>
                                <div class="password-fields">
                                    <v-text-field label="Current Password" type="password" />
                                    <v-text-field label="New Password" type="password" />
                                    <v-text-field label="Confirm New Password" type="password" />
                                </div>
                                <v-btn color="on-surface" variant="flat">Update Password</v-btn>
                            </v-card>

                            <v-card class="settings-card pa-5 pa-sm-7" variant="flat">
                                <h3><v-icon icon="mdi-bell-outline" color="primary" /> Learning Preferences</h3>
                                <div class="preference-row">
                                    <div>
                                        <strong>Learning Reminders</strong>
                                        <span>Get notified to continue your incomplete tutorials</span>
                                    </div>
                                    <v-switch :model-value="settings?.learningReminders" color="primary" hide-details />
                                </div>
                                <div class="preference-row">
                                    <div>
                                        <strong>Community Interactions</strong>
                                        <span>Email me when someone replies to my comments</span>
                                    </div>
                                    <v-switch :model-value="settings?.communityInteractions" color="primary" hide-details />
                                </div>
                            </v-card>

                            <v-card class="danger-card pa-5" variant="flat">
                                <h3>Danger Zone</h3>
                                <p>Once you delete your account, there is no going back. Please be certain.</p>
                                <v-btn color="error" variant="tonal" prepend-icon="mdi-delete-outline">
                                    Delete Account
                                </v-btn>
                            </v-card>
                        </div>
                    </v-window-item>
                </v-window>
            </div>
        </template>
    </v-container>
</template>
