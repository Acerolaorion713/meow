import { CompilerError } from './errors'
import { lexSource } from './lexer'
import { parseContentChunk, parseMetaChunk } from './parser'
import type { StepNode, Paragraph, TutorialStep } from './types'
import { renderContent } from './renderer'

export * from './errors'
export * from './lexer'
export * from './parser'
export * from './types'

export function compileSteps(source: string): StepNode[] {
    if (source.trim() === '') {
        return []
    }

    const { metaChunks, contentChunks } = lexSource(source)
    const metas = metaChunks.map((chunk) => parseMetaChunk(chunk.text, chunk.lineStart))
    const contents = contentChunks.map((chunk) => parseContentChunk(chunk.text, chunk.lineStart))

    if (metas.length !== contents.length) {
        const mismatchIndex = Math.min(metas.length, contents.length)
        const nextMetaLine = metaChunks[mismatchIndex]?.lineStart
        const nextContentLine = contentChunks[mismatchIndex]?.lineStart

        throw new CompilerError(
            'MATCH_COUNT_MISMATCH',
            `Meta/Content count mismatch at step index ${String(mismatchIndex + 1)}: meta=${String(metas.length)}, content=${String(contents.length)}.`,
            {
                line: nextMetaLine ?? nextContentLine,
                stepIndex: mismatchIndex + 1,
            },
        )
    }

    return metas.map((meta, index) => {
        const content = contents[index]
        if (!content) {
            throw new CompilerError(
                'MATCH_COUNT_MISMATCH',
                `Missing content node at step index ${String(index + 1)}.`,
                { stepIndex: index + 1 },
            )
        }

        return {
            id: `step-${String(index + 1)}`,
            meta,
            content,
        }
    })
}

export class TutorialCompileError extends Error {
    lineNumber: number

    constructor(message: string, lineNumber: number) {
        super(message)
        this.name = 'TutorialCompileError'
        this.lineNumber = lineNumber
    }
}

function paragraphToMarkdown(paragraph: Paragraph): string {
    if (paragraph.type === 'heading') {
        return `### ${paragraph.content}`
    }

    return paragraph.content
}

function flattenContentToMarkdown(content: { paragraphs: Paragraph[] }): string {
    return content.paragraphs.map((paragraph) => paragraphToMarkdown(paragraph)).join('\n\n')
}

const SECTION_REGEX =
    /---\r?\n([\s\S]*?)\r?\n---\r?\n+##\s+([^\r\n]+)\r?\n([\s\S]*?)(?=\r?\n---\r?\n|$)/g
const BRIEF_REGEX = />-([\s\S]*?)<-/

function parseBySectionRegex(rawMarkdown: string): TutorialStep[] {
    const sections = Array.from(rawMarkdown.matchAll(SECTION_REGEX))
    if (sections.length === 0) {
        return []
    }

    return sections.map((section) => {
        const metaRaw = (section[1] ?? '').trim()
        const title = (section[2] ?? '').trim()
        const content = (section[3] ?? '').trim()
        const briefRaw = section[1]?.match(BRIEF_REGEX)?.[1]?.trim() ?? ''

        return {
            title,
            meta: {},
            content,
            htmlContent: renderToHtml(content),
            briefHtmlContent: briefRaw ? renderToHtml(briefRaw) : null,
            metaRaw,
        }
    })
}

export function parseDSL(rawMarkdown: string): TutorialStep[] {
    try {
        const regexParsed = parseBySectionRegex(rawMarkdown)
        if (regexParsed.length > 0) {
            return regexParsed
        }

        const steps = compileSteps(rawMarkdown)

        return steps.map((step) => ({
            title: step.content.title,
            meta: step.meta,
            content: flattenContentToMarkdown(step.content),
            htmlContent: renderToHtml(flattenContentToMarkdown(step.content)),
            briefHtmlContent: step.meta.fastTrack ? renderToHtml(step.meta.fastTrack) : null,
            metaRaw: '',
        }))
    } catch (error: unknown) {
        if (error instanceof CompilerError) {
            throw new TutorialCompileError(error.message, error.line ?? 0)
        }

        throw error
    }
}

export function renderToHtml(markdownContent: string): string {
    return renderContent(markdownContent)
}
