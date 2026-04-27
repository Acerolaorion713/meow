import { CompilerError } from './errors'
import type { ContentNode, MetaNode, Overlay, Paragraph, TimeRange, Timestamp } from './types'

const TIMESTAMP_TOKEN = '(?:[01]\\d|2[0-3]):[0-5]\\d:[0-5]\\d\\.\\d{3}'
const TIMESTAMP_RE = new RegExp(`^${TIMESTAMP_TOKEN}$`)
const TIME_RANGE_RE = new RegExp(`^\\s*(${TIMESTAMP_TOKEN})\\s*-\\s*(${TIMESTAMP_TOKEN})\\s*$`)
const INLINE_TIME_RANGE_SUFFIX_RE = new RegExp(
    `\\s*\\[\\[(${TIMESTAMP_TOKEN})\\s*-\\s*(${TIMESTAMP_TOKEN})\\]\\]\\s*$`,
)
const INLINE_TIME_RANGE_ANYWHERE_RE = new RegExp(
    `\\[\\[(${TIMESTAMP_TOKEN})\\s*-\\s*(${TIMESTAMP_TOKEN})\\]\\]`,
)
const LOOSE_TIME_RANGE_RE = /^\s*\d{2}:\d{2}:\d{2}\.\d{3}\s*-\s*\d{2}:\d{2}:\d{2}\.\d{3}\s*$/

interface MetaLine {
    text: string
    offset: number
}

function toAbsoluteLine(lineStart: number, offset: number): number {
    return lineStart + offset
}

export function timestampToMilliseconds(timestamp: Timestamp): number {
    const matched = TIMESTAMP_RE.exec(timestamp)
    if (!matched) {
        throw new CompilerError('SYNTAX_INVALID_FORMAT', `Invalid timestamp format: ${timestamp}`)
    }

    const [hoursPart, minutesPart, secondsMillisPart] = timestamp.split(':')
    if (!hoursPart || !minutesPart || !secondsMillisPart) {
        throw new CompilerError('SYNTAX_INVALID_FORMAT', `Invalid timestamp format: ${timestamp}`)
    }

    const [secondsPart, millisecondsPart] = secondsMillisPart.split('.')
    if (!secondsPart || !millisecondsPart) {
        throw new CompilerError('SYNTAX_INVALID_FORMAT', `Invalid timestamp format: ${timestamp}`)
    }

    const hours = Number.parseInt(hoursPart, 10)
    const minutes = Number.parseInt(minutesPart, 10)
    const seconds = Number.parseInt(secondsPart, 10)
    const milliseconds = Number.parseInt(millisecondsPart, 10)

    return ((hours * 60 + minutes) * 60 + seconds) * 1000 + milliseconds
}

function parseTimeRangeFromPlainText(raw: string, errorLine: number): TimeRange {
    const matched = TIME_RANGE_RE.exec(raw)
    if (!matched) {
        throw new CompilerError('SYNTAX_INVALID_FORMAT', `Invalid time range format: ${raw}`, {
            line: errorLine,
        })
    }

    const start = matched[1]
    const end = matched[2]
    if (!start || !end) {
        throw new CompilerError('SYNTAX_INVALID_FORMAT', `Invalid time range format: ${raw}`, {
            line: errorLine,
        })
    }

    const range: TimeRange = {
        start,
        end,
    }

    if (timestampToMilliseconds(range.end) < timestampToMilliseconds(range.start)) {
        throw new CompilerError(
            'VALIDATION_ERROR',
            `End timestamp must be after start timestamp: ${raw}`,
            {
                line: errorLine,
            },
        )
    }

    return range
}

function parseTimeRangeInBrackets(raw: string, errorLine: number): TimeRange {
    const matched = INLINE_TIME_RANGE_ANYWHERE_RE.exec(raw)
    if (!matched) {
        throw new CompilerError(
            'SYNTAX_INVALID_FORMAT',
            'Missing [[start - end]] timestamp metadata.',
            {
                line: errorLine,
            },
        )
    }

    const start = matched[1]
    const end = matched[2]
    if (!start || !end) {
        throw new CompilerError(
            'SYNTAX_INVALID_FORMAT',
            'Missing [[start - end]] timestamp metadata.',
            {
                line: errorLine,
            },
        )
    }

    const range: TimeRange = {
        start,
        end,
    }

    if (timestampToMilliseconds(range.end) < timestampToMilliseconds(range.start)) {
        throw new CompilerError(
            'VALIDATION_ERROR',
            `End timestamp must be after start timestamp: ${matched[0]}`,
            {
                line: errorLine,
            },
        )
    }

    return range
}

