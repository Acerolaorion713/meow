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

const DETAIL_PAGE_SIZE = 5

export function useProfileCenter() {
    const background = useProfileBackground()
    const profile = ref<ProfileHeaderViewModel | null>(null)
    const loading = ref(false)
    const loaded = ref(false)
    const error = ref<string | null>(null)

    const activeDialog = ref<ProfileDetailDialogType | null>(null)
    const likes = ref<ProfileLikeItemViewModel[]>([])
    const likesPage = ref(1)
    const likesSize = ref(DETAIL_PAGE_SIZE)
    const likesTotal = ref(0)
    const followingUsers = ref<ProfileFollowingUserViewModel[]>([])
    const followingUsersPage = ref(1)
    const followingUsersSize = ref(DETAIL_PAGE_SIZE)
    const followingUsersTotal = ref(0)
    const followingCommunities = ref<ProfileFollowingCommunityViewModel[]>([])
    const followingCommunitiesPage = ref(1)
    const followingCommunitiesSize = ref(DETAIL_PAGE_SIZE)
    const followingCommunitiesTotal = ref(0)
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

    async function loadLikes(nextPage = likesPage.value): Promise<void> {
        dialogLoading.value = true
        dialogError.value = null
        try {
            const result = await getProfileLikes({ page: nextPage, size: likesSize.value })
            likes.value = result.items
            likesPage.value = result.page
            likesSize.value = result.size
            likesTotal.value = result.total
        } catch {
            dialogError.value = '点赞列表加载失败，请稍后重试'
        } finally {
            dialogLoading.value = false
        }
    }

    async function openLikes(): Promise<void> {
        activeDialog.value = 'likes'
        await loadLikes(1)
    }

    async function loadFollowingUsers(nextPage = followingUsersPage.value): Promise<void> {
        dialogLoading.value = true
        dialogError.value = null
        try {
            const result = await getProfileFollowingUsers({ page: nextPage, size: followingUsersSize.value })
            followingUsers.value = result.items
            followingUsersPage.value = result.page
            followingUsersSize.value = result.size
            followingUsersTotal.value = result.total
        } catch {
            dialogError.value = '关注用户加载失败，请稍后重试'
        } finally {
            dialogLoading.value = false
        }
    }

    async function openFollowingUsers(): Promise<void> {
        activeDialog.value = 'followingUsers'
        await loadFollowingUsers(1)
    }

    async function loadFollowingCommunities(nextPage = followingCommunitiesPage.value): Promise<void> {
        dialogLoading.value = true
        dialogError.value = null
        try {
            const result = await getProfileFollowingCommunities({ page: nextPage, size: followingCommunitiesSize.value })
            followingCommunities.value = result.items
            followingCommunitiesPage.value = result.page
            followingCommunitiesSize.value = result.size
            followingCommunitiesTotal.value = result.total
        } catch {
            dialogError.value = '关注社区加载失败，请稍后重试'
        } finally {
            dialogLoading.value = false
        }
    }

    async function openFollowingCommunities(): Promise<void> {
        activeDialog.value = 'followingCommunities'
        await loadFollowingCommunities(1)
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
        likesPage,
        likesSize,
        likesTotal,
        followingUsers,
        followingUsersPage,
        followingUsersSize,
        followingUsersTotal,
        followingCommunities,
        followingCommunitiesPage,
        followingCommunitiesSize,
        followingCommunitiesTotal,
        dialogTitle,
        dialogLoading,
        dialogError,
        loadLikes,
        openLikes,
        loadFollowingUsers,
        openFollowingUsers,
        loadFollowingCommunities,
        openFollowingCommunities,
        closeDialog,
    }
}
