<script setup lang="ts">
import { onBeforeUnmount, ref, computed } from 'vue'

const props = defineProps<{
  orientation: 'horizontal' | 'vertical'
  position: { x: number; y: number }
  length: number
}>()

const emit = defineEmits<{
  'update:split': [delta: number]
}>()

const isDragging = ref(false)
const dragStart = ref({ x: 0, y: 0 })
const barRef = ref<HTMLElement | null>(null)

const barSize = 8

function onPointerDown(e: PointerEvent): void {
  if (e.button !== 0) return
  isDragging.value = true
  dragStart.value = { x: e.clientX, y: e.clientY }

  // Capture pointer for reliable tracking even when mouse leaves the bar
  barRef.value?.setPointerCapture(e.pointerId)

  barRef.value?.addEventListener('pointermove', onPointerMove)
  barRef.value?.addEventListener('pointerup', onPointerUp)
  barRef.value?.addEventListener('lostpointercapture', onPointerUp)

  // Add global defense classes
  document.body.classList.add('is-resizing-widget')

  e.preventDefault()
  e.stopPropagation()
}

function onPointerMove(e: PointerEvent): void {
  if (!isDragging.value) return
  const delta = props.orientation === 'horizontal'
    ? e.clientX - dragStart.value.x
    : e.clientY - dragStart.value.y
  emit('update:split', delta)
  dragStart.value = { x: e.clientX, y: e.clientY }
}

function onPointerUp(): void {
  if (!isDragging.value) return
  isDragging.value = false
  barRef.value?.removeEventListener('pointermove', onPointerMove)
  barRef.value?.removeEventListener('pointerup', onPointerUp)
  barRef.value?.removeEventListener('lostpointercapture', onPointerUp)

  document.body.classList.remove('is-resizing-widget')
}

onBeforeUnmount(() => {
  barRef.value?.removeEventListener('pointermove', onPointerMove)
  barRef.value?.removeEventListener('pointerup', onPointerUp)
  document.body.classList.remove('is-resizing-widget')
})

const style = computed(() => {
  if (props.orientation === 'vertical') {
    return {
      position: 'absolute' as const,
      left: `${props.position.x - barSize / 2}px`,
      top: `${props.position.y}px`,
      width: `${barSize}px`,
      height: `${props.length}px`,
      zIndex: 10001,
      cursor: 'col-resize',
    }
  }
  return {
    position: 'absolute' as const,
    left: `${props.position.x}px`,
    top: `${props.position.y - barSize / 2}px`,
    width: `${props.length}px`,
    height: `${barSize}px`,
    zIndex: 10001,
    cursor: 'row-resize',
  }
})
</script>

<template>
  <div
    ref="barRef"
    class="virtual-resizer"
    :class="{ 'virtual-resizer--dragging': isDragging }"
    :style="style"
    @pointerdown="onPointerDown"
  >
    <div class="virtual-resizer__hit" />
  </div>
</template>

<style scoped>
.virtual-resizer {
  touch-action: none;
  user-select: none;
}

.virtual-resizer__hit {
  width: 100%;
  height: 100%;
  border-radius: 4px;
  background: rgba(var(--v-theme-on-surface), 0.06);
  transition: background 0.15s;
}

.virtual-resizer:hover .virtual-resizer__hit,
.virtual-resizer--dragging .virtual-resizer__hit {
  background: rgb(var(--v-theme-primary));
  opacity: 0.6;
}
</style>
