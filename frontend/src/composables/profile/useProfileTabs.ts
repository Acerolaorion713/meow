import { computed, ref } from 'vue'
import {
    batchDeleteProfileNotes,
    changePassword as changePasswordRequest,
    clearProfileNotes,
    deactivateAccount,
    deleteProfileNote,
    getProfileNotes,
    getProfileSaves,
    getProfileSubmissions,
    unsaveProfileTutorial,
    updateProfile,
    uploadProfileAvatar,
} from '@/api/profile'
import { useAuthStore } from '@/stores/auth'
import type {
    ProfileNoteItemViewModel,
    ProfileSaveItemViewModel,
    ProfileSavesSort,
    ProfileSubmissionItemViewModel,
    ProfileSubmissionSort,
    TutorialReviewStatus,
    TutorialStatus,
} from '@/types/profile'

const PROFILE_LIST_PAGE_SIZE = 5
const PROFILE_NOTES_PAGE_SIZE = 4

export function useProfileTabs(refreshProfile: () => Promise<void>) {
    const authStore = useAuthStore()

    const saves = ref<ProfileSaveItemViewModel[]>([])
    const savesPage = ref(1)
    const savesSize = ref(PROFILE_LIST_PAGE_SIZE)
    const savesTotal = ref(0)
    const savesHasNext = ref(false)
    const savesSort = ref<ProfileSavesSort>('CREATED_DESC')
    const savesKeyword = ref('')
    const savesLoading = ref(false)
    const savesLoaded = ref(false)
    const savesError = ref<string | null>(null)

    const notes = ref<ProfileNoteItemViewModel[]>([])
    const notesPage = ref(1)
    const notesSize = ref(PROFILE_NOTES_PAGE_SIZE)
    const notesTotal = ref(0)
    const notesHasNext = ref(false)
    const notesKeyword = ref('')
    const notesManaging = ref(false)
    const selectedNoteTutorialIds = ref<number[]>([])
    const notesLoading = ref(false)
    const notesLoaded = ref(false)
    const notesError = ref<string | null>(null)

    const submissions = ref<ProfileSubmissionItemViewModel[]>([])
    const submissionsPage = ref(1)
    const submissionsSize = ref(PROFILE_LIST_PAGE_SIZE)
    const submissionsTotal = ref(0)
    const submissionsHasNext = ref(false)
    const submissionsStatus = ref<TutorialStatus | undefined>()
    const submissionsReviewStatus = ref<TutorialReviewStatus | undefined>()
    const submissionsSort = ref<ProfileSubmissionSort>('UPDATED_DESC')
    const submissionsKeyword = ref('')
    const submissionsLoading = ref(false)
    const submissionsLoaded = ref(false)
    const submissionsError = ref<string | null>(null)

    const settingsLoading = ref(false)
    const settingsError = ref<string | null>(null)
    const settingsSuccess = ref<string | null>(null)
    const avatarUrlDraft = ref<string | null | undefined>(undefined)

    const savesPageCount = computed(() => Math.max(1, Math.ceil(savesTotal.value / savesSize.value)))
    const notesPageCount = computed(() => Math.max(1, Math.ceil(notesTotal.value / notesSize.value)))
    const submissionsPageCount = computed(() => Math.max(1, Math.ceil(submissionsTotal.value / submissionsSize.value)))
    const allNotesSelected = computed(() => notes.value.length > 0 && notes.value.every((item) => selectedNoteTutorialIds.value.includes(item.tutorialId)))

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
            saves.value = result.items.slice(0, savesSize.value)
            savesPage.value = result.page
            savesTotal.value = result.total
            savesHasNext.value = result.hasNext
            savesLoaded.value = true
        } catch {
            saves.value = []
            savesPage.value = nextPage
            savesTotal.value = 0
            savesHasNext.value = false
            savesError.value = '收藏教程加载失败，请稍后重试'
        } finally {
            savesLoading.value = false
        }
    }

    async function loadSavesOnce(): Promise<void> {
        if (savesLoaded.value || savesLoading.value) return
        await loadSaves(1)
    }

    async function unsave(tutorialId: number): Promise<void> {
        await unsaveProfileTutorial(tutorialId)
        await loadSaves()
        await refreshProfile()
    }

    async function loadNotes(nextPage = notesPage.value): Promise<void> {
        notesLoading.value = true
        notesError.value = null
        try {
            const result = await getProfileNotes({
                page: nextPage,
                size: notesSize.value,
                keyword: notesKeyword.value || undefined,
            })
            notes.value = result.items.slice(0, notesSize.value)
            notesPage.value = result.page
            notesTotal.value = result.total
            notesHasNext.value = result.hasNext
            notesLoaded.value = true
        } catch {
            notes.value = []
            notesPage.value = nextPage
            notesTotal.value = 0
            notesHasNext.value = false
            notesError.value = '学习笔记加载失败，请稍后重试'
        } finally {
            notesLoading.value = false
        }
    }

    async function loadNotesOnce(): Promise<void> {
        if (notesLoaded.value || notesLoading.value) return
        await loadNotes(1)
    }

    function setNotesManaging(value: boolean): void {
        notesManaging.value = value
        if (!value) selectedNoteTutorialIds.value = []
    }

    function toggleNoteSelection(tutorialId: number): void {
        if (selectedNoteTutorialIds.value.includes(tutorialId)) {
            selectedNoteTutorialIds.value = selectedNoteTutorialIds.value.filter((id) => id !== tutorialId)
            return
        }
        selectedNoteTutorialIds.value = [...selectedNoteTutorialIds.value, tutorialId]
    }

    function toggleSelectAllNotes(): void {
        selectedNoteTutorialIds.value = allNotesSelected.value ? [] : notes.value.map((item) => item.tutorialId)
    }

    async function removeNote(tutorialId: number): Promise<void> {
        await deleteProfileNote(tutorialId)
        selectedNoteTutorialIds.value = selectedNoteTutorialIds.value.filter((id) => id !== tutorialId)
        await loadNotes(notes.value.length === 1 && notesPage.value > 1 ? notesPage.value - 1 : notesPage.value)
    }

    async function batchRemoveNotes(): Promise<void> {
        if (selectedNoteTutorialIds.value.length === 0) return
        await batchDeleteProfileNotes(selectedNoteTutorialIds.value)
        selectedNoteTutorialIds.value = []
        setNotesManaging(false)
        await loadNotes(notesPage.value)
    }

    async function clearAllNotes(): Promise<void> {
        await clearProfileNotes()
        selectedNoteTutorialIds.value = []
        setNotesManaging(false)
        await loadNotes(1)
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
            submissions.value = result.items.slice(0, submissionsSize.value)
            submissionsPage.value = result.page
            submissionsTotal.value = result.total
            submissionsHasNext.value = result.hasNext
            submissionsLoaded.value = true
        } catch {
            submissions.value = []
            submissionsPage.value = nextPage
            submissionsTotal.value = 0
            submissionsHasNext.value = false
            submissionsError.value = '投稿列表加载失败，请稍后重试'
        } finally {
            submissionsLoading.value = false
        }
    }

    async function loadSubmissionsOnce(): Promise<void> {
        if (submissionsLoaded.value || submissionsLoading.value) return
        await loadSubmissions(1)
    }

    async function runSetting(action: () => Promise<unknown>, successMessage: string, refreshAfter = true): Promise<void> {
        settingsLoading.value = true
        settingsError.value = null
        settingsSuccess.value = null
        try {
            await action()
            if (refreshAfter) await refreshProfile()
            settingsSuccess.value = successMessage
        } catch {
            settingsError.value = '操作失败，请稍后重试'
        } finally {
            settingsLoading.value = false
        }
    }

    function resetAvatarDraft(_avatarUrl?: string | null): void {
        avatarUrlDraft.value = undefined
    }

    async function saveProfile(nickname: string): Promise<void> {
        await runSetting(async () => {
            await updateProfile({
                nickname,
                ...(avatarUrlDraft.value !== undefined ? { avatarUrl: avatarUrlDraft.value } : {}),
            })
            await authStore.refreshCurrentUser()
        }, '个人资料已更新')
    }

    function uploadAvatar(userId: number, file: File): Promise<void> {
        return runSetting(async () => {
            const resource = await uploadProfileAvatar(userId, file)
            avatarUrlDraft.value = resource.url
        }, '头像已上传，请保存资料后生效', false)
    }

    function clearAvatar(): void {
        avatarUrlDraft.value = null
        settingsError.value = null
        settingsSuccess.value = '头像已清空预览，请保存资料后生效'
    }

    function changePassword(currentPassword: string, newPassword: string): Promise<void> {
        return runSetting(() => changePasswordRequest({ currentPassword, newPassword }), '密码修改信息已提交')
    }

    function deactivate(password: string, confirmText: string): Promise<void> {
        return runSetting(() => deactivateAccount({ password, confirmText }), '注销申请已提交')
    }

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
        savesLoaded,
        savesError,
        loadSaves,
        loadSavesOnce,
        unsave,
        notes,
        notesPage,
        notesSize,
        notesTotal,
        notesHasNext,
        notesPageCount,
        notesKeyword,
        notesManaging,
        notesLoading,
        notesLoaded,
        notesError,
        selectedNoteTutorialIds,
        allNotesSelected,
        loadNotes,
        loadNotesOnce,
        setNotesManaging,
        toggleNoteSelection,
        toggleSelectAllNotes,
        removeNote,
        batchRemoveNotes,
        clearAllNotes,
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
        submissionsLoaded,
        submissionsError,
        loadSubmissions,
        loadSubmissionsOnce,
        settingsLoading,
        settingsError,
        settingsSuccess,
        avatarUrlDraft,
        resetAvatarDraft,
        saveProfile,
        uploadAvatar,
        clearAvatar,
        changePassword,
        deactivate,
    }
}
