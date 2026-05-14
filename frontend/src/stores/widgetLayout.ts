import { defineStore } from 'pinia'
import { reactive, watch } from 'vue'

interface Position {
  x: number
  y: number
}

interface Size {
  width: number
  height: number
}

interface WidgetState {
  isOpen: boolean
  z: number
  pos: Position
  size: Size
}

export interface LayoutNode {
  id: string
  type: 'row' | 'column' | 'widget'
  size?: number
  children?: LayoutNode[]
  widgetName?: string
}

// Removed 'bottom' half-screen — user doesn't want top/bottom splits.
// 'top' means maximize (fullscreen).
export type GhostZone =
  | 'left'
  | 'right'
  | 'top'
  | 'left-top'
  | 'left-bottom'
  | 'right-top'
  | 'right-bottom'
  | null

export type WidgetKey = 'player' | 'tutorial' | 'info' | 'comments' | 'notes'

interface WidgetLayout {
  player: WidgetState
  tutorial: WidgetState
  info: WidgetState
  comments: WidgetState
  notes: WidgetState
  hubPos: Position
}

const STORAGE_KEY = 'meow-widget-layout'

function loadLayout(): WidgetLayout | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) return null
    return JSON.parse(raw) as WidgetLayout
  } catch {
    return null
  }
}

function saveLayout(layout: WidgetLayout): void {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(layout))
}

let _nodeIdCounter = 0
export function genNodeId(): string {
  return `node-${String(Date.now())}-${String(++_nodeIdCounter)}`
}

export function findNodeInTree(
  root: LayoutNode | null,
  widgetName: string,
): LayoutNode | null {
  if (!root) return null
  if (root.type === 'widget' && root.widgetName === widgetName) return root

  if (root.children) {
    for (const child of root.children) {
      const found = findNodeInTree(child, widgetName)
      if (found) return found
    }
  }
  return null
}

function collectWidgetNames(root: LayoutNode | null): string[] {
  if (!root) return []
  if (root.type === 'widget') {
    if (root.widgetName && root.widgetName !== '__empty__') return [root.widgetName]
    return []
  }
  if (root.children) {
    return root.children.flatMap((c) => collectWidgetNames(c))
  }
  return []
}

export function isWidgetTiled(
  tree: LayoutNode | null,
  name: string,
): boolean {
  return collectWidgetNames(tree).includes(name)
}

function makeEmptyNode(): LayoutNode {
  return { id: genNodeId(), type: 'widget', widgetName: '__empty__' }
}

function isEmptyNode(n: LayoutNode): boolean {
  return n.type === 'widget' && n.widgetName === '__empty__'
}

// Replace a target node with an empty placeholder, preserving tree structure.
// Used on tear-off so remaining widgets don't expand.
function replaceNodeWithEmpty(root: LayoutNode, targetId: string): LayoutNode {
  if (root.type === 'widget') {
    return root.id === targetId ? makeEmptyNode() : root
  }
  if (!root.children) return root
  return {
    ...root,
    children: root.children.map((c) => replaceNodeWithEmpty(c, targetId)),
  }
}

// Try to insert newNode into a column's children by zone.
// Returns true if the child was a column and we inserted into it.
function tryInsertIntoColumn(
  colChild: LayoutNode,
  newNode: LayoutNode,
  zone: string,
): LayoutNode | null {
  if (colChild.type !== 'column') return null

  const children = [...(colChild.children ?? [])]

  if (zone === 'right-top' || zone === 'left-top') {
    const firstChild = children[0]
    if (firstChild && isEmptyNode(firstChild)) {
      children[0] = newNode
    } else {
      children.unshift(newNode)
    }
  } else if (zone === 'right-bottom' || zone === 'left-bottom') {
    const lastChild = children[children.length - 1]
    if (lastChild && isEmptyNode(lastChild)) {
      children[children.length - 1] = newNode
    } else {
      children.push(newNode)
    }
  } else {
    return null
  }

  return { ...colChild, children }
}

// Try to insert newNode into a row's children by zone.
function tryInsertIntoRow(
  rowChild: LayoutNode,
  newNode: LayoutNode,
  zone: string,
): LayoutNode | null {
  if (rowChild.type !== 'row') return null

  const children = [...(rowChild.children ?? [])]

  if (zone === 'left-top' || zone === 'left-bottom') {
    const firstChild = children[0]
    if (firstChild && isEmptyNode(firstChild)) {
      children[0] = newNode
    } else {
      children.unshift(newNode)
    }
  } else if (zone === 'right-top' || zone === 'right-bottom') {
    const lastChild = children[children.length - 1]
    if (lastChild && isEmptyNode(lastChild)) {
      children[children.length - 1] = newNode
    } else {
      children.push(newNode)
    }
  } else {
    return null
  }

  return { ...rowChild, children }
}

