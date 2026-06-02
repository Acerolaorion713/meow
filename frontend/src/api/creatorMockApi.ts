import type {
    AuthoringPreviewWorkspaceDTO,
    AuthoringTutorialDetailDTO,
    AuthoringTutorialPage,
    AuthoringTutorialQuery,
    CreateTutorialRequest,
    SourceValidationDTO,
    TranscodeStatusDTO,
    UploadPurpose,
    UploadSessionDTO,
} from '@/types/creator'

async function loadJson<T>(path: string): Promise<T> {
    const response = await fetch(path)
    if (!response.ok) throw new Error(`mock 数据加载失败: ${path}`)
    return (await response.json()) as T
}

function parseStepCount(source: string): number {
    return source.split('\n').filter((line) => line.startsWith('## ')).length
}

export const creatorMockApi = {
    async listTutorials(query: AuthoringTutorialQuery): Promise<AuthoringTutorialPage> {
        const data = await loadJson<AuthoringTutorialPage>('/mock/creator/tutorials.json')
        const keyword = query.keyword?.trim().toLowerCase() ?? ''
        const items = data.items.filter((item) => {
            const statusMatched =
                !query.status ||
                query.status === 'ALL' ||
                (query.status === 'PROCESSING' ? item.primaryVideo?.status === 'PROCESSING' : item.status === query.status)
            const keywordMatched = !keyword || `${item.title} ${item.summary}`.toLowerCase().includes(keyword)
            return statusMatched && keywordMatched
        })
        const start = (query.page - 1) * query.size
        return { items: items.slice(start, start + query.size), page: query.page, size: query.size, total: items.length, hasNext: start + query.size < items.length }
    },
    getTutorial(id: string | number): Promise<AuthoringTutorialDetailDTO> {
        return loadJson<AuthoringTutorialDetailDTO>(`/mock/creator/tutorial-detail-${String(id)}.json`)
    },
    async createTutorial(payload: CreateTutorialRequest): Promise<AuthoringTutorialDetailDTO> {
        const detail = await loadJson<AuthoringTutorialDetailDTO>('/mock/creator/tutorial-detail-101.json')
        return { ...detail, id: 101, title: payload.title, summary: payload.summary, community: { id: payload.communityId, name: '前端创作营', slug: 'frontend-lab' } }
    },
    async getSource(id: string | number): Promise<string> {
        const response = await fetch('/mock/upload-demo/tutorial.md')
        if (!response.ok) return ''
        return response.text()
    },
    async saveSource(): Promise<void> {
        await Promise.resolve()
    },
    validateSource(_id: string | number, content: string): Promise<SourceValidationDTO> {
        const stepCount = parseStepCount(content)
        const errors = stepCount === 0 ? [{ code: 'NO_STEP', message: '至少需要一个二级标题 Step。', stepIndex: null }] : []
        const hints = [...(content.includes('.vtt') ? [] : [{ code: 'SUBTITLE_OPTIONAL', message: '尚未上传 VTT 字幕，可稍后补充。', stepIndex: null }])]
        return Promise.resolve({ valid: errors.length === 0, stepCount, errors, hints })
    },
    createUploadSession(payload: { purpose: UploadPurpose; filename: string }): Promise<UploadSessionDTO> {
        return Promise.resolve({
            uploadSessionId: `${payload.purpose.toLowerCase()}-${Date.now().toString()}`,
            uploadUrl: '/mock/upload-demo/source.mp4',
            resourceId: Date.now(),
            status: 'PENDING',
        })
    },
    completeUploadSession(id: string): Promise<UploadSessionDTO> {
        return Promise.resolve({ uploadSessionId: id, uploadUrl: '/mock/upload-demo/source.mp4', resourceId: id, status: 'COMPLETED' })
    },
    startTranscode(_tutorialId: string | number, videoId: string | number): Promise<TranscodeStatusDTO> {
        return Promise.resolve({ videoId, status: 'PROCESSING', pipeline: { status: 'PROCESSING', progress: 42, message: 'mock 转码处理中' } })
    },
    getTranscodeStatus(_tutorialId: string | number, videoId: string | number): Promise<TranscodeStatusDTO> {
        return Promise.resolve({ videoId, status: 'READY', pipeline: { status: 'READY', progress: 100, message: '视频已就绪' } })
    },
    retryTranscode(_tutorialId: string | number, videoId: string | number): Promise<TranscodeStatusDTO> {
        return Promise.resolve({ videoId, status: 'PROCESSING', pipeline: { status: 'PROCESSING', progress: 12, message: '已重新提交转码' } })
    },
    getPreviewWorkspace(id: string | number): Promise<AuthoringPreviewWorkspaceDTO> {
        return loadJson<AuthoringPreviewWorkspaceDTO>(`/mock/creator/preview-workspace-${String(id)}.json`)
    },
    async submitReview(): Promise<void> {
        await Promise.resolve()
    },
    async withdrawReview(): Promise<void> {
        await Promise.resolve()
    },
}
