import { TEMP_CREATOR_TITLE } from '@/utils/creatorFlow'

export const DEFAULT_TIMESTAMP = '00:00:00.000 - 00:00:00.000'
export const DEFAULT_BRIEF_LINE = '>- 第一步省流部分 <-'
const DEFAULT_META_LABEL = '元信息'
const DEFAULT_STEP_TITLE = '第一步'
const DEFAULT_STEP_BODY = '当前教程暂未填写详细文本内容，你可以在这里补充操作步骤、说明或要点。'

function resolveTemplateTitle(title?: string | null): string {
    const trimmed = title?.trim() ?? ''
    return trimmed && trimmed !== TEMP_CREATOR_TITLE ? trimmed : '标题'
}

export function createDefaultCreatorMarkdownSource(title?: string | null): string {
    return `# ${resolveTemplateTitle(title)}

---
${DEFAULT_META_LABEL}
${DEFAULT_TIMESTAMP}
${DEFAULT_BRIEF_LINE}
---

## ${DEFAULT_STEP_TITLE}

${DEFAULT_STEP_BODY}`
}

function isStepHeading(line: string): boolean {
    return /^##\s+/.test(line.trim())
}

function isFence(line: string): boolean {
    return line.trim() === '---'
}

function normalizeMetaLines(lines: string[]): string[] {
    const next = [...lines]
    const hasMetaLabel = next.some((line) => line.trim() === DEFAULT_META_LABEL)
    const hasTimestamp = next.some((line) => /\d{2}:\d{2}:\d{2}\.\d{3}\s*-\s*\d{2}:\d{2}:\d{2}\.\d{3}/.test(line))
    const hasBrief = next.some((line) => /^>-[\s\S]*<-$/.test(line.trim()) || /^>-[\s\S]*<$/.test(line.trim()))

    if (!hasMetaLabel) next.unshift(DEFAULT_META_LABEL)
    if (!hasTimestamp) {
        const insertAt = next[0]?.trim() === DEFAULT_META_LABEL ? 1 : 0
        next.splice(insertAt, 0, DEFAULT_TIMESTAMP)
    }
    if (!hasBrief) next.push(DEFAULT_BRIEF_LINE)
    return next
}

function findOpeningFenceBefore(lines: string[], closingFenceIndex: number): number {
    for (let index = closingFenceIndex - 1; index >= 0; index -= 1) {
        if (isStepHeading(lines[index] ?? '')) return -1
        if (isFence(lines[index] ?? '')) return index
    }
    return -1
}

function findPreviousContentIndex(lines: string[]): number {
    for (let index = lines.length - 1; index >= 0; index -= 1) {
        if ((lines[index] ?? '').trim().length > 0) return index
    }
    return -1
}

export function normalizeCreatorMarkdownSource(source: string, title?: string | null): string {
    if (!source.trim()) return createDefaultCreatorMarkdownSource(title)

    const lines = source.replace(/\r\n/g, '\n').split('\n')
    const output: string[] = []
    let hasStep = false

    for (const line of lines) {
        if (isStepHeading(line)) {
            hasStep = true
            const previousContentIndex = findPreviousContentIndex(output)
            const openingFenceIndex = previousContentIndex >= 0 && isFence(output[previousContentIndex] ?? '')
                ? findOpeningFenceBefore(output, previousContentIndex)
                : -1

            if (openingFenceIndex >= 0) {
                const normalizedMeta = normalizeMetaLines(output.slice(openingFenceIndex + 1, previousContentIndex))
                output.splice(openingFenceIndex + 1, previousContentIndex - openingFenceIndex - 1, ...normalizedMeta)
            } else {
                output.push('---', DEFAULT_META_LABEL, DEFAULT_TIMESTAMP, DEFAULT_BRIEF_LINE, '---', '')
            }
        }
        output.push(line)
    }

    if (!hasStep) {
        output.push('', '---', DEFAULT_META_LABEL, DEFAULT_TIMESTAMP, DEFAULT_BRIEF_LINE, '---', '', `## ${DEFAULT_STEP_TITLE}`, '', DEFAULT_STEP_BODY)
    }

    return output.join('\n')
}