export function insertIntoTree(
  tree: LayoutNode | null,
  newNode: LayoutNode,
  zone: string,
): LayoutNode {
  if (!tree) {
    // Empty tree: create a layout where the widget occupies the snapped area
    // and the rest is empty placeholder. Assign explicit sizes so proportions stick.
    if (zone === 'left') {
      return {
        id: genNodeId(), type: 'row',
        children: [
          { ...newNode, size: 50 },
          { ...makeEmptyNode(), size: 50 },
        ],
      }
    }
    if (zone === 'right') {
      return {
        id: genNodeId(), type: 'row',
        children: [
          { ...makeEmptyNode(), size: 50 },
          { ...newNode, size: 50 },
        ],
      }
    }
    if (zone === 'left-top') {
      return {
        id: genNodeId(), type: 'row',
        children: [
          { id: genNodeId(), type: 'column', size: 50, children: [{ ...newNode, size: 50 }, { ...makeEmptyNode(), size: 50 }] },
          { ...makeEmptyNode(), size: 50 },
        ],
      }
    }
    if (zone === 'left-bottom') {
      return {
        id: genNodeId(), type: 'row',
        children: [
          { id: genNodeId(), type: 'column', size: 50, children: [{ ...makeEmptyNode(), size: 50 }, { ...newNode, size: 50 }] },
          { ...makeEmptyNode(), size: 50 },
        ],
      }
    }
    if (zone === 'right-top') {
      return {
        id: genNodeId(), type: 'row',
        children: [
          { ...makeEmptyNode(), size: 50 },
          { id: genNodeId(), type: 'column', size: 50, children: [{ ...newNode, size: 50 }, { ...makeEmptyNode(), size: 50 }] },
        ],
      }
    }
    if (zone === 'right-bottom') {
      return {
        id: genNodeId(), type: 'row',
        children: [
          { ...makeEmptyNode(), size: 50 },
          { id: genNodeId(), type: 'column', size: 50, children: [{ ...makeEmptyNode(), size: 50 }, { ...newNode, size: 50 }] },
        ],
      }
    }
    // 'top' (maximize) or unknown: fullscreen root
    return newNode
  }

  if (tree.type === 'widget') {
    // Single widget root — split it with the new node, assign 50/50 sizes
    if (zone === 'left') {
      return { id: genNodeId(), type: 'row', children: [{ ...newNode, size: 50 }, { ...tree, size: 50 }] }
    }
    if (zone === 'right') {
      return { id: genNodeId(), type: 'row', children: [{ ...tree, size: 50 }, { ...newNode, size: 50 }] }
    }
    if (zone === 'top') {
      // 'top' always means fullscreen: new widget replaces tree as root
      return newNode
    }
    if (zone.startsWith('left')) {
      return { id: genNodeId(), type: 'row', children: [{ ...newNode, size: 50 }, { ...tree, size: 50 }] }
    }
    // right-top, right-bottom
    return { id: genNodeId(), type: 'row', children: [{ ...tree, size: 50 }, { ...newNode, size: 50 }] }
  }

  if (tree.type === 'row') {
    const children = [...(tree.children ?? [])]

    // Replace empty placeholders when available — preserve size so proportions stick
    const first = children[0]
    if ((zone === 'left' || zone === 'left-top' || zone === 'left-bottom') && first && isEmptyNode(first)) {
      children[0] = { ...newNode, size: first.size ?? 50 }
      return { ...tree, children }
    }
    const last = children[children.length - 1]
    if ((zone === 'right' || zone === 'right-top' || zone === 'right-bottom') && last && isEmptyNode(last)) {
      children[children.length - 1] = { ...newNode, size: last.size ?? 50 }
      return { ...tree, children }
    }

    if (zone === 'left') {
      children.unshift({ ...newNode, size: 50 })
    } else if (zone === 'left-top') {
      const leftmost = children.shift()
      if (leftmost?.type === 'column') {
        const colChildren = [...(leftmost.children ?? [])]
        const colFirst = colChildren[0]
        if (colFirst && isEmptyNode(colFirst)) {
          colChildren[0] = { ...newNode, size: colFirst.size ?? 50 }
        } else {
          colChildren.unshift({ ...newNode, size: 50 })
        }
        children.unshift({ ...leftmost, children: colChildren })
      } else if (leftmost) {
        children.unshift({
          id: genNodeId(), type: 'column', size: leftmost.size ?? 50,
          children: [{ ...newNode, size: 50 }, { ...leftmost, size: 50 }],
        })
      } else {
        children.unshift({ ...newNode, size: 50 })
      }
    } else if (zone === 'left-bottom') {
      const leftmost = children.shift()
      if (leftmost?.type === 'column') {
        const colChildren = [...(leftmost.children ?? [])]
        const colLast = colChildren[colChildren.length - 1]
        if (colLast && isEmptyNode(colLast)) {
          colChildren[colChildren.length - 1] = { ...newNode, size: colLast.size ?? 50 }
        } else {
          colChildren.push({ ...newNode, size: 50 })
        }
        children.unshift({ ...leftmost, children: colChildren })
      } else if (leftmost) {
        children.unshift({
          id: genNodeId(), type: 'column', size: leftmost.size ?? 50,
          children: [{ ...leftmost, size: 50 }, { ...newNode, size: 50 }],
        })
      } else {
        children.unshift({ ...newNode, size: 50 })
      }
    } else if (zone === 'right') {
      children.push({ ...newNode, size: 50 })
    } else if (zone === 'right-top') {
      const rightmost = children.pop()
      if (rightmost?.type === 'column') {
        const colChildren = [...(rightmost.children ?? [])]
        const colFirst = colChildren[0]
        if (colFirst && isEmptyNode(colFirst)) {
          colChildren[0] = { ...newNode, size: colFirst.size ?? 50 }
        } else {
          colChildren.unshift({ ...newNode, size: 50 })
        }
        children.push({ ...rightmost, children: colChildren })
      } else if (rightmost) {
        children.push({
          id: genNodeId(), type: 'column', size: rightmost.size ?? 50,
          children: [{ ...newNode, size: 50 }, { ...rightmost, size: 50 }],
        })
      } else {
        children.push({ ...newNode, size: 50 })
      }
    } else if (zone === 'right-bottom') {
      const rightmost = children.pop()
      if (rightmost?.type === 'column') {
        const colChildren = [...(rightmost.children ?? [])]
        const colLast = colChildren[colChildren.length - 1]
        if (colLast && isEmptyNode(colLast)) {
          colChildren[colChildren.length - 1] = { ...newNode, size: colLast.size ?? 50 }
        } else {
          colChildren.push({ ...newNode, size: 50 })
        }
        children.push({ ...rightmost, children: colChildren })
      } else if (rightmost) {
        children.push({
          id: genNodeId(), type: 'column', size: rightmost.size ?? 50,
          children: [{ ...rightmost, size: 50 }, { ...newNode, size: 50 }],
        })
      } else {
        children.push({ ...newNode, size: 50 })
      }
    } else if (zone === 'top') {
      // 'top' in row context: wrap entire row as the bottom child of a column
      return { id: genNodeId(), type: 'column', children: [{ ...newNode, size: 50 }, { ...tree, size: 50 }] }
    }
    return { ...tree, children }
  }

  // tree.type is column here.
  {
    const children = [...(tree.children ?? [])]

    // Replace empty placeholders — preserve size
    const first = children[0]
    if ((zone === 'top' || zone === 'left-top' || zone === 'right-top') && first && isEmptyNode(first)) {
      children[0] = { ...newNode, size: first.size ?? 50 }
      return { ...tree, children }
    }
    const last = children[children.length - 1]
    if ((zone === 'left-bottom' || zone === 'right-bottom') && last && isEmptyNode(last)) {
      children[children.length - 1] = { ...newNode, size: last.size ?? 50 }
      return { ...tree, children }
    }

    if (zone === 'top') {
      children.unshift({ ...newNode, size: 50 })
    } else if (zone === 'left-top') {
      const topmost = children.shift()
      if (topmost?.type === 'row') {
        const rowChildren = [...(topmost.children ?? [])]
        rowChildren.unshift({ ...newNode, size: 50 })
        children.unshift({ ...topmost, children: rowChildren })
      } else if (topmost) {
        children.unshift({
          id: genNodeId(), type: 'row', size: topmost.size ?? 50,
          children: [{ ...newNode, size: 50 }, { ...topmost, size: 50 }],
        })
      } else {
        children.unshift({ ...newNode, size: 50 })
      }
    } else if (zone === 'right-top') {
      const topmost = children.shift()
      if (topmost?.type === 'row') {
        const rowChildren = [...(topmost.children ?? [])]
        rowChildren.push({ ...newNode, size: 50 })
        children.unshift({ ...topmost, children: rowChildren })
      } else if (topmost) {
        children.unshift({
          id: genNodeId(), type: 'row', size: topmost.size ?? 50,
          children: [{ ...topmost, size: 50 }, { ...newNode, size: 50 }],
        })
      } else {
        children.unshift({ ...newNode, size: 50 })
      }
    } else if (zone === 'left-bottom') {
      const bottommost = children.pop()
      if (bottommost?.type === 'row') {
        const rowChildren = [...(bottommost.children ?? [])]
        rowChildren.unshift({ ...newNode, size: 50 })
        children.push({ ...bottommost, children: rowChildren })
      } else if (bottommost) {
        children.push({
          id: genNodeId(), type: 'row', size: bottommost.size ?? 50,
          children: [{ ...newNode, size: 50 }, { ...bottommost, size: 50 }],
        })
      } else {
        children.push({ ...newNode, size: 50 })
      }
    } else if (zone === 'right-bottom') {
      const bottommost = children.pop()
      if (bottommost?.type === 'row') {
        const rowChildren = [...(bottommost.children ?? [])]
        rowChildren.push({ ...newNode, size: 50 })
        children.push({ ...bottommost, children: rowChildren })
      } else if (bottommost) {
        children.push({
          id: genNodeId(), type: 'row', size: bottommost.size ?? 50,
          children: [{ ...bottommost, size: 50 }, { ...newNode, size: 50 }],
        })
      } else {
        children.push({ ...newNode, size: 50 })
      }
    } else if (zone === 'left') {
      return { id: genNodeId(), type: 'row', children: [{ ...newNode, size: 50 }, { ...tree, size: 50 }] }
    } else if (zone === 'right') {
      return { id: genNodeId(), type: 'row', children: [{ ...tree, size: 50 }, { ...newNode, size: 50 }] }
    }
    return { ...tree, children }
  }

  return tree
}

