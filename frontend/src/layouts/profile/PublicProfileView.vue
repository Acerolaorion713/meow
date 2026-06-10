<script setup lang="ts">
import { computed, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PublicProfileHeader from '@/components/profile/PublicProfileHeader.vue'
import PublicTutorialGrid from '@/components/profile/PublicTutorialGrid.vue'
import { usePublicProfile } from '@/composables/profile'
import '@/styles/profile.scss'

const route = useRoute()
const router = useRouter()
const userId = computed(() => String(route.params.userId ?? ''))
const publicProfile = usePublicProfile(userId)
const notification = reactive({
    show: false,
    color: 'success',
    message: '',
})
const banDialog = reactive({
    show: false,
    reason: '',
})
const unbanDialog = reactive({
    show: false,
})

function openTutorial(id: number): void {
    void router.push(`/canvas/${String(id)}`)
}

function updateTutorialPage(nextPage: number): void {
    void publicProfile.loadTutorials(nextPage)
}

async function confirmBan(): Promise<void> {
    try {
        await publicProfile.banUser(banDialog.reason)
        notification.color = 'success'
        notification.message = '用户已封禁'
        notification.show = true
        banDialog.show = false
        banDialog.reason = ''
    } catch {
        notification.color = 'error'
        notification.message = publicProfile.error.value ?? '封禁用户失败，请稍后重试'
        notification.show = true
    }
}

async function confirmUnban(): Promise<void> {
    try {
        await publicProfile.unbanUser()
        notification.color = 'success'
        notification.message = '用户已解除封禁'
        notification.show = true
        unbanDialog.show = false
    } catch {
        notification.color = 'error'
        notification.message = publicProfile.error.value ?? '解除封禁失败，请稍后重试'
        notification.show = true
    }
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
                :admin-action-loading="publicProfile.adminActionLoading.value"
                :is-admin="publicProfile.isAdmin.value"
                @toggle-follow="publicProfile.toggleFollow"
                @ban="banDialog.show = true"
                @unban="unbanDialog.show = true"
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

        <v-dialog v-model="banDialog.show" max-width="520">
            <v-card class="profile-admin-dialog" variant="flat">
                <v-card-title>封禁用户</v-card-title>
                <v-card-text>
                    <p>封禁后，该用户将不能继续投稿、上传、提交审核、转码或发布评论。</p>
                    <p>该用户已发布且未下架的教程不会自动隐藏。</p>
                    <p>如需隐藏具体教程，请在审核中心单独下架教程。</p>
                    <v-textarea
                        v-model="banDialog.reason"
                        class="mt-4"
                        label="封禁原因（可选）"
                        variant="outlined"
                        rows="3"
                        auto-grow
                        hide-details
                    />
                </v-card-text>
                <v-card-actions>
                    <v-spacer />
                    <v-btn variant="text" :disabled="publicProfile.adminActionLoading.value" @click="banDialog.show = false">取消</v-btn>
                    <v-btn color="error" variant="flat" :loading="publicProfile.adminActionLoading.value" @click="confirmBan">确认封禁</v-btn>
                </v-card-actions>
            </v-card>
        </v-dialog>

        <v-dialog v-model="unbanDialog.show" max-width="460">
            <v-card class="profile-admin-dialog" variant="flat">
                <v-card-title>解除封禁</v-card-title>
                <v-card-text>
                    <p>解封后，该用户将可以重新投稿、上传、提交审核、转码和发布评论。</p>
                </v-card-text>
                <v-card-actions>
                    <v-spacer />
                    <v-btn variant="text" :disabled="publicProfile.adminActionLoading.value" @click="unbanDialog.show = false">取消</v-btn>
                    <v-btn color="error" variant="flat" :loading="publicProfile.adminActionLoading.value" @click="confirmUnban">确认解封</v-btn>
                </v-card-actions>
            </v-card>
        </v-dialog>

        <v-snackbar v-model="notification.show" :color="notification.color" location="top right">
            {{ notification.message }}
        </v-snackbar>
    </v-container>
</template>
