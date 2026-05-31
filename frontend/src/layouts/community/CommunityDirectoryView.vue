<script setup lang="ts">
import { computed } from 'vue'
import CommunityCreateDialog from '@/components/community/CommunityCreateDialog.vue'
import CommunityDirectoryEmptyState from '@/components/community/CommunityDirectoryEmptyState.vue'
import CommunityDirectoryGrid from '@/components/community/CommunityDirectoryGrid.vue'
import CommunityDirectoryHero from '@/components/community/CommunityDirectoryHero.vue'
import CommunityViewTabs from '@/components/community/CommunityViewTabs.vue'
import { useCommunityDirectory } from '@/composables/community/useCommunityDirectory'
import { useCreateCommunity } from '@/composables/community/useCreateCommunity'
import '@/styles/community.scss'

const {
    activeView,
    viewTabs,
    overview,
    communities,
    currentPage,
    pageCount,
    isLoading,
    errorMessage,
    followedViewAuthRequired,
    changeView,
    reload,
} = useCommunityDirectory()

const {
    createDialogOpen,
    isCreating,
    form,
    fieldErrors,
    notification,
    openCreateDialog,
    closeCreateDialog,
    normalizeFormSlug,
    updateFormField,
    submitCreateCommunity,
    goLogin,
} = useCreateCommunity()

const showEmptyState = computed(() => !isLoading.value && communities.value.length === 0)
</script>

<template>
    <v-container fluid class="community-page community-directory-page">
        <div class="community-directory-shell">
            <CommunityDirectoryHero :overview="overview" />

            <CommunityViewTabs
                :model-value="activeView"
                :tabs="viewTabs"
                @update:model-value="changeView"
                @create="openCreateDialog"
            />

            <v-alert v-if="errorMessage" type="error" variant="tonal" class="mb-4">
                <div class="d-flex align-center justify-space-between ga-4">
                    <span>{{ errorMessage }}</span>
                    <v-btn color="error" variant="text" @click="reload">重试</v-btn>
                </div>
            </v-alert>

            <v-skeleton-loader v-if="isLoading" type="card, card, card" />

            <CommunityDirectoryEmptyState
                v-else-if="showEmptyState"
                :view="activeView"
                :auth-required="followedViewAuthRequired"
                @login="goLogin"
            />

            <template v-else>
                <CommunityDirectoryGrid :communities="communities" />

                <div v-if="pageCount > 1" class="community-pagination">
                    <v-pagination
                        v-model="currentPage"
                        :length="pageCount"
                        :total-visible="7"
                        rounded="circle"
                    />
                </div>
            </template>
        </div>

        <CommunityCreateDialog
            v-model="createDialogOpen"
            :form="form"
            :field-errors="fieldErrors"
            :loading="isCreating"
            @cancel="closeCreateDialog"
            @update:field="updateFormField"
            @normalize-slug="normalizeFormSlug"
            @submit="submitCreateCommunity"
        />

        <v-snackbar v-model="notification.show" :color="notification.color" location="top right">
            {{ notification.message }}
            <template #actions>
                <v-btn v-if="notification.message.includes('登录')" variant="text" @click="goLogin">
                    去登录
                </v-btn>
            </template>
        </v-snackbar>
    </v-container>
</template>
