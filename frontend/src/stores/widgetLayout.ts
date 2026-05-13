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

export type SnapMode = 'maximize' | 'left-half' | 'right-half' | 'tl-quarter' | 'tr-quarter' | 'bl-quarter' | 'br-quarter' | null

interface WidgetState {
  isOpen: boolean
  z: number
  pos: Position
  size: Size
  snapped: SnapMode
  restoreSize: Size | null
}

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

export const useWidgetLayoutStore = defineStore('widgetLayout', () => {
  const stored = loadLayout()

  const widgets = reactive<WidgetLayout>(
    stored || {
      player: { isOpen: true, z: 10, pos: { x: 0, y: 0 }, size: { width: 640, height: 404 }, snapped: null, restoreSize: null },
      tutorial: { isOpen: true, z: 11, pos: { x: 0, y: 0 }, size: { width: 360, height: 600 }, snapped: null, restoreSize: null },
      info: { isOpen: false, z: 10, pos: { x: 0, y: 0 }, size: { width: 640, height: 300 }, snapped: null, restoreSize: null },
      comments: { isOpen: false, z: 10, pos: { x: 0, y: 0 }, size: { width: 360, height: 400 }, snapped: null, restoreSize: null },
      notes: { isOpen: false, z: 10, pos: { x: 0, y: 0 }, size: { width: 680, height: 380 }, snapped: null, restoreSize: null },
      hubPos: { x: 0, y: 0 },
    },
  )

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
    () => scheduleSave(),
    { deep: true },
  )

  return { widgets, saveLayout: scheduleSave }
})