function sanitizeMetaLines(chunk: string): MetaLine[] {
    return chunk.split(/\r?\n/).flatMap((line, offset) => {
        if (/^\s*\/\//.test(line)) {
            return []
        }
        return [{ text: line, offset }]
    })
}

function parseFastTrack(lines: MetaLine[], lineStart: number): string | undefined {
    let startIndex = -1

    for (let i = 0; i < lines.length; i += 1) {
        const currentLine = lines[i]
        if (!currentLine) {
            continue
        }

        const markerIndex = currentLine.text.indexOf('>-')
        if (markerIndex >= 0) {
            startIndex = i
            break
        }
    }

    if (startIndex < 0) {
        return undefined
    }

    const firstLineLine = lines[startIndex]
    if (!firstLineLine) {
        throw new CompilerError(
            'SYNTAX_UNCLOSED_BLOCK',
            'Unclosed fast-track block, expected <-.',
            {
                line: lineStart,
            },
        )
    }

    const firstLine = firstLineLine.text
    const startTokenIndex = firstLine.indexOf('>-')
    const firstBody = firstLine.slice(startTokenIndex + 2)
    const sameLineEndIndex = firstBody.indexOf('<-')
    if (sameLineEndIndex >= 0) {
        return firstBody.slice(0, sameLineEndIndex)
    }

    const parts = [firstBody]
    for (let i = startIndex + 1; i < lines.length; i += 1) {
        const currentLine = lines[i]
        if (!currentLine) {
            continue
        }

        const endIndex = currentLine.text.indexOf('<-')
        if (endIndex >= 0) {
            parts.push(currentLine.text.slice(0, endIndex))
            return parts.join('\n').trim()
        }
        parts.push(currentLine.text)
    }

    throw new CompilerError('SYNTAX_UNCLOSED_BLOCK', 'Unclosed fast-track block, expected <-.', {
        line: toAbsoluteLine(lineStart, firstLineLine.offset),
    })
}

function parseOverlayPosition(raw: string, line: number): { x: number; y: number } | undefined {
    const matched = /\(\s*([^,]+)\s*,\s*([^)]+)\s*\)/.exec(raw)
    if (!matched) {
        return undefined
    }

    const x = Number(matched[1])
    const y = Number(matched[2])
    if (!Number.isFinite(x) || !Number.isFinite(y)) {
        throw new CompilerError(
            'VALIDATION_ERROR',
            `Overlay position must be finite numbers: ${matched[0]}`,
            {
                line,
            },
        )
    }
    if (x < 0 || x > 1 || y < 0 || y > 1) {
        throw new CompilerError(
            'VALIDATION_ERROR',
            `Overlay position must be in [0, 1]: ${matched[0]}`,
            {
                line,
            },
        )
    }

    return { x, y }
}

function parseOverlays(lines: MetaLine[], lineStart: number): Overlay[] {
    const overlays: Overlay[] = []

    for (let i = 0; i < lines.length; i += 1) {
        const currentLine = lines[i]
        if (!currentLine) {
            continue
        }

        const open = /^\s*```\s*([a-zA-Z]+)?\s*$/.exec(currentLine.text)
        if (!open) {
            continue
        }

        const codeStart = i
        const bodyLines: string[] = []
        i += 1
        while (i < lines.length) {
            const codeLine = lines[i]
            if (!codeLine) {
                break
            }
            if (/^\s*```\s*$/.test(codeLine.text)) {
                break
            }

            bodyLines.push(codeLine.text)
            i += 1
        }

        if (i >= lines.length) {
            const startLine = lines[codeStart]
            throw new CompilerError(
                'SYNTAX_UNCLOSED_BLOCK',
                'Unclosed fenced code block in meta.',
                {
                    line: toAbsoluteLine(lineStart, startLine ? startLine.offset : 0),
                },
            )
        }

        let markerIndex = i + 1
        while (markerIndex < lines.length) {
            const markerCandidate = lines[markerIndex]
            if (markerCandidate?.text.trim() !== '') {
                break
            }

            markerIndex += 1
        }

        if (markerIndex >= lines.length) {
            const startLine = lines[codeStart]
            throw new CompilerError(
                'SYNTAX_INVALID_FORMAT',
                'Overlay metadata line is required after code block.',
                {
                    line: toAbsoluteLine(lineStart, startLine ? startLine.offset : 0),
                },
            )
        }

        const markerLine = lines[markerIndex]
        if (!markerLine) {
            throw new CompilerError(
                'SYNTAX_INVALID_FORMAT',
                'Overlay metadata line is required after code block.',
                {
                    line: lineStart,
                },
            )
        }

        const absoluteLine = toAbsoluteLine(lineStart, markerLine.offset)
        const timeRange = parseTimeRangeInBrackets(markerLine.text, absoluteLine)
        const position = parseOverlayPosition(markerLine.text, absoluteLine)
        const overlayType: Overlay['type'] = open[1] === 'link' ? 'link' : 'code'

        overlays.push({
            type: overlayType,
            content: bodyLines.join('\n'),
            timeRange,
            position,
        })

        i = markerIndex
    }

    return overlays
}

