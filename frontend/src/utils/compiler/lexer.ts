import type { LexChunk, LexResult } from './types'

const META_DELIMITER_RE = /^\s*---\s*$/
const CONTENT_START_RE = /^\s*##\s+/

function isMetaDelimiter(line: string): boolean {
    return META_DELIMITER_RE.test(line)
}

function isContentStart(line: string): boolean {
    return CONTENT_START_RE.test(line)
}

function toChunk(lines: string[], start: number, end: number): LexChunk {
    return {
        text: lines.slice(start, end).join('\n'),
        lineStart: start + 1,
    }
}

export function lexSource(source: string): LexResult {
    if (source.trim() === '') {
        return {
            header: source,
            metaChunks: [],
            contentChunks: [],
        }
    }

    const lines = source.split(/\r?\n/)
    const metaChunks: LexChunk[] = []
    const contentChunks: LexChunk[] = []

    let firstMetaDelimiterIndex = lines.findIndex((line) => isMetaDelimiter(line))
    if (firstMetaDelimiterIndex < 0) {
        firstMetaDelimiterIndex = lines.length
    }

    const header = lines.slice(0, firstMetaDelimiterIndex).join('\n')

    let cursor = firstMetaDelimiterIndex
    while (cursor < lines.length) {
        const currentLine = lines[cursor]
        if (currentLine === undefined) {
            break
        }

        if (isMetaDelimiter(currentLine)) {
            const metaStart = cursor + 1
            let end = metaStart
            while (end < lines.length) {
                const endLine = lines[end]
                if (endLine === undefined || isMetaDelimiter(endLine)) {
                    break
                }
                end += 1
            }

            if (metaStart <= lines.length) {
                metaChunks.push(toChunk(lines, metaStart, end))
            }

            cursor = end < lines.length ? end + 1 : end
            continue
        }

        if (isContentStart(currentLine)) {
            const contentStart = cursor
            let end = cursor + 1
            while (end < lines.length) {
                const endLine = lines[end]
                if (endLine === undefined || isMetaDelimiter(endLine) || isContentStart(endLine)) {
                    break
                }
                end += 1
            }

            contentChunks.push(toChunk(lines, contentStart, end))
            cursor = end
            continue
        }

        cursor += 1
    }

    return {
        header,
        metaChunks,
        contentChunks,
    }
}
