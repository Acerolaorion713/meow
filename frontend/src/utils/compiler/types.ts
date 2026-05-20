export type Timestamp = string

export interface TimeRange {
    start: Timestamp
    end: Timestamp
}

export interface OverlayPosition {
    x: number
    y: number
}

export interface Overlay {
    type: 'code' | 'link'
    content: string
    timeRange: TimeRange
    position?: OverlayPosition
}

export interface Paragraph {
    type: 'text' | 'heading'
    content: string
    timeRange?: TimeRange
}

export interface MetaNode {
    timeRange: TimeRange
    fastTrack?: string
    overlays: Overlay[]
    lineStart: number
}

export interface ContentNode {
    title: string
    paragraphs: Paragraph[]
    lineStart: number
}

export interface StepNode {
    id: string
    meta: MetaNode
    content: ContentNode
}

export interface LexChunk {
    text: string
    lineStart: number
}

export interface LexResult {
    header: string
    metaChunks: LexChunk[]
    contentChunks: LexChunk[]
}

export interface HtmlNode {
    title: string
    meta: Record<string, unknown>
    content: string
    htmlContent?: string
}

export interface TutorialStep {
    id?: string
    title: string
    meta: MetaNode | Record<string, unknown>
    content: string
    htmlContent: string
    briefHtmlContent: string | null
    metaRaw: string
    startMs?: number
    endMs?: number
}
