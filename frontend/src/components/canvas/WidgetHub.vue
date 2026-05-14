<script setup lang="ts">
import { onBeforeUnmount, ref } from 'vue'

const props = defineProps<{
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  widgets: Record<string, any>
  containerEl?: HTMLElement | null
  hubPos: { x: number; y: number }
}>()

const emit = defineEmits<{
  'toggle-widget': [key: string]
  'reset-widgets': []
  'update:hubPos': [pos: { x: number; y: number }]
}>()

const isOpen = ref(false)
const isDragging = ref(false)
const dragStart = ref({ x: 0, y: 0 })
const hubPosStart = ref({ x: 0, y: 0 })
const hasMoved = ref(false)

const buttons = [
  { key: 'player', label: 'Video', icon: 'mdi-video', colorStart: '#3b82f6', colorEnd: '#2563eb' },
  { key: 'tutorial', label: 'Tutorial', icon: 'mdi-file-document', colorStart: '#8b5cf6', colorEnd: '#7c3aed' },
  { key: 'info', label: 'Info', icon: 'mdi-information', colorStart: '#10b981', colorEnd: '#059669' },
  { key: 'comments', label: 'Chat', icon: 'mdi-message-text', colorStart: '#f59e0b', colorEnd: '#d97706' },
  { key: 'notes', label: 'Notes', icon: 'mdi-notebook-edit', colorStart: '#f43f5e', colorEnd: '#e11d48' },
  { key: 'reset', label: 'Reset', icon: 'mdi-crosshairs-gps', colorStart: '#0ea5e9', colorEnd: '#0284c7', action: 'reset' },
]

const RADIUS = 88
const ANGLES = [-165, -135, -105, -75, -45, -15]

function getButtonStyle(index: number) {
  const rad = ((ANGLES[index] ?? 0) * Math.PI) / 180
  const tx = RADIUS * Math.cos(rad)
  const ty = RADIUS * Math.sin(rad)

  if (!isOpen.value) {
    return {
      transform: `translate(12px, 12px) scale(0.4)`,
      opacity: 0,
      pointerEvents: 'none' as const,
      transitionDelay: `${String((buttons.length - 1 - index) * 0.02)}s`,
    }
  }

  return {
    transform: `translate(${String(tx + 12)}px, ${String(ty + 12)}px) scale(1)`,
    opacity: 1,
    pointerEvents: 'auto' as const,
    transitionDelay: `${String(index * 0.04)}s`,
  }
}

function onHubPointerDown(e: PointerEvent): void {
  if (e.button !== 0) return
  isDragging.value = true
  hasMoved.value = false
  dragStart.value = { x: e.clientX, y: e.clientY }
  hubPosStart.value = { ...props.hubPos }
  document.addEventListener('pointermove', onHubPointerMove)
  document.addEventListener('pointerup', onHubPointerUp)
  e.preventDefault()
}

function onHubPointerMove(e: PointerEvent): void {
  if (!isDragging.value) return
  const dx = e.clientX - dragStart.value.x
  const dy = e.clientY - dragStart.value.y
  if (Math.abs(dx) > 3 || Math.abs(dy) > 3) {
    hasMoved.value = true
  }
  if (!hasMoved.value) return

  let nx = hubPosStart.value.x + dx
  let ny = hubPosStart.value.y + dy
  if (props.containerEl) {
    const rect = props.containerEl.getBoundingClientRect()
    nx = Math.max(-(rect.width / 2 - 32), Math.min(nx, rect.width / 2 - 32))
    ny = Math.max(-(rect.height - 132), Math.min(ny, 68))
  }
  emit('update:hubPos', { x: nx, y: ny })
}

function onHubPointerUp(): void {
  isDragging.value = false
  document.removeEventListener('pointermove', onHubPointerMove)
  document.removeEventListener('pointerup', onHubPointerUp)
}

onBeforeUnmount(() => {
  document.removeEventListener('pointermove', onHubPointerMove)
  document.removeEventListener('pointerup', onHubPointerUp)
})

function onCenterClick(): void {
  if (!hasMoved.value) {
    isOpen.value = !isOpen.value
  }
}
</script>

<template>
  <div class="widget-hub" :class="{ 'widget-hub--dragging': isDragging && hasMoved }" :style="{
    position: 'absolute',
    left: `calc(50% - 32px + ${String(props.hubPos.x)}px)`,
    top: `calc(100% - 100px + ${String(props.hubPos.y)}px)`,
    zIndex: 10000,
    cursor: isDragging && hasMoved ? 'grabbing' : 'grab',
  }">
    <!-- Radial buttons -->
    <div v-for="(btn, i) in buttons" :key="btn.key" class="hub-radial-btn-wrap" :style="{
      position: 'absolute',
      left: 0,
      top: 0,
      transition: 'transform 0.35s cubic-bezier(0.34, 1.56, 0.64, 1), opacity 0.25s ease',
      ...getButtonStyle(i),
    }">
      <div class="hub-btn-group">
        <button class="hub-radial-btn"
          :class="{ 'hub-radial-btn--active': btn.action !== 'reset' && widgets[btn.key]?.isOpen }" :style="btn.action !== 'reset' && widgets[btn.key]?.isOpen
            ? {
              background: `linear-gradient(135deg, ${btn.colorStart}, ${btn.colorEnd})`,
              color: '#fff',
              borderColor: 'rgba(255,255,255,0.4)',
            }
            : {}" @pointerdown.stop
          @click="btn.action === 'reset' ? emit('reset-widgets') : emit('toggle-widget', btn.key)">
          <v-icon :icon="btn.icon" size="18" />
        </button>
        <span class="hub-tooltip">{{ btn.label }}</span>
      </div>
    </div>

    <!-- Center trigger button (draggable, click toggles menu) -->
    <button class="hub-center-btn" @pointerdown="onHubPointerDown" @click="onCenterClick">
      <v-icon icon="mdi-menu" size="24" class="hub-menu-icon" :class="{ 'hub-menu-icon--open': isOpen }" />
    </button>
  </div>
</template>

<style scoped>
.widget-hub {
  pointer-events: auto;
  user-select: none;
  touch-action: none;
}

.hub-center-btn {
  width: 64px;
  height: 64px;
  border-radius: 50%;
  background: #111827;
  color: #fff;
  border: 2px solid rgba(255, 255, 255, 0.1);
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.3);
  position: relative;
  z-index: 10;
  transition: background 0.2s;
}

.hub-center-btn:hover {
  background: #1f2937;
}

.hub-menu-icon {
  transition: transform 0.3s ease;
}

.hub-menu-icon--open {
  transform: rotate(90deg);
}

.hub-radial-btn-wrap {
  pointer-events: auto;
}

.hub-btn-group {
  position: relative;
}

.hub-radial-btn {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 2px solid rgba(var(--v-theme-on-surface), 0.12);
  background: rgba(var(--v-theme-surface), 1);
  color: rgba(var(--v-theme-on-surface), 0.6);
  cursor: pointer;
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.12);
  transition: transform 0.15s;
}

.hub-radial-btn:hover {
  transform: scale(1.1);
}

.hub-tooltip {
  position: absolute;
  top: -28px;
  left: 50%;
  transform: translateX(-50%);
  background: #111827;
  color: #fff;
  font-size: 10px;
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 100px;
  white-space: nowrap;
  pointer-events: none;
  opacity: 0;
  transition: opacity 0.15s;
}

.hub-btn-group:hover .hub-tooltip {
  opacity: 1;
}
</style>
