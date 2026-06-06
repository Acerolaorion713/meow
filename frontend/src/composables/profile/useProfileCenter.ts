import { computed, onMounted, ref } from 'vue'
import {
    getProfileFollowingCommunities,
    getProfileFollowingUsers,
    getProfileHeader,
    getProfileLikes,
} from '@/api/profile'
import type {
    ProfileDetailDialogType,
    ProfileFollowingCommunityViewModel,
    ProfileFollowingUserViewModel,
    ProfileHeaderViewModel,
    ProfileLikeItemViewModel,
} from '@/types/profile'

const LOCAL_COVER_KEY_PREFIX = 'meow.profile.localCover'

function localCoverKey(userId: number | string): string {
    return `${LOCAL_COVER_KEY_PREFIX}:${String(userId)}`
}

function readFileAsDataUrl(file: File): Promise<string> {
    return new Promise((resolve, reject) => {
        const reader = new FileReader()
        reader.addEventListener('load', () => {
            const result = reader.result
            resolve(typeof result === 'string' ? result : '')
        })
        reader.addEventListener('error', () => {
            reject(new Error('本地封面读取失败'))
        })
        reader.readAsDataURL(file)
    })
}

export function useProfileCenter() {
    const profile = ref<ProfileHeaderViewModel | null>(null)
    const loading = ref(false)
    const error = ref<string | null>(null)

    const localCoverUrl = ref<string | null>(null)
    const coverError = ref<string | null>(null)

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
            loadLocalCover(profile.value.id)
        } catch (caught) {
            error.value = caught instanceof Error ? caught.message : '个人中心加载失败'
        } finally {
            loading.value = false
        }
    }

    function loadLocalCover(userId?: number | string): void {
        if (!userId) {
            localCoverUrl.value = null
            return
        }
        localCoverUrl.value = localStorage.getItem(localCoverKey(userId))
    }

    async function uploadLocalCover(file: File): Promise<void> {
        if (!profile.value) {
            coverError.value = '本地封面保存失败'
            return
        }
        coverError.value = null
        try {
            const dataUrl = await readFileAsDataUrl(file)
            localStorage.setItem(localCoverKey(profile.value.id), dataUrl)
            localCoverUrl.value = dataUrl
        } catch (caught) {
            coverError.value = caught instanceof Error ? caught.message : '本地封面保存失败'
        }
    }

    function resetLocalCover(): void {
        if (profile.value) {
            localStorage.removeItem(localCoverKey(profile.value.id))
        }
        localCoverUrl.value = null
    }

    async function openLikes(): Promise<void> {
        activeDialog.value = 'likes'
        dialogLoading.value = true
        dialogError.value = null
        try {
            likes.value = (await getProfileLikes({ page: 1, size: 5 })).items
        } catch (caught) {
            dialogError.value = caught instanceof Error ? caught.message : '点赞列表加载失败'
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
        } catch (caught) {
            dialogError.value = caught instanceof Error ? caught.message : '关注用户加载失败'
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
        } catch (caught) {
            dialogError.value = caught instanceof Error ? caught.message : '关注社区加载失败'
        } finally {
            dialogLoading.value = false
        }
    }

    function closeDialog(): void {
        activeDialog.value = null
        dialogError.value = null
    }

    onMounted(() => {
        void refreshProfile()
    })

    return {
        profile,
        loading,
        error,
        refreshProfile,
        localCoverUrl,
        coverError,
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
