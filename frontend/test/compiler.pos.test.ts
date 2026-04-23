import { describe, expect, it } from 'vitest'

import { compileSteps, parseContentChunk, parseMetaChunk, timestampToMilliseconds } from '../src/utils/compiler'

interface WrappedDoc {
    source: string
    metaLineStart: number
    contentLineStart: number
}

function wrapInDoc(meta: string, content: string): WrappedDoc {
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

describe('compiler positive suite', () => {
    it('parses a 400+ lines kitchen sink document with stable ids and overlays', () => {
        const header = Array.from({ length: 350 }, (_, i) => `Header narrative line ${i + 1}.`).join('\n')

        const meta1 = [
            '00:00:01.000 - 00:00:10.500',
            '>-Quick mode line 1',
            'line 2 for quick mode<-',
            '```code',
            'const a = 1',
            '```',
            '[[00:00:01.500 - 00:00:02.300]] (0.1, 0.2)',
            '```link',
            'https://example.com/help',
            '```',
            '[[00:00:02.400 - 00:00:03.900]] (0.2, 0.3)',
            '```code',
            'console.log("overlay-3")',
            '```',
            '[[00:00:04.000 - 00:00:04.800]] (0.3, 0.4)',
            '```code',
            'console.log("overlay-4")',
            '```',
            '[[00:00:05.000 - 00:00:06.000]] (0.4, 0.5)',
            '```code',
            'console.log("overlay-5")',
            '```',
            '[[00:00:06.100 - 00:00:07.000]] (0.6, 0.7)',
        ].join('\n')

        const content1 = [
            '## Step One',
            '### Context Heading',
            '- **Bold item**',
            '  - nested A',
            '  - nested B',
            'Inline formula: $E=mc^2$',
            '<table>',
            '  <tr><th>Name</th><th>Value</th></tr>',
            '  <tr><td>alpha</td><td>42</td></tr>',
            '</table>',
            'This paragraph ends with a timerange [[00:00:02.000 - 00:00:05.000]]',
            '',
            'Second paragraph keeps markdown details.',
        ].join('\n')

        const meta2 = '00:00:11.000 - 00:00:20.000'
        const content2 = ['## Step Two', 'Small body text.', '', '### Follow-up', 'Body after heading.'].join('\n')

        const meta3 = '00:00:21.000 - 00:00:30.000'
        const content3 = '## Step Three\nFinal section.'

        const source = [header, buildStep(meta1, content1), buildStep(meta2, content2), buildStep(meta3, content3)].join('\n')
        expect(source.split(/\r?\n/).length).toBeGreaterThanOrEqual(400)

        const steps = compileSteps(source)
        expect(steps).toHaveLength(3)
        expect(steps.map((step) => step.id)).toEqual(['step-1', 'step-2', 'step-3'])

        expect(steps[0].meta.overlays).toHaveLength(5)
        expect(steps[0].meta.overlays[1].type).toBe('link')
        expect(steps[0].meta.overlays[4].position).toEqual({ x: 0.6, y: 0.7 })

        expect(steps[0].content.paragraphs.some((p) => p.type === 'heading')).toBe(true)
        expect(steps[0].content.paragraphs[0].content).toContain('Context Heading')

        expect(steps[0].meta.fastTrack).toBe('Quick mode line 1\nline 2 for quick mode')
        expect(timestampToMilliseconds(steps[0].meta.timeRange.start)).toBe(1000)
        expect(timestampToMilliseconds(steps[0].meta.timeRange.end)).toBe(10500)
    })

    it('splits paragraphs correctly with 1 blank line and 10 blank lines containing spaces', () => {
        const content = [
            '## Paragraph Rules',
            'Paragraph A.',
            '',
            'Paragraph B.',
            '',
            '   ',
            ' ',
            '',
            '',
            ' ',
            '',
            '   ',
            '',
            '',
            '',
            '### Heading C',
            'Body right after heading without blank line.',
            '',
            '### Heading D',
            '',
            'Paragraph D body.',
        ].join('\n')

        const parsed = parseContentChunk(content, 1)
        expect(parsed.paragraphs).toHaveLength(6)
        expect(parsed.paragraphs.map((p) => p.type)).toEqual([
            'text',
            'text',
            'heading',
            'text',
            'heading',
            'text',
        ])
    })

    it('extracts trailing timestamp without greedily swallowing markdown links', () => {
        const { source } = wrapInDoc(
            '00:00:01.000 - 00:00:03.000',
            '## Regex\n这里有一个链接 [Link](url) 和一个时间戳 [[00:00:01.000 - 00:00:02.000]]',
        )

        const steps = compileSteps(source)
        expect(steps[0].content.paragraphs).toHaveLength(1)
        expect(steps[0].content.paragraphs[0].content).toContain('[Link](url)')
        expect(steps[0].content.paragraphs[0].timeRange).toEqual({
            start: '00:00:01.000',
            end: '00:00:02.000',
        })
    })

    it('returns empty array for empty or blank-only source', () => {
        expect(compileSteps('')).toEqual([])
        expect(compileSteps('   \n\n\t')).toEqual([])
    })

    it('keeps UTF-8 bracket variants as plain text without crashing', () => {
        const { source } = wrapInDoc(
            '00:00:01.000 - 00:00:03.000',
            '## UTF8\n这是一段中文标点【00:00:01.000 - 00:00:02.000】应当被保留。',
        )

        const steps = compileSteps(source)
        expect(steps).toHaveLength(1)
        expect(steps[0].content.paragraphs[0].timeRange).toBeUndefined()
        expect(steps[0].content.paragraphs[0].content).toContain('【00:00:01.000 - 00:00:02.000】')
    })

    it('lexes and compiles 1000 steps within millisecond-level practical threshold', () => {
        const allSteps = Array.from({ length: 1000 }, (_, i) => {
            const second = `${(i % 60).toString().padStart(2, '0')}`
            const meta = `00:00:${second}.000 - 00:00:${second}.500`
            const content = `## S${i + 1}\nBody ${i + 1}`
            return buildStep(meta, content)
        }).join('\n')

        const t0 = Date.now()
        const steps = compileSteps(allSteps)
        const elapsed = Date.now() - t0

        expect(steps).toHaveLength(1000)
        expect(elapsed).toBeLessThan(5000)
    })

    it('parses heading paragraph trailing timerange and keeps title independent', () => {
        const content = [
            '## Main Title',
            '### Segment A [[00:00:02.000 - 00:00:03.000]]',
            'Body A',
            '',
            '### Segment B',
            'Body B [[00:00:03.000 - 00:00:04.000]]',
        ].join('\n')

        const parsed = parseContentChunk(content, 10)
        expect(parsed.title).toBe('Main Title')
        expect(parsed.paragraphs).toHaveLength(4)
        expect(parsed.paragraphs[0]).toEqual({
            type: 'heading',
            content: 'Segment A',
            timeRange: {
                start: '00:00:02.000',
                end: '00:00:03.000',
            },
        })
        expect(parsed.paragraphs[3].timeRange).toEqual({
            start: '00:00:03.000',
            end: '00:00:04.000',
        })
    })

    it('ignores pseudo content markers in header and still starts from first meta delimiter', () => {
        const header = ['Project intro', '## Not a real step before first delimiter', 'More notes'].join('\n')
        const source = [
            header,
            buildStep('00:00:01.000 - 00:00:02.000', '## Real Step\nBody line'),
        ].join('\n')

        const steps = compileSteps(source)
        expect(steps).toHaveLength(1)
        expect(steps[0].content.title).toBe('Real Step')
    })

    it('preserves mixed fastTrack and overlay blocks in the same meta with comments removed', () => {
        const meta = [
            '// Comment line should be ignored',
            '00:00:01.000 - 00:00:08.000',
            '>- compact',
            'mode <-',
            '```code',
            'line 1',
            'line 2',
            '```',
            '[[00:00:02.000 - 00:00:03.000]] (0.15, 0.85)',
        ].join('\n')

        const parsed = parseMetaChunk(meta, 50)
        expect(parsed.fastTrack).toBe('compact\nmode')
        expect(parsed.overlays).toHaveLength(1)
        expect(parsed.overlays[0].content).toBe('line 1\nline 2')
        expect(parsed.overlays[0].position).toEqual({ x: 0.15, y: 0.85 })
    })

    it('compiles 3000 minimal steps as a regression guard for scaling', () => {
        const bigSource = Array.from({ length: 3000 }, (_, i) => {
            const sec = String(i % 60).padStart(2, '0')
            return buildStep(`00:00:${sec}.000 - 00:00:${sec}.001`, `## T${i + 1}\nB${i + 1}`)
        }).join('\n')

        const t0 = Date.now()
        const steps = compileSteps(bigSource)
        const elapsed = Date.now() - t0

        expect(steps).toHaveLength(3000)
        expect(steps[2999].id).toBe('step-3000')
        expect(elapsed).toBeLessThan(10000)
    })
})
