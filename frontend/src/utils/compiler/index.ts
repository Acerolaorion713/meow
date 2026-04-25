import { CompilerError } from './errors'
import { lexSource } from './lexer'
import { parseContentChunk, parseMetaChunk } from './parser'
import type { StepNode, Paragraph, HtmlNode } from './types'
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
      `Meta/Content count mismatch at step index ${mismatchIndex + 1}: meta=${metas.length}, content=${contents.length}.`,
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
        `Missing content node at step index ${index + 1}.`,
        { stepIndex: index + 1 },
      )
    }

    return {
      id: `step-${index + 1}`,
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

export function parseDSL(rawMarkdown: string): HtmlNode[] {
  try {
    const steps = compileSteps(rawMarkdown)

    return steps.map((step) => ({
      title: step.content.title,
      meta: step.meta as Record<string, any>,
      content: flattenContentToMarkdown(step.content),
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
