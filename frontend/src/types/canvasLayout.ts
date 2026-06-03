export type CanvasWidgetKey = 'player' | 'tutorial' | 'info' | 'notes' | 'comments'

export type CanvasDropEdge = 'top' | 'bottom' | 'left' | 'right'

export type CanvasPresetKey = 'immersive' | 'follow' | 'doing' | 'reproduce'

export type CanvasPaneMode = 'pinned' | 'floating'

export type CanvasHubEdge = 'left' | 'right' | 'top' | 'bottom'

export interface CanvasHubPosition {
    edge: CanvasHubEdge
    offset: number
}

export interface CanvasFloatingRect {
    x: number
    y: number
    width: number
    height: number
    zIndex: number
    isMaximized: boolean
    restoreRect: {
        x: number
        y: number
        width: number
        height: number
    } | null
    restoreMode: CanvasPaneMode | null
}

export interface CanvasPaneState {
    id: CanvasWidgetKey
    visible: boolean
    mode: CanvasPaneMode
    floating: CanvasFloatingRect
}

export const canvasWidgetKeys: CanvasWidgetKey[] = ['player', 'tutorial', 'info', 'notes', 'comments']

export const canvasPaneMeta: Record<
    CanvasWidgetKey,
    { title: string; icon: string; dark?: boolean; minWidth: number; minHeight: number }
> = {
    player: { title: 'Video Player', icon: 'mdi-video', dark: true, minWidth: 420, minHeight: 260 },
    tutorial: {
        title: 'Interactive Tutorial',
        icon: 'mdi-file-document-outline',
        minWidth: 360,
        minHeight: 320,
    },
    info: { title: 'Video Info', icon: 'mdi-information-outline', minWidth: 300, minHeight: 180 },
    notes: { title: 'My Notes', icon: 'mdi-notebook-edit-outline', minWidth: 320, minHeight: 260 },
    comments: { title: 'Comments', icon: 'mdi-message-text-outline', minWidth: 320, minHeight: 260 },
}

export type CanvasLayoutNode =
    | {
          type: 'split'
          id: string
          direction: 'horizontal' | 'vertical'
          sizes?: number[]
          children: CanvasLayoutNode[]
      }
    | {
          type: 'window'
          id: string
          windowId: CanvasWidgetKey
      }
