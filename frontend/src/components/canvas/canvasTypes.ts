export type CanvasWidgetKey = 'player' | 'tutorial' | 'info' | 'notes' | 'comments'

export type CanvasDropEdge = 'top' | 'bottom' | 'left' | 'right'

export type CanvasLayoutNode =
    | {
          type: 'split'
          id: string
          direction: 'horizontal' | 'vertical'
          children: CanvasLayoutNode[]
      }
    | {
          type: 'window'
          id: string
          windowId: CanvasWidgetKey
      }
