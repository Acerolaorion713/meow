import type { AuthoringTutorialDetailDTO, AuthoringTutorialListItemDTO, TutorialReviewStatus, TutorialStatus } from '@/types/creator'

export type CreatorDraftEntryStep = 'UPLOAD' | 'EDIT' | 'PREVIEW' | 'WITHDRAW_REQUIRED' | 'READONLY' | 'PUBLIC_VIEW'
export type CreatorEntryAction = 'CONTINUE_EDIT' | 'WITHDRAW_REQUIRED' | 'READONLY_PREVIEW' | 'PUBLIC_VIEW' | 'DELETED'
type EditableCreatorDraftStep = 'UPLOAD' | 'EDIT' | 'PREVIEW'
export interface CreatorStatusLike {
    status: TutorialStatus
    reviewStatus: TutorialReviewStatus
}

export const TEMP_CREATOR_TITLE = '未命名教程'
export const TEMP_CREATOR_SUMMARY = '待填写简介'

const stepRank: Record<EditableCreatorDraftStep, number> = {
    UPLOAD: 0,
    EDIT: 1,
    PREVIEW: 2,
}

function normalizeStep(value: unknown): EditableCreatorDraftStep | null {
    return value === 'UPLOAD' || value === 'EDIT' || value === 'PREVIEW' ? value : null
}

export function creatorDraftStepStorageKey(tutorialId: string | number): string {
    return `creator:draft-step:${String(tutorialId)}`
}

export function readCreatorDraftStep(tutorialId: string | number): EditableCreatorDraftStep | null {
    if (typeof window === 'undefined') return null
    return normalizeStep(window.localStorage.getItem(creatorDraftStepStorageKey(tutorialId)))
}

export function writeCreatorDraftStep(tutorialId: string | number, step: EditableCreatorDraftStep): void {
    if (typeof window === 'undefined') return
    window.localStorage.setItem(creatorDraftStepStorageKey(tutorialId), step)
}

export function clearCreatorDraftStep(tutorialId: string | number): void {
    if (typeof window === 'undefined') return
    window.localStorage.removeItem(creatorDraftStepStorageKey(tutorialId))
}

function hasValidText(value: string | null | undefined, temporaryValue: string): boolean {
    const trimmed = value?.trim() ?? ''
    return trimmed.length > 0 && trimmed !== temporaryValue
}

export function hasValidCreatorBasicInfo(tutorial: AuthoringTutorialListItemDTO | AuthoringTutorialDetailDTO | null | undefined): boolean {
    if (!tutorial) return false
    return (
        hasValidText(tutorial.title, TEMP_CREATOR_TITLE) &&
        hasValidText(tutorial.summary, TEMP_CREATOR_SUMMARY) &&
        Boolean(tutorial.community.id)
    )
}

export function hasReadyCreatorVideo(tutorial: AuthoringTutorialListItemDTO | AuthoringTutorialDetailDTO | null | undefined): boolean {
    const video = tutorial?.primaryVideo
    return Boolean(video?.status === 'READY' && video.playbackUrl)
}

function isReadonlyCreatorTutorial(tutorial: AuthoringTutorialListItemDTO | AuthoringTutorialDetailDTO): boolean {
    return (
        tutorial.status === 'ARCHIVED' ||
        tutorial.status === 'DELETED'
    )
}

export function isCreatorEditableDraft(tutorial: CreatorStatusLike | null | undefined): boolean {
    return tutorial?.status === 'DRAFT' && (tutorial.reviewStatus === 'DRAFT' || tutorial.reviewStatus === 'WITHDRAWN')
}

export function canDeleteCreatorDraft(tutorial: CreatorStatusLike | null | undefined): boolean {
    return isCreatorEditableDraft(tutorial)
}

export function canWithdrawCreatorToDraft(tutorial: CreatorStatusLike | null | undefined): boolean {
    if (!tutorial) return false
    return (
        (tutorial.status === 'DRAFT' && (tutorial.reviewStatus === 'PENDING_REVIEW' || tutorial.reviewStatus === 'REJECTED')) ||
        (tutorial.status === 'PUBLISHED' && tutorial.reviewStatus === 'APPROVED')
    )
}

export function isReadonlyCreatorItem(tutorial: CreatorStatusLike | null | undefined): boolean {
    return !isCreatorEditableDraft(tutorial) && !canWithdrawCreatorToDraft(tutorial)
}

export function isCreatorWithdrawRequired(tutorial: CreatorStatusLike | null | undefined): boolean {
    return canWithdrawCreatorToDraft(tutorial)
}

export function resolveCreatorEntryAction(tutorial: AuthoringTutorialListItemDTO | AuthoringTutorialDetailDTO | null | undefined): CreatorEntryAction {
    if (!tutorial || tutorial.status === 'DELETED') return 'DELETED'
    if (isCreatorWithdrawRequired(tutorial)) return 'WITHDRAW_REQUIRED'
    if (tutorial.status === 'PUBLISHED' && tutorial.reviewStatus === 'APPROVED') return 'PUBLIC_VIEW'
    if (isCreatorEditableDraft(tutorial)) return 'CONTINUE_EDIT'
    return 'READONLY_PREVIEW'
}

function clampStep(
    allowed: EditableCreatorDraftStep,
    preferred: EditableCreatorDraftStep | null | undefined,
): EditableCreatorDraftStep {
    if (!preferred) return allowed === 'PREVIEW' ? 'EDIT' : allowed
    return stepRank[preferred] <= stepRank[allowed] ? preferred : allowed
}

export function resolveCreatorDraftEntryStep(
    tutorial: AuthoringTutorialListItemDTO | AuthoringTutorialDetailDTO | null | undefined,
    preferredStep?: CreatorDraftEntryStep | null,
): CreatorDraftEntryStep {
    if (!tutorial) return 'UPLOAD'
    if (isCreatorWithdrawRequired(tutorial)) return 'WITHDRAW_REQUIRED'
    if (isReadonlyCreatorTutorial(tutorial)) return 'READONLY'
    if (!isCreatorEditableDraft(tutorial)) return 'READONLY'
    if (!hasValidCreatorBasicInfo(tutorial) || !hasReadyCreatorVideo(tutorial)) return 'UPLOAD'

    const preferred = normalizeStep(preferredStep)
    const maxAllowed: EditableCreatorDraftStep = 'PREVIEW'
    return clampStep(maxAllowed, preferred)
}

export function resolveCreatorStepRoute(tutorialId: string | number, step: CreatorDraftEntryStep): string {
    const id = String(tutorialId)
    if (step === 'UPLOAD') return `/creator/${id}/upload`
    if (step === 'EDIT') return `/creator/${id}/edit`
    return `/creator/${id}/preview`
}
