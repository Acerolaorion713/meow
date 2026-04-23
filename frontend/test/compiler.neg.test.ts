import { describe, expect, it } from 'vitest'

import { CompilerError, compileSteps, parseContentChunk, parseMetaChunk } from '../src/utils/compiler'

function wrapInDoc(meta: string, content: string): { source: string; metaLineStart: number; contentLineStart: number } {
    const source = ['---', meta.trimEnd(), '---', content.trimEnd()].join('\n')
    const metaLines = meta.trimEnd().split(/\r?\n/).length

    return {
        source,
        metaLineStart: 2,
        contentLineStart: metaLines + 4,
    }
}

function buildStep(meta: string, content: string): string {
    return ['---', meta.trimEnd(), '---', content.trimEnd()].join('\n')
}

function captureCompilerError(executor: () => unknown): CompilerError {
    try {
        executor()
    } catch (error) {
        if (error instanceof CompilerError) {
            return error
        }
        throw error
    }

    throw new Error('Expected CompilerError to be thrown')
}

describe('compiler negative and recovery suite', () => {
    it('reports absolute line for invalid timestamp in a long multi-step source', () => {
        const linesBefore = Array.from({ length: 32 }, (_, i) => `Intro ${i + 1}`)
        const step1 = buildStep('00:00:01.000 - 00:00:03.000', '## A\nBody')
        const step2 = buildStep('00:00:04.000 - 00:00:06.000', '## B\nBody')

        // The following invalid timestamp line is intended to land exactly on absolute line 45.
        const malformedMeta = ['// Line 43 marker', '00:01:99.000 - 00:02:00.000', '>-x<-'].join('\n')
        const step3 = buildStep(malformedMeta, '## C\nBody')

        const source = [...linesBefore, step1, step2, step3].join('\n')
        const sourceLines = source.split(/\r?\n/)
        const targetLine = sourceLines.findIndex((line) => line.includes('00:01:99.000 - 00:02:00.000')) + 1
        expect(targetLine).toBe(45)

        const error = captureCompilerError(() => compileSteps(source))
        expect(error.code).toBe('SYNTAX_INVALID_FORMAT')
        expect(error.line).toBe(45)
    })

    it('throws SYNTAX_UNCLOSED_BLOCK for unclosed fast-track block and reports opening line', () => {
        const meta = ['00:00:01.000 - 00:00:03.000', '>- starts here', 'still open'].join('\n')
        const { source, metaLineStart } = wrapInDoc(meta, '## T\nBody')

        const error = captureCompilerError(() => compileSteps(source))
        expect(error.code).toBe('SYNTAX_UNCLOSED_BLOCK')
        expect(error.line).toBe(metaLineStart + 1)
    })

    it('throws SYNTAX_UNCLOSED_BLOCK for code fence without closing ticks', () => {
        const meta = [
            '00:00:01.000 - 00:00:03.000',
            '```code',
            'const v = 1',
            '[[00:00:01.100 - 00:00:01.500]] (0.1, 0.2)',
        ].join('\n')

        const error = captureCompilerError(() => parseMetaChunk(meta, 20))
        expect(error.code).toBe('SYNTAX_UNCLOSED_BLOCK')
        expect(error.line).toBe(21)
    })

    it('throws VALIDATION_ERROR for invalid overlay coordinates', () => {
        const coordinateCases = [
            '[[00:00:01.100 - 00:00:01.500]] (1.5, 0.5)',
            '[[00:00:01.100 - 00:00:01.500]] (NaN, 0.2)',
        ]

        for (const marker of coordinateCases) {
            const meta = ['00:00:01.000 - 00:00:03.000', '```code', 'let x = 1', '```', marker].join('\n')

            const error = captureCompilerError(() => parseMetaChunk(meta, 1))
            expect(error.code).toBe('VALIDATION_ERROR')
        }
    })

    it('throws VALIDATION_ERROR when end timestamp is earlier than start timestamp', () => {
        const { source } = wrapInDoc('00:00:10.000 - 00:00:05.000', '## T\nBody')

        const error = captureCompilerError(() => compileSteps(source))
        expect(error.code).toBe('VALIDATION_ERROR')
        expect(error.message).toContain('End timestamp must be after start timestamp')
    })

    it('throws MATCH_COUNT_MISMATCH when meta and content counts diverge', () => {
        const source = [
            buildStep('00:00:01.000 - 00:00:03.000', '## A\nBody'),
            buildStep('00:00:04.000 - 00:00:06.000', '## B\nBody'),
            '---\n00:00:07.000 - 00:00:09.000\n---',
        ].join('\n')

        const error = captureCompilerError(() => compileSteps(source))
        expect(error.code).toBe('MATCH_COUNT_MISMATCH')
        expect(error.stepIndex).toBe(3)
    })

    it('throws MATCH_COUNT_MISMATCH when content appears consecutively without next meta block', () => {
        const source = [
            '---',
            '00:00:01.000 - 00:00:03.000',
            '---',
            '## A',
            'Body',
            '## B',
            'Body',
        ].join('\n')

        const error = captureCompilerError(() => compileSteps(source))
        expect(error.code).toBe('MATCH_COUNT_MISMATCH')
        expect(error.stepIndex).toBe(2)
    })

    it.each([
        '0:00:01.000 - 00:00:02.000',
        '00:00:01 - 00:00:02.000',
        '24:00:00.000 - 00:00:02.000',
        '00:60:00.000 - 00:00:02.000',
        '00:00:61.000 - 00:00:02.000',
    ])('rejects invalid timestamp formats using table-driven checks: %s', (badRange) => {
        const error = captureCompilerError(() => parseMetaChunk(`${badRange}\n>-ok<-`, 1))
        expect(error.code).toBe('SYNTAX_INVALID_FORMAT')
    })

    it('throws SYNTAX_INVALID_FORMAT when overlay metadata line is missing after code fence', () => {
        const meta = [
            '00:00:01.000 - 00:00:03.000',
            '```code',
            'console.log(1)',
            '```',
        ].join('\n')

        const error = captureCompilerError(() => parseMetaChunk(meta, 30))
        expect(error.code).toBe('SYNTAX_INVALID_FORMAT')
        expect(error.line).toBe(31)
    })

    it('throws SYNTAX_INVALID_FORMAT when overlay marker has full-width brackets', () => {
        const meta = [
            '00:00:01.000 - 00:00:03.000',
            '```code',
            'sample',
            '```',
            '【00:00:01.100 - 00:00:01.500】 (0.1, 0.2)',
        ].join('\n')

        const error = captureCompilerError(() => parseMetaChunk(meta, 100))
        expect(error.code).toBe('SYNTAX_INVALID_FORMAT')
        expect(error.line).toBe(104)
    })

    it('keeps absolute line mapping with comments and blank lines before an invalid range', () => {
        const meta = [
            '// ignored comment',
            '',
            '   ',
            '00:70:00.000 - 00:00:01.000',
        ].join('\n')

        const error = captureCompilerError(() => parseMetaChunk(meta, 200))
        expect(error.code).toBe('SYNTAX_INVALID_FORMAT')
        expect(error.line).toBe(203)
    })

    it('throws SYNTAX_INVALID_FORMAT for content chunks that do not start with ## or ###', () => {
        const error = captureCompilerError(() => parseContentChunk('# Not allowed title\nbody', 77))
        expect(error.code).toBe('SYNTAX_INVALID_FORMAT')
        expect(error.line).toBe(77)
    })
})
