export function toDisplayStepNo(stepIndex: number | null | undefined): number | null {
    if (typeof stepIndex !== 'number') return null
    return stepIndex + 1
}

export function formatDisplayStep(stepIndex: number | null | undefined): string {
    const displayNo = toDisplayStepNo(stepIndex)
    return displayNo === null ? '-' : String(displayNo)
}