export const useWidgetLayoutStore = defineStore('widgetLayout', () => {
  const stored = loadLayout()

  const widgets = reactive<WidgetLayout>(
    stored ?? {
      player: { isOpen: true, z: 10, pos: { x: 0, y: 0 }, size: { width: 640, height: 404 } },
      tutorial: { isOpen: true, z: 11, pos: { x: 0, y: 0 }, size: { width: 360, height: 600 } },
      info: { isOpen: false, z: 10, pos: { x: 0, y: 0 }, size: { width: 640, height: 300 } },
      comments: { isOpen: false, z: 10, pos: { x: 0, y: 0 }, size: { width: 360, height: 400 } },
      notes: { isOpen: false, z: 10, pos: { x: 0, y: 0 }, size: { width: 680, height: 380 } },
      hubPos: { x: 0, y: 0 },
    },
  )

  const tilingTree = reactive<{ root: LayoutNode | null }>({ root: null })

  const ghostZone = reactive<{ zone: GhostZone }>({ zone: null })

  let saveTimer: ReturnType<typeof setTimeout> | null = null

  function scheduleSave(): void {
    if (saveTimer) clearTimeout(saveTimer)
    saveTimer = setTimeout(() => {
      saveLayout({ ...widgets })
    }, 300)
  }

  watch(
    () => ({
      player: { ...widgets.player },
      tutorial: { ...widgets.tutorial },
      info: { ...widgets.info },
      comments: { ...widgets.comments },
      notes: { ...widgets.notes },
      hubPos: { ...widgets.hubPos },
    }),
    () => {
      scheduleSave()
    },
    { deep: true },
  )

  function checkTiled(name: string): boolean {
    return isWidgetTiled(tilingTree.root, name)
  }

  function setGhostZone(zone: GhostZone): void {
    ghostZone.zone = zone
  }

  function snapToTiling(widgetName: string, zone: GhostZone): void {
    if (!zone) return
    const newNode: LayoutNode = {
      id: genNodeId(),
      type: 'widget',
      widgetName,
    }
    tilingTree.root = insertIntoTree(tilingTree.root, newNode, zone)
    ghostZone.zone = null
  }

  // Tear off: replace the widget node with an empty placeholder
  // so remaining widgets keep their positions and sizes unchanged.
  function tearOff(widgetName: string): void {
    if (!tilingTree.root) return
    const target = findNodeInTree(tilingTree.root, widgetName)
    if (!target) return
    tilingTree.root = replaceNodeWithEmpty(tilingTree.root, target.id)

    // If the entire tree is now only empty nodes, clear it.
    if (collectWidgetNames(tilingTree.root).length === 0) {
      tilingTree.root = null
    }
  }

  function closeWidget(name: WidgetKey): void {
    if (checkTiled(name)) {
      tearOff(name)
    }
    widgets[name].isOpen = false
  }

  function openWidget(name: WidgetKey): void {
    widgets[name].isOpen = true
  }

  return {
    widgets,
    tilingTree,
    ghostZone,
    checkTiled,
    setGhostZone,
    snapToTiling,
    tearOff,
    closeWidget,
    openWidget,
    saveLayout: scheduleSave,
  }
})
