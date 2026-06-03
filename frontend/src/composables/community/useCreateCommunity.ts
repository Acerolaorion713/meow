import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { createCommunity } from '@/api/community/communityRepository'
import { mapCreateCommunityFieldErrors } from '@/api/community/communityErrors'
import { useAuthStore } from '@/stores/auth'
import type { CreateCommunityRequest } from '@/types/community'

const SLUG_PATTERN = /^[a-z0-9]+(?:-[a-z0-9]+)*$/

export function useCreateCommunity() {
    const router = useRouter()
    const route = useRoute()
    const authStore = useAuthStore()
    const createDialogOpen = ref(false)
    const isCreating = ref(false)
    const form = reactive<CreateCommunityRequest>({
        name: '',
        slug: '',
        description: '',
    })
    const fieldErrors = ref<{
        name?: string
        slug?: string
        description?: string
        general?: string
    }>({})
    const notification = reactive({
        show: false,
        message: '',
        color: 'success',
    })

    const formError = computed(() => fieldErrors.value.general ?? null)

    function normalizeSlug(value: string): string {
        return value
            .trim()
            .toLowerCase()
            .replace(/\s+/g, '-')
            .replace(/[^a-z0-9-]/g, '')
            .replace(/-+/g, '-')
            .replace(/^-|-$/g, '')
    }

    function updateFormField(field: keyof CreateCommunityRequest, value: string): void {
        if (field === 'description') {
            form.description = value
            return
        }

        form[field] = value
    }

    function normalizeFormSlug(): void {
        form.slug = normalizeSlug(form.slug)
    }

    function normalizedDescription(): string | null {
        const description = form.description?.trim() ?? null
        if (!description) return null
        return description
    }

    function resetForm(): void {
        form.name = ''
        form.slug = ''
        form.description = ''
        fieldErrors.value = {}
    }

    function openCreateDialog(): void {
        if (!authStore.isAuthenticated) {
            notification.color = 'warning'
            notification.message = '登录后才能创建社区'
            notification.show = true
            return
        }

        resetForm()
        createDialogOpen.value = true
    }

    function closeCreateDialog(): void {
        createDialogOpen.value = false
        resetForm()
    }

    function validateForm(): boolean {
        const name = form.name.trim()
        const slug = normalizeSlug(form.slug)
        const description = form.description?.trim() ?? ''

        if (!name || !slug) {
            fieldErrors.value = { general: '社区名称和社区标识为必填项' }
            return false
        }

        if (!SLUG_PATTERN.test(slug)) {
            fieldErrors.value = { slug: '社区标识只能包含小写字母、数字和短横线' }
            return false
        }

        if (description.length > 500) {
            fieldErrors.value = { description: '社区简介最多 500 字' }
            return false
        }

        fieldErrors.value = {}
        form.slug = slug
        return true
    }

    async function submitCreateCommunity(): Promise<void> {
        if (!validateForm()) return

        isCreating.value = true
        try {
            const community = await createCommunity({
                name: form.name.trim(),
                slug: normalizeSlug(form.slug),
                description: normalizedDescription(),
            })
            notification.color = 'success'
            notification.message = '社区创建成功'
            notification.show = true
            closeCreateDialog()
            await router.push(`/community/${community.slug}`)
        } catch (error) {
            fieldErrors.value = mapCreateCommunityFieldErrors(error)
        } finally {
            isCreating.value = false
        }
    }

    function goLogin(): void {
        void router.push({
            path: route.path,
            query: { ...route.query, auth: '1', redirect: '/community' },
            hash: route.hash,
        })
    }

    watch(
        () => form.name,
        (name) => {
            if (!form.slug.trim()) {
                form.slug = normalizeSlug(name)
            }
        },
    )

    return {
        createDialogOpen,
        isCreating,
        form,
        fieldErrors,
        formError,
        notification,
        openCreateDialog,
        closeCreateDialog,
        resetForm,
        normalizeSlug,
        normalizeFormSlug,
        updateFormField,
        validateForm,
        submitCreateCommunity,
        goLogin,
    }
}
