const DEFAULT_TIMESTAMP = '00:00:00.000 - 00:00:00.000'
const DEFAULT_BRIEF_LINE = '>- <-'

function defaultSource(title = '教程标题'): string {
    return `# ${title}

---
${DEFAULT_TIMESTAMP}
${DEFAULT_BRIEF_LINE}
---
## 第一步

请在这里编写教程内容。
`
}

function isStepHeading(line: string): boolean {
    return /^##\s+/.test(line.trim())
}

function isFence(line: string): boolean {
    return line.trim() === '---'
}

function normalizeMetaLines(lines: string[]): string[] {
    const next = [...lines]
    const hasTimestamp = next.some((line) => /\d{2}:\d{2}:\d{2}\.\d{3}\s*-\s*\d{2}:\d{2}:\d{2}\.\d{3}/.test(line))
    const hasBrief = next.some((line) => /^>-[\s\S]*<-$/.test(line.trim()) || /^>-[\s\S]*<$/.test(line.trim()))

    if (!hasTimestamp) next.unshift(DEFAULT_TIMESTAMP)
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

export function normalizeCreatorMarkdownSource(source: string, title = '教程标题'): string {
    if (!source.trim()) return defaultSource(title)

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
                output.push('---', DEFAULT_TIMESTAMP, DEFAULT_BRIEF_LINE, '---')
            }
        }
        output.push(line)
    }

    if (!hasStep) {
        output.push('', '---', DEFAULT_TIMESTAMP, DEFAULT_BRIEF_LINE, '---', '## 第一步', '', '请在这里编写教程内容。')
    }

    return output.join('\n')
}
