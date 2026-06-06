import { computed, onMounted, ref } from 'vue'
import {
    changePassword as changePasswordRequest,
    clearProfileAvatar,
    deactivateAccount,
    getProfileSaves,
    getProfileSubmissions,
    unsaveProfileTutorial,
    updateProfile,
    uploadProfileAvatar,
} from '@/api/profile'
import type {
    ProfileHeaderViewModel,
    ProfileSaveItemViewModel,
    ProfileSavesSort,
    ProfileSubmissionItemViewModel,
    ProfileSubmissionSort,
    TutorialReviewStatus,
    TutorialStatus,
} from '@/types/profile'

export function useProfileTabs(refreshProfile: () => Promise<void>) {
    const saves = ref<ProfileSaveItemViewModel[]>([])
    const savesPage = ref(1)
    const savesSize = ref(20)
    const savesTotal = ref(0)
    const savesHasNext = ref(false)
    const savesSort = ref<ProfileSavesSort>('CREATED_DESC')
    const savesKeyword = ref('')
    const savesLoading = ref(false)
    const savesError = ref<string | null>(null)

    const submissions = ref<ProfileSubmissionItemViewModel[]>([])
    const submissionsPage = ref(1)
    const submissionsSize = ref(20)
    const submissionsTotal = ref(0)
    const submissionsHasNext = ref(false)
    const submissionsStatus = ref<TutorialStatus | undefined>()
    const submissionsReviewStatus = ref<TutorialReviewStatus | undefined>()
    const submissionsSort = ref<ProfileSubmissionSort>('UPDATED_DESC')
    const submissionsKeyword = ref('')
    const submissionsLoading = ref(false)
    const submissionsError = ref<string | null>(null)

    const settingsLoading = ref(false)
    const settingsError = ref<string | null>(null)
    const settingsSuccess = ref<string | null>(null)
    const savesPageCount = computed(() => Math.max(1, Math.ceil(savesTotal.value / savesSize.value)))
    const submissionsPageCount = computed(() => Math.max(1, Math.ceil(submissionsTotal.value / submissionsSize.value)))

    async function loadSaves(nextPage = savesPage.value): Promise<void> {
        savesLoading.value = true
        savesError.value = null
        try {
            const result = await getProfileSaves({
                page: nextPage,
                size: savesSize.value,
                sort: savesSort.value,
                keyword: savesKeyword.value || undefined,
            })
            saves.value = result.items
            savesPage.value = result.page
            savesSize.value = result.size
            savesTotal.value = result.total
            savesHasNext.value = result.hasNext
        } catch (caught) {
            saves.value = []
            savesPage.value = nextPage
            savesTotal.value = 0
            savesHasNext.value = false
            savesError.value = caught instanceof Error ? caught.message : '收藏教程加载失败'
        } finally {
            savesLoading.value = false
        }
    }

    async function unsave(tutorialId: number): Promise<void> {
        await unsaveProfileTutorial(tutorialId)
        await loadSaves()
    }

    async function loadSubmissions(nextPage = submissionsPage.value): Promise<void> {
        submissionsLoading.value = true
        submissionsError.value = null
        try {
            const result = await getProfileSubmissions({
                page: nextPage,
                size: submissionsSize.value,
                status: submissionsStatus.value,
                reviewStatus: submissionsReviewStatus.value,
                sort: submissionsSort.value,
                keyword: submissionsKeyword.value || undefined,
            })
            submissions.value = result.items
            submissionsPage.value = result.page
            submissionsSize.value = result.size
            submissionsTotal.value = result.total
            submissionsHasNext.value = result.hasNext
        } catch (caught) {
            submissions.value = []
            submissionsPage.value = nextPage
            submissionsTotal.value = 0
            submissionsHasNext.value = false
            submissionsError.value = caught instanceof Error ? caught.message : '投稿列表加载失败'
        } finally {
            submissionsLoading.value = false
        }
    }

    async function runSetting(action: () => Promise<unknown>, successMessage: string): Promise<void> {
        settingsLoading.value = true
        settingsError.value = null
        settingsSuccess.value = null
        try {
            await action()
            await refreshProfile()
            settingsSuccess.value = successMessage
        } catch (caught) {
            settingsError.value = caught instanceof Error ? caught.message : '操作失败'
        } finally {
            settingsLoading.value = false
        }
    }

    function updateNickname(nickname: string): Promise<void> {
        return runSetting(() => updateProfile({ nickname }), '个人资料已更新')
    }

    function uploadAvatar(userId: number, file: File): Promise<void> {
        return runSetting(() => uploadProfileAvatar(userId, file), '头像已更新')
    }

    function clearAvatar(): Promise<void> {
        return runSetting(() => clearProfileAvatar(), '头像已清空')
    }

    function changePassword(currentPassword: string, newPassword: string): Promise<void> {
        return runSetting(() => changePasswordRequest({ currentPassword, newPassword }), '密码修改信息已提交')
    }

    function deactivate(password: string, confirmText: string): Promise<void> {
        return runSetting(() => deactivateAccount({ password, confirmText }), '注销申请已提交')
    }

    onMounted(() => {
        void loadSaves()
        void loadSubmissions()
    })

    return {
        saves,
        savesPage,
        savesSize,
        savesTotal,
        savesHasNext,
        savesPageCount,
        savesSort,
        savesKeyword,
        savesLoading,
        savesError,
        loadSaves,
        unsave,
        submissions,
        submissionsPage,
        submissionsSize,
        submissionsTotal,
        submissionsHasNext,
        submissionsPageCount,
        submissionsStatus,
        submissionsReviewStatus,
        submissionsSort,
        submissionsKeyword,
        submissionsLoading,
        submissionsError,
        loadSubmissions,
        settingsLoading,
        settingsError,
        settingsSuccess,
        updateNickname,
        uploadAvatar,
        clearAvatar,
        changePassword,
        deactivate,
    }
}
