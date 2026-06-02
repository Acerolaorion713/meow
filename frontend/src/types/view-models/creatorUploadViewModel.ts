import type { UploadPurpose } from '@/types/creator'

export interface CreatorUploadForm {
    title: string
    summary: string
    communityId: number
}

export interface CreatorUploadCardViewModel {
    title: string
    purpose: UploadPurpose
    required: boolean
    icon: string
    hint: string
}
