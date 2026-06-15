import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { creatorRepository } from '@/api/creator'
import type { AuthoringTutorialDetailDTO, SourceValidationDTO } from '@/types/creator'
import { normalizeCreatorMarkdownSource } from '@/utils/creatorMarkdownMeta'
import { ensureDefaultMarkdownSource } from './useDefaultMarkdownSource'

export function useCreatorEditor() {
    const route = useRoute()
    const tutorialId = computed(() => String(route.params.tutorialId ?? ''))
    const detail = ref<AuthoringTutorialDetailDTO | null>(null)
    const source = ref('')
    const validation = ref<SourceValidationDTO | null>(null)
    const loading = ref(false)
    const saving = ref(false)
    const error = ref<string | null>(null)
    const autoDraftMessage = ref<string | null>(null)
    const autoDraftSaveFailed = ref(false)

    async function load(): Promise<void> {
        if (!tutorialId.value) {
            error.value = '编辑数据加载失败'
            detail.value = null
            source.value = ''
            return
        }
        loading.value = true
        error.value = null
        autoDraftMessage.value = null
        autoDraftSaveFailed.value = false
        try {
            let detailData = await creatorRepository.getTutorial(tutorialId.value)
            detail.value = detailData

            if (!detailData.sourceUrl) {
                saving.value = true
                try {
                    detailData = await ensureDefaultMarkdownSource(tutorialId.value, detailData)
                    detail.value = detailData
                    autoDraftMessage.value = '已自动创建默认文本草稿，你可以继续编辑。'
                } catch {
                    autoDraftSaveFailed.value = true
                    error.value = '默认文本草稿创建失败，请稍后重试或手动保存。'
                    source.value = ''
                    return
                } finally {
                    saving.value = false
                }
            }

            let sourceData = ''
            try {
                sourceData = await creatorRepository.getSource(tutorialId.value)
            } catch {
                error.value = 'Markdown 内容加载失败，请稍后重试。'
            }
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

    return { tutorialId, detail, source, validation, loading, saving, error, autoDraftMessage, autoDraftSaveFailed, load, save, validate }
}
