import { computed, onMounted, ref } from 'vue'
import {
    getProfileFollowingCommunities,
    getProfileFollowingUsers,
    getProfileHeader,
    getProfileLikes,
} from '@/api/profile'
import { useProfileBackground } from '@/composables/profile/useProfileBackground'
import type {
    ProfileDetailDialogType,
    ProfileFollowingCommunityViewModel,
    ProfileFollowingUserViewModel,
    ProfileHeaderViewModel,
    ProfileLikeItemViewModel,
} from '@/types/profile'

export function useProfileCenter() {
    const background = useProfileBackground()
    const profile = ref<ProfileHeaderViewModel | null>(null)
    const loading = ref(false)
    const loaded = ref(false)
    const error = ref<string | null>(null)

    const activeDialog = ref<ProfileDetailDialogType | null>(null)
    const likes = ref<ProfileLikeItemViewModel[]>([])
    const followingUsers = ref<ProfileFollowingUserViewModel[]>([])
    const followingCommunities = ref<ProfileFollowingCommunityViewModel[]>([])
    const dialogLoading = ref(false)
    const dialogError = ref<string | null>(null)

    const dialogTitle = computed(() => {
        if (activeDialog.value === 'likes') return '最近点赞的教程'
        if (activeDialog.value === 'followingUsers') return '关注用户'
        if (activeDialog.value === 'followingCommunities') return '关注社区'
        return ''
    })

    async function refreshProfile(): Promise<void> {
        loading.value = true
        error.value = null
        try {
            profile.value = await getProfileHeader()
            loaded.value = true
        } catch {
            error.value = '个人中心加载失败，请稍后重试'
        } finally {
            loading.value = false
        }
    }

    async function loadOnce(): Promise<void> {
        if (loaded.value || loading.value) return
        await refreshProfile()
    }

    async function uploadLocalCover(file: File): Promise<void> {
        if (!profile.value) {
            background.backgroundError.value = '背景图上传失败'
            return
        }
        const updated = await background.uploadBackground(profile.value.id, file)
        if (updated) {
            profile.value = updated
            loaded.value = true
        }
    }

    async function resetLocalCover(): Promise<void> {
        const updated = await background.resetBackground()
        if (updated) {
            profile.value = updated
            loaded.value = true
        }
    }

    async function openLikes(): Promise<void> {
        activeDialog.value = 'likes'
        dialogLoading.value = true
        dialogError.value = null
        try {
            likes.value = (await getProfileLikes({ page: 1, size: 5 })).items
        } catch {
            dialogError.value = '点赞列表加载失败，请稍后重试'
        } finally {
            dialogLoading.value = false
        }
    }

    async function openFollowingUsers(): Promise<void> {
        activeDialog.value = 'followingUsers'
        dialogLoading.value = true
        dialogError.value = null
        try {
            followingUsers.value = (await getProfileFollowingUsers({ page: 1, size: 5 })).items
        } catch {
            dialogError.value = '关注用户加载失败，请稍后重试'
        } finally {
            dialogLoading.value = false
        }
    }

    async function openFollowingCommunities(): Promise<void> {
        activeDialog.value = 'followingCommunities'
        dialogLoading.value = true
        dialogError.value = null
        try {
            followingCommunities.value = (await getProfileFollowingCommunities({ page: 1, size: 5 })).items
        } catch {
            dialogError.value = '关注社区加载失败，请稍后重试'
        } finally {
            dialogLoading.value = false
        }
    }

    function closeDialog(): void {
        activeDialog.value = null
        dialogError.value = null
    }

    onMounted(() => {
        void loadOnce()
    })

    return {
        profile,
        loading,
        loaded,
        error,
        loadOnce,
        refreshProfile,
        localCoverUrl: computed(() => profile.value?.profileBackgroundUrl ?? null),
        coverError: background.backgroundError,
        uploadLocalCover,
        resetLocalCover,
        activeDialog,
        likes,
        followingUsers,
        followingCommunities,
        dialogTitle,
        dialogLoading,
        dialogError,
        openLikes,
        openFollowingUsers,
        openFollowingCommunities,
        closeDialog,
    }
}
