import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { creatorRepository } from '@/api/creator'
import type { AuthoringTutorialDetailDTO, SourceValidationDTO } from '@/types/creator'
import { normalizeCreatorMarkdownSource } from '@/utils/creatorMarkdownMeta'

export function useCreatorEditor() {
    const route = useRoute()
    const tutorialId = computed(() => String(route.params.tutorialId ?? ''))
    const detail = ref<AuthoringTutorialDetailDTO | null>(null)
    const source = ref('')
    const validation = ref<SourceValidationDTO | null>(null)
    const loading = ref(false)
    const saving = ref(false)
    const error = ref<string | null>(null)

    async function load(): Promise<void> {
        if (!tutorialId.value) {
            error.value = '编辑数据加载失败'
            detail.value = null
            source.value = ''
            return
        }
        loading.value = true
        error.value = null
        try {
            const detailData = await creatorRepository.getTutorial(tutorialId.value)
            let sourceData = ''
            try {
                sourceData = await creatorRepository.getSource(tutorialId.value)
            } catch {
                sourceData = ''
            }
            detail.value = detailData
            source.value = normalizeCreatorMarkdownSource(sourceData, detailData.title)
        } catch {
            error.value = '编辑数据加载失败，请稍后重试'
        } finally {
            loading.value = false
        }
    }

    async function save(): Promise<void> {
        saving.value = true
        try {
            await creatorRepository.saveSource(tutorialId.value, source.value)
            detail.value = await creatorRepository.getTutorial(tutorialId.value)
        } finally {
            saving.value = false
        }
    }

    async function validate(): Promise<void> {
        validation.value = await creatorRepository.validateSource(tutorialId.value, source.value)
    }

    return { tutorialId, detail, source, validation, loading, saving, error, load, save, validate }
}
