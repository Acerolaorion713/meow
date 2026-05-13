<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { videos } from '@/data/videos'
import { useWidgetLayoutStore, type SnapMode } from '@/stores/widgetLayout'
import tutorialSource from '@/assets/testMd.md?raw'
import FloatingWidget from '@/components/watch/FloatingWidget.vue'
import VirtualResizer from '@/components/watch/VirtualResizer.vue'
import WidgetHub from '@/components/watch/WidgetHub.vue'
import WatchVideoPlayer from '@/components/watch/WatchVideoPlayer.vue'
import WatchTutorial from '@/components/watch/WatchTutorial.vue'
import WatchInfo from '@/components/watch/WatchInfo.vue'
import WatchComments from '@/components/watch/WatchComments.vue'
import WatchNotes from '@/components/watch/WatchNotes.vue'

type WidgetKey = 'player' | 'tutorial' | 'info' | 'comments' | 'notes'

interface WidgetState {
  isOpen: boolean
  z: number
  pos: { x: number; y: number }
  size: { width: number; height: number }
  snapped: SnapMode
  restoreSize: { width: number; height: number } | null
}

interface SnapTarget {
  x: number
  y: number
  width: number
  height: number
  label: string
}

interface TileGroup {
  type: 'h-split' | 'v-split'
  keyA: WidgetKey
  keyB: WidgetKey
  barX: number
  barY: number
  barLen: number
  splitPos: number
}

const route = useRoute()
const videoId = computed(() => (route.params.id as string) || 'v1')
const video = computed(() => videos.find((v) => v.id === videoId.value) ?? videos[0]!)

const layoutStore = useWidgetLayoutStore()
const widgets = layoutStore.widgets

const workspaceRef = ref<HTMLElement | null>(null)
const topZ = ref(20)

// ---- Smart tiling: anti-overlap rules ----

const SLOT_HIERARCHY: Record<string, string[]> = {
  maximize: ['left-half', 'right-half', 'tl-quarter', 'tr-quarter', 'bl-quarter', 'br-quarter'],
  'left-half': ['tl-quarter', 'bl-quarter'],
  'right-half': ['tr-quarter', 'br-quarter'],
  'tl-quarter': [],
  'tr-quarter': [],
  'bl-quarter': [],
  'br-quarter': [],
}

const SLOT_SUPERSET: Record<string, string[]> = {
  maximize: [],
  'left-half': ['maximize'],
  'right-half': ['maximize'],
  'tl-quarter': ['maximize', 'left-half'],
  'tr-quarter': ['maximize', 'right-half'],
  'bl-quarter': ['maximize', 'left-half'],
  'br-quarter': ['maximize', 'right-half'],
}

function resolveSlotConflict(newKey: WidgetKey, newSlot: string): void {
  const keys: WidgetKey[] = ['player', 'tutorial', 'info', 'comments', 'notes']

  for (const key of keys) {
    if (key === newKey) continue
    const w = widgets[key]
    if (!w.isOpen || !w.snapped) continue

    const existingSlot = w.snapped

    // Same exact slot — unsnap the existing widget
    if (existingSlot === newSlot) {
      w.snapped = null
      continue
    }

    // New slot is a superset of existing → unsnap existing
    if (SLOT_HIERARCHY[newSlot]?.includes(existingSlot)) {
      w.snapped = null
      continue
    }

    // Existing slot is a superset of new → reduce existing
    if (SLOT_SUPERSET[newSlot]?.includes(existingSlot)) {
      reduceSnappedWidget(key as WidgetKey, existingSlot, newSlot)
    }
  }
}

