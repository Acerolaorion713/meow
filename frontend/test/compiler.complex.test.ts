import { describe, expect, it } from 'vitest'

import {
    CompilerError,
    compileSteps,
    lexSource,
    parseContentChunk,
    parseMetaChunk,
    timestampToMilliseconds,
} from '../src/utils/compiler'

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

function formatTimestampFromMs(totalMs: number): string {
    const totalSeconds = Math.floor(totalMs / 1000)
    const milliseconds = totalMs % 1000
    const hours = Math.floor(totalSeconds / 3600)
    const minutes = Math.floor((totalSeconds % 3600) / 60)
    const seconds = totalSeconds % 60
    return `${String(hours).padStart(2, '0')}:${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}.${String(milliseconds).padStart(3, '0')}`
}

describe('compiler complex suite', () => {
    it('compiles 120 mixed steps and keeps meta-content sequential mapping stable', () => {
        const source = Array.from({ length: 120 }, (_, i) => {
            const startMs = i * 1000
            const endMs = startMs + 500
            const startToken = formatTimestampFromMs(startMs)
            const endToken = formatTimestampFromMs(endMs)
            const sec = String(Math.floor(startMs / 1000) % 60).padStart(2, '0')
            const meta = [
                `${startToken} - ${endToken}`,
                i % 3 === 0 ? `>-fast-${i}<-` : '',
                i % 5 === 0
                    ? [
                        '```code',
                        `const idx = ${i};`,
                        '```',
                        `[[00:00:${sec}.100 - 00:00:${sec}.300]] (0.2, 0.8)`,
                    ].join('\n')
                    : '',
            ].filter(Boolean).join('\n')

            const content = [
                `## Step ${i + 1}`,
                `Paragraph-${i}`,
                '',
                i % 4 === 0 ? `### Heading-${i} [[00:00:${sec}.200 - 00:00:${sec}.400]]` : `### Heading-${i}`,
                `Body-${i}`,
            ].join('\n')

            return buildStep(meta, content)
        }).join('\n')

        const steps = compileSteps(source)
        expect(steps).toHaveLength(120)
        expect(steps[0].id).toBe('step-1')
        expect(steps[119].id).toBe('step-120')

        for (let i = 1; i < steps.length; i += 1) {
            expect(steps[i].meta.lineStart).toBeGreaterThan(steps[i - 1].meta.lineStart)
            expect(steps[i].content.lineStart).toBeGreaterThan(steps[i - 1].content.lineStart)
        }

        expect(steps[0].meta.overlays).toHaveLength(1)
        expect(steps[1].meta.overlays).toHaveLength(0)
    })

    it('keeps header as non-step data when header contains fake syntax markers', () => {
        const source = [
            'Project intro line',
            '## fake heading in header',
            '```',
            '> - fake token not delimiter',
            '## still header',
            '```',
            buildStep('00:00:01.000 - 00:00:02.000', '## Real\nBody'),
        ].join('\n')

        const lexed = lexSource(source)
        expect(lexed.header).toContain('fake heading in header')
        expect(lexed.metaChunks).toHaveLength(1)
        expect(lexed.contentChunks).toHaveLength(1)

        const steps = compileSteps(source)
        expect(steps).toHaveLength(1)
        expect(steps[0].content.title).toBe('Real')
    })

    it('parses dense content chunk with markdown table, list, html and trailing timerange', () => {
        const content = [
            '## Dense Chunk',
            '| A | B |',
            '|---|---|',
            '| 1 | 2 |',
            '- item 1',
            '- item 2',
            '<div class="x">html</div>',
            'end [[00:00:03.000 - 00:00:04.000]]',
            '',
            '### Segment Deep [[00:00:04.100 - 00:00:05.100]]',
            'follow-up text',
        ].join('\n')

        const parsed = parseContentChunk(content, 300)
        expect(parsed.title).toBe('Dense Chunk')
        expect(parsed.paragraphs).toHaveLength(3)
        expect(parsed.paragraphs[0].type).toBe('text')
        expect(parsed.paragraphs[0].timeRange).toEqual({
            start: '00:00:03.000',
            end: '00:00:04.000',
        })
        expect(parsed.paragraphs[1].type).toBe('heading')
        expect(parsed.paragraphs[1].timeRange).toEqual({
            start: '00:00:04.100',
            end: '00:00:05.100',
        })
    })

    it('handles fastTrack and multiple overlays with marker lines separated by blanks', () => {
        const meta = [
            '// comment',
            '00:00:10.000 - 00:00:20.000',
            '>-line-a',
            'line-b<-',
            '',
            '```code',
            'alpha()',
            '```',
            '',
            '[[00:00:10.100 - 00:00:10.900]] (0.1, 0.2)',
            '',
            '```link',
            'https://example.org',
            '```',
            '[[00:00:11.000 - 00:00:12.000]] (0.9, 0.3)',
        ].join('\n')

        const node = parseMetaChunk(meta, 20)
        expect(node.fastTrack).toBe('line-a\nline-b')
        expect(node.overlays).toHaveLength(2)
        expect(node.overlays[0].type).toBe('code')
        expect(node.overlays[1].type).toBe('link')
    })

    it.each([
        ['00:00:00.000', 0],
        ['00:00:59.999', 59999],
        ['00:59:59.999', 3599999],
        ['23:59:59.999', 86399999],
    ])('converts timestamp to milliseconds accurately: %s', (input, expected) => {
        expect(timestampToMilliseconds(input)).toBe(expected)
    })

    it('reports line on second step overlay marker format error with absolute mapping', () => {
        const step1 = buildStep('00:00:01.000 - 00:00:02.000', '## A\nBody')
        const badMeta = [
            '00:00:03.000 - 00:00:04.000',
            '```code',
            'x()',
            '```',
            '[[00:00:03.100 - 00:00:03.200] (0.1, 0.1)',
        ].join('\n')
        const step2 = buildStep(badMeta, '## B\nBody')
        const source = [step1, step2].join('\n')

        const expectedLine = source
            .split(/\r?\n/)
            .findIndex((line) => line.includes('[[00:00:03.100 - 00:00:03.200] (0.1, 0.1)')) + 1

        const error = captureCompilerError(() => compileSteps(source))
        expect(error.code).toBe('SYNTAX_INVALID_FORMAT')
        expect(error.line).toBe(expectedLine)
    })

    it('throws validation error for out-of-range coordinates in deep multi-step source', () => {
        const head = Array.from({ length: 80 }, (_, i) => `Header ${i + 1}`).join('\n')
        const step1 = buildStep('00:00:01.000 - 00:00:02.000', '## One\nBody')
        const step2 = buildStep('00:00:03.000 - 00:00:04.000', '## Two\nBody')
        const badMeta = [
            '00:00:05.000 - 00:00:06.000',
            '```code',
            'x = 1',
            '```',
            '[[00:00:05.100 - 00:00:05.300]] (-0.1, 1.1)',
        ].join('\n')
        const step3 = buildStep(badMeta, '## Three\nBody')

        const source = [head, step1, step2, step3].join('\n')

        const error = captureCompilerError(() => compileSteps(source))
        expect(error.code).toBe('VALIDATION_ERROR')
        expect(error.message).toContain('Overlay position must be in [0, 1]')
    })

    it('throws mismatch with correct stepIndex in long sequence when one content block is missing', () => {
        const steps = [
            buildStep('00:00:01.000 - 00:00:02.000', '## A\nBody'),
            buildStep('00:00:03.000 - 00:00:04.000', '## B\nBody'),
            buildStep('00:00:05.000 - 00:00:06.000', '## C\nBody'),
            '---\n00:00:07.000 - 00:00:08.000\n---',
            buildStep('00:00:09.000 - 00:00:10.000', '## E\nBody'),
        ]

        const error = captureCompilerError(() => compileSteps(steps.join('\n')))
        expect(error.code).toBe('MATCH_COUNT_MISMATCH')
        expect(error.stepIndex).toBe(5)
    })

    it('compiles 5000 minimal steps within a broad stress threshold', () => {
        const source = Array.from({ length: 5000 }, (_, i) => {
            const sec = String(i % 60).padStart(2, '0')
            return buildStep(`00:00:${sec}.000 - 00:00:${sec}.001`, `## X${i + 1}\nB`)
        }).join('\n')

        const started = Date.now()
        const steps = compileSteps(source)
        const spent = Date.now() - started

        expect(steps).toHaveLength(5000)
        expect(steps[0].id).toBe('step-1')
        expect(steps[4999].id).toBe('step-5000')
        expect(spent).toBeLessThan(20000)
    })
})
