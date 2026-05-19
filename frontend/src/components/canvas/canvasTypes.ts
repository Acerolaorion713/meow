export type CanvasWidgetKey = 'player' | 'tutorial' | 'info' | 'notes' | 'comments'

export type CanvasDropEdge = 'top' | 'bottom' | 'left' | 'right'

export type CanvasPresetKey = 'immersive' | 'follow' | 'doing' | 'reproduce'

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