function reduceSnappedWidget(key: WidgetKey, currentSlot: string, takenSlot: string): void {
  const w = widgets[key]
  const containerW = workspaceRef.value?.getBoundingClientRect().width ?? window.innerWidth
  const containerH = workspaceRef.value?.getBoundingClientRect().height ?? (window.innerHeight - 64)

  if (currentSlot === 'maximize') {
    if (takenSlot.startsWith('tl') || takenSlot.startsWith('bl')) {
      // Maximize → reduce to right-half
      w.pos = { x: Math.floor(containerW / 2), y: 0 }
      w.size = { width: Math.ceil(containerW / 2), height: containerH }
      w.snapped = 'right-half'
    } else {
      // Maximize → reduce to left-half
      w.pos = { x: 0, y: 0 }
      w.size = { width: Math.floor(containerW / 2), height: containerH }
      w.snapped = 'left-half'
    }
  } else if (currentSlot === 'left-half') {
    if (takenSlot === 'tl-quarter') {
      w.pos = { x: 0, y: Math.floor(containerH / 2) }
      w.size = { width: Math.floor(containerW / 2), height: Math.ceil(containerH / 2) }
      w.snapped = 'bl-quarter'
    } else if (takenSlot === 'bl-quarter') {
      w.pos = { x: 0, y: 0 }
      w.size = { width: Math.floor(containerW / 2), height: Math.floor(containerH / 2) }
      w.snapped = 'tl-quarter'
    }
  } else if (currentSlot === 'right-half') {
    if (takenSlot === 'tr-quarter') {
      w.pos = { x: Math.floor(containerW / 2), y: Math.floor(containerH / 2) }
      w.size = { width: Math.ceil(containerW / 2), height: Math.ceil(containerH / 2) }
      w.snapped = 'br-quarter'
    } else if (takenSlot === 'br-quarter') {
      w.pos = { x: Math.floor(containerW / 2), y: 0 }
      w.size = { width: Math.ceil(containerW / 2), height: Math.floor(containerH / 2) }
      w.snapped = 'tr-quarter'
    }
  }
}

// ---- Tile group detection ----

const tileGroups = computed<TileGroup[]>(() => {
  const groups: TileGroup[] = []
  const wKeys: WidgetKey[] = ['player', 'tutorial', 'info', 'comments', 'notes']
  const snappedWidgets = wKeys
    .map((k) => ({ key: k, w: widgets[k] }))
    .filter(({ w }) => w.isOpen && w.snapped)

  for (let i = 0; i < snappedWidgets.length; i++) {
    for (let j = i + 1; j < snappedWidgets.length; j++) {
      const a = snappedWidgets[i]
      const b = snappedWidgets[j]
      if (!a || !b) continue

      const aRight = a.w.pos.x + a.w.size.width
      const aBottom = a.w.pos.y + a.w.size.height
      const bRight = b.w.pos.x + b.w.size.width
      const bBottom = b.w.pos.y + b.w.size.height

      // Horizontal split: A's right edge === B's left edge
      if (Math.abs(aRight - b.w.pos.x) < 2 && overlap1D(a.w.pos.y, aBottom, b.w.pos.y, bBottom) > 0) {
        const overlapLen = overlap1D(a.w.pos.y, aBottom, b.w.pos.y, bBottom)
        groups.push({
          type: 'h-split',
          keyA: a.key,
          keyB: b.key,
          barX: aRight,
          barY: Math.max(a.w.pos.y, b.w.pos.y),
          barLen: overlapLen,
          splitPos: aRight,
        })
      }
      // Horizontal split: B's right edge === A's left edge
      else if (Math.abs(bRight - a.w.pos.x) < 2 && overlap1D(a.w.pos.y, aBottom, b.w.pos.y, bBottom) > 0) {
        const overlapLen = overlap1D(a.w.pos.y, aBottom, b.w.pos.y, bBottom)
        groups.push({
          type: 'h-split',
          keyA: b.key,
          keyB: a.key,
          barX: bRight,
          barY: Math.max(a.w.pos.y, b.w.pos.y),
          barLen: overlapLen,
          splitPos: bRight,
        })
      }
      // Vertical split: A's bottom edge === B's top edge
      else if (Math.abs(aBottom - b.w.pos.y) < 2 && overlap1D(a.w.pos.x, aRight, b.w.pos.x, bRight) > 0) {
        const overlapLen = overlap1D(a.w.pos.x, aRight, b.w.pos.x, bRight)
        groups.push({
          type: 'v-split',
          keyA: a.key,
          keyB: b.key,
          barX: Math.max(a.w.pos.x, b.w.pos.x),
          barY: aBottom,
          barLen: overlapLen,
          splitPos: aBottom,
        })
      }
      // Vertical split: B's bottom edge === A's top edge
      else if (Math.abs(bBottom - a.w.pos.y) < 2 && overlap1D(a.w.pos.x, aRight, b.w.pos.x, bRight) > 0) {
        const overlapLen = overlap1D(a.w.pos.x, aRight, b.w.pos.x, bRight)
        groups.push({
          type: 'v-split',
          keyA: b.key,
          keyB: a.key,
          barX: Math.max(a.w.pos.x, b.w.pos.x),
          barY: bBottom,
          barLen: overlapLen,
          splitPos: bBottom,
        })
      }
    }
  }
  return groups
})

