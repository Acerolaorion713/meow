import { computed, type Ref } from 'vue'
import { normalizeCreatorMarkdownSource } from '@/utils/creatorMarkdownMeta'
import { parseTimestampToMs } from '@/utils/time'

export interface CreatorEditorStep {
    index: number
    title: string
    start: string
    end: string
}

function formatTimestamp(ms: number): string {
    const value = Math.max(0, Math.floor(ms))
    const hours = Math.floor(value / 3600000)
    const minutes = Math.floor((value % 3600000) / 60000)
    const seconds = Math.floor((value % 60000) / 1000)
    const millis = value % 1000
    return `${String(hours).padStart(2, '0')}:${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}.${String(millis).padStart(3, '0')}`
}

export function useCreatorTimestamp(input: {
    source: Ref<string>
    activePage: Ref<number>
    currentTime: Ref<number>
}) {
    const steps = computed<CreatorEditorStep[]>(() => {
        const matches = [...input.source.value.matchAll(/---\s*\n([\s\S]*?)\n---\s*\n##\s+(.+?)(?=\n)/g)]
        return matches.map((match, index) => {
            const meta = match[1] ?? ''
            const title = match[2] ?? `Step ${String(index + 1)}`
            const timeMatch = /(\d{2}:\d{2}:\d{2}\.\d{3})\s*-\s*(\d{2}:\d{2}:\d{2}\.\d{3})/.exec(meta)
            return {
                index: index + 1,
                title,
                start: timeMatch?.[1] ?? '00:00:00.000',
                end: timeMatch?.[2] ?? '00:00:00.000',
            }
        })
    })

    const currentStep = computed(() => steps.value[input.activePage.value - 1] ?? null)

    function replaceStepTime(kind: 'start' | 'end'): void {
        input.source.value = normalizeCreatorMarkdownSource(input.source.value)
        let seen = 0
        const next = input.source.value.replace(/---\s*\n([\s\S]*?)\n---/g, (block, meta: string) => {
            seen += 1
            if (seen !== input.activePage.value) return block
            const matched = /(\d{2}:\d{2}:\d{2}\.\d{3})\s*-\s*(\d{2}:\d{2}:\d{2}\.\d{3})/.exec(meta)
            const current = formatTimestamp(input.currentTime.value)
            const start = kind === 'start' ? current : (matched?.[1] ?? '00:00:00.000')
            const end = kind === 'end' ? current : (matched?.[2] ?? start)
            return block.replace(/(\d{2}:\d{2}:\d{2}\.\d{3})\s*-\s*(\d{2}:\d{2}:\d{2}\.\d{3})/, `${start} - ${end}`)
        })
        input.source.value = next
    }

    function findPlaybackStep(): number {
        const matchedIndex = steps.value.findIndex((step) => {
            const start = parseTimestampToMs(step.start)
            const end = parseTimestampToMs(step.end)
            return input.currentTime.value >= start && input.currentTime.value <= end
        })
        return matchedIndex >= 0 ? matchedIndex + 1 : input.activePage.value
    }

    return {
        steps,
        currentStep,
        replaceStepTime,
        findPlaybackStep,
        parseTimestampToMs,
    }
}