function parseTrailingTimeRange(
    text: string,
    line: number,
): { content: string; timeRange?: TimeRange } {
    const matched = INLINE_TIME_RANGE_SUFFIX_RE.exec(text)
    if (!matched) {
        return { content: text }
    }

    const rangeText = matched[0].trim()
    const timeRange = parseTimeRangeInBrackets(rangeText, line)
    const content = text.slice(0, text.length - matched[0].length).trimEnd()

    return {
        content,
        timeRange,
    }
}

export function parseMetaChunk(chunk: string, lineStart: number): MetaNode {
    const lines = sanitizeMetaLines(chunk)

    const rangeLine = lines.find((line) => TIME_RANGE_RE.test(line.text.trim()))
    const looseRangeLine = lines.find((line) => LOOSE_TIME_RANGE_RE.test(line.text.trim()))

    if (!rangeLine && looseRangeLine) {
        parseTimeRangeFromPlainText(
            looseRangeLine.text.trim(),
            toAbsoluteLine(lineStart, looseRangeLine.offset),
        )
    }

    if (!rangeLine) {
        throw new CompilerError(
            'SYNTAX_INVALID_FORMAT',
            'Meta block must include a valid time range.',
            {
                line: lineStart,
            },
        )
    }

    const timeRange = parseTimeRangeFromPlainText(
        rangeLine.text.trim(),
        toAbsoluteLine(lineStart, rangeLine.offset),
    )

    return {
        timeRange,
        fastTrack: parseFastTrack(lines, lineStart),
        overlays: parseOverlays(lines, lineStart),
        lineStart,
    }
}

export function parseContentChunk(chunk: string, lineStart: number): ContentNode {
    const lines = chunk.split(/\r?\n/)
    const titleLine = lines[0] ?? ''
    const titleMatch = /^\s*#{2,3}\s+(.*)$/.exec(titleLine)
    const title = titleMatch?.[1]?.trim()
    if (!titleMatch || !title) {
        throw new CompilerError(
            'SYNTAX_INVALID_FORMAT',
            'Content block must start with ## or ### title.',
            {
                line: lineStart,
            },
        )
    }

    const paragraphs: Paragraph[] = []
    let textBuffer: { line: string; offset: number }[] = []

    const flushTextBuffer = (): void => {
        if (textBuffer.length === 0) {
            return
        }

        const firstBuffered = textBuffer[0]
        if (!firstBuffered) {
            textBuffer = []
            return
        }

        const joined = textBuffer
            .map((item) => item.line)
            .join('\n')
            .trim()
        const baseLine = toAbsoluteLine(lineStart, firstBuffered.offset)
        textBuffer = []
        if (!joined) {
            return
        }

        const { content, timeRange } = parseTrailingTimeRange(joined, baseLine)
        paragraphs.push({
            type: 'text',
            content,
            timeRange,
        })
    }

    for (let i = 1; i < lines.length; i += 1) {
        const current = lines[i]
        if (current === undefined) {
            continue
        }

        const currentOffset = i

        if (current.trim() === '') {
            flushTextBuffer()
            continue
        }

        const headingMatch = /^\s*#{3,}\s+(.*)$/.exec(current)
        if (headingMatch) {
            const headingText = headingMatch[1]
            if (!headingText) {
                continue
            }

            flushTextBuffer()
            const baseLine = toAbsoluteLine(lineStart, currentOffset)
            const headingPayload = parseTrailingTimeRange(headingText, baseLine)

            paragraphs.push({
                type: 'heading',
                content: headingPayload.content.trim(),
                timeRange: headingPayload.timeRange,
            })
            continue
        }

        textBuffer.push({
            line: current,
            offset: currentOffset,
        })
    }

    flushTextBuffer()

    return {
        title,
        paragraphs,
        lineStart,
    }
}