function overlap1D(a0: number, a1: number, b0: number, b1: number): number {
  const start = Math.max(a0, b0)
  const end = Math.min(a1, b1)
  return Math.max(0, end - start)
}

function handleResizerDelta(group: TileGroup, delta: number): void {
  const wa = widgets[group.keyA]
  const wb = widgets[group.keyB]
  if (!wa || !wb) return

  if (group.type === 'h-split') {
    const minW = 160
    const newSplit = group.splitPos + delta
    const totalStart = Math.min(wa.pos.x, wb.pos.x)
    const totalEnd = Math.max(wa.pos.x + wa.size.width, wb.pos.x + wb.size.width)
    // Clamp
    const clamped = Math.max(totalStart + minW, Math.min(newSplit, totalEnd - minW))

    // A is on the left, B on the right
    if (wa.pos.x < wb.pos.x) {
      wa.size = { width: clamped - wa.pos.x, height: wa.size.height }
      wb.pos = { x: clamped, y: wb.pos.y }
      wb.size = { width: totalEnd - clamped, height: wb.size.height }
    } else {
      wb.size = { width: clamped - wb.pos.x, height: wb.size.height }
      wa.pos = { x: clamped, y: wa.pos.y }
      wa.size = { width: totalEnd - clamped, height: wa.size.height }
    }
  } else {
    const minH = 120
    const newSplit = group.splitPos + delta
    const totalTop = Math.min(wa.pos.y, wb.pos.y)
    const totalBottom = Math.max(wa.pos.y + wa.size.height, wb.pos.y + wb.size.height)
    const clamped = Math.max(totalTop + minH, Math.min(newSplit, totalBottom - minH))

    if (wa.pos.y < wb.pos.y) {
      wa.size = { width: wa.size.width, height: clamped - wa.pos.y }
      wb.pos = { x: wb.pos.x, y: clamped }
      wb.size = { width: wb.size.width, height: totalBottom - clamped }
    } else {
      wb.size = { width: wb.size.width, height: clamped - wb.pos.y }
      wa.pos = { x: wa.pos.x, y: clamped }
      wa.size = { width: wa.size.width, height: totalBottom - clamped }
    }
  }
}

// ---- Computed defaults ----
function calcDefaultWidgets() {
  const vw = window.innerWidth
  const vh = window.innerHeight - 64
  const M = 8
  const G = 8
  const TUT_W = 360
  const TITLE_BAR = 44

  const availW = vw - TUT_W - G - M * 2
  const playerW = Math.max(400, Math.round(availW * 0.78))
  const playerH = Math.round(playerW * 9) / 16 + TITLE_BAR
  const playerY = Math.max(M, Math.round((vh - playerH) / 2))
  const tutH = Math.min(playerH, Math.round(vh * 0.82))

  const notesW = Math.min(680, vw - 16)
  const notesH = Math.min(380, vh - 16)
  const notesX = Math.max(0, Math.floor((vw - notesW) / 2))
  const notesY = Math.max(0, Math.floor((vh - notesH) / 2))

  return {
    player: { isOpen: true, z: 10, pos: { x: M, y: playerY }, size: { width: playerW, height: playerH }, snapped: null as SnapMode, restoreSize: null },
    tutorial: { isOpen: true, z: 11, pos: { x: M + playerW + G, y: M }, size: { width: TUT_W, height: tutH }, snapped: null as SnapMode, restoreSize: null },
    info: { isOpen: false, z: 10, pos: { x: M, y: Math.min(playerY + playerH + G, vh - 300) }, size: { width: playerW, height: 300 }, snapped: null as SnapMode, restoreSize: null },
    comments: { isOpen: false, z: 10, pos: { x: M + playerW + G, y: Math.min(M + tutH + G, vh - 400) }, size: { width: TUT_W, height: 400 }, snapped: null as SnapMode, restoreSize: null },
    notes: { isOpen: false, z: 10, pos: { x: notesX, y: notesY }, size: { width: notesW, height: notesH }, snapped: null as SnapMode, restoreSize: null },
  }
}

onMounted(() => {
  if (!localStorage.getItem('meow-widget-layout')) {
    Object.assign(widgets, calcDefaultWidgets())
  }
})

// ---- Z-index ----
function focusWidget(key: WidgetKey): void {
  topZ.value += 1
  widgets[key].z = topZ.value
}

function toggleWidget(key: WidgetKey): void {
  const w = widgets[key]
  if (!w.isOpen) {
    topZ.value += 1
    w.z = topZ.value
  }
  w.isOpen = !w.isOpen
}

// ---- Snap handler ----
function handleSnap(key: WidgetKey, target: SnapTarget): void {
  resolveSlotConflict(key, target.label)
  widgets[key].snapped = target.label
}

// ---- Playback state ----
const currentTime = ref(0)
const isPlaying = ref(false)
const duration = ref(0)
const activePage = ref(1)
const tldrMode = ref(false)

function seekTo(time: number): void { currentTime.value = time }
function startPlaying(): void { isPlaying.value = true }
</script>

<template>
  <div ref="workspaceRef" class="watch-workspace">
    <!-- Floating Widgets -->
    <FloatingWidget
      v-for="key in (['player','tutorial','info','comments','notes'] as WidgetKey[])"
      :key="key"
      v-show="widgets[key].isOpen"
      :position="widgets[key].pos"
      :size="widgets[key].size"
      :z-index="widgets[key].z"
      :title="{
        player:'Video Player', tutorial:'Interactive Tutorial', info:'Video Information',
        comments:'Discussion', notes:'My Notes'
      }[key]"
      :icon="{
        player:'mdi-video', tutorial:'mdi-file-document', info:'mdi-information',
        comments:'mdi-message-text', notes:'mdi-notebook-edit'
      }[key]"
      :dark-header="key === 'player'"
      :min-width="{ player:360, tutorial:320, info:340, comments:320, notes:320 }[key]"
      :min-height="{ player:240, tutorial:300, info:200, comments:280, notes:260 }[key]"
      :container-el="workspaceRef"
      :widget-key="key"
      :snapped="widgets[key].snapped"
      :restore-size="widgets[key].restoreSize"
      @update:position="widgets[key].pos = $event"
      @update:size="widgets[key].size = $event"
      @update:snapped="widgets[key].snapped = $event"
      @update:restore-size="widgets[key].restoreSize = $event"
      @focus="focusWidget(key)"
      @close="toggleWidget(key)"
      @snap="handleSnap(key, $event)"
    >
      <WatchVideoPlayer
        v-if="key === 'player'"
        :current-time="currentTime" :is-playing="isPlaying" :duration="duration"
        @update:current-time="currentTime = $event"
        @update:is-playing="isPlaying = $event"
        @update:duration="duration = $event"
      />
      <WatchTutorial
        v-else-if="key === 'tutorial'"
        :source="tutorialSource" :current-time="currentTime" :is-playing="isPlaying"
        :active-page="activePage" :tldr-mode="tldrMode"
        @update:active-page="activePage = $event"
        @update:tldr-mode="tldrMode = $event"
        @seek="seekTo" @play="startPlaying"
      />
      <WatchInfo v-else-if="key === 'info'" :video="video" />
      <WatchComments v-else-if="key === 'comments'" />
      <WatchNotes v-else-if="key === 'notes'" />
    </FloatingWidget>

    <!-- Virtual Resizer bars for tiled pairs -->
    <VirtualResizer
      v-for="(group, i) in tileGroups"
      :key="`vr-${group.keyA}-${group.keyB}-${i}`"
      :orientation="group.type === 'h-split' ? 'vertical' : 'horizontal'"
      :position="{ x: group.barX, y: group.barY }"
      :length="group.barLen"
      @update:split="handleResizerDelta(group, $event)"
    />

    <!-- Widget Hub -->
    <WidgetHub
      :widgets="widgets"
      :container-el="workspaceRef"
      :hub-pos="layoutStore.widgets.hubPos"
      @toggle-widget="toggleWidget($event as WidgetKey)"
      @update:hub-pos="layoutStore.widgets.hubPos = $event"
    />
  </div>
</template>

<style scoped>
.watch-workspace {
  position: relative;
  width: 100%;
  height: 100%;
  overflow: hidden;
  background-color: rgb(var(--v-theme-background));
  background-image: radial-gradient(rgba(var(--v-theme-on-surface), 0.12) 1px, transparent 1px);
  background-size: 28px 28px;
}
</style>
