<script setup lang="ts">
import FloatingPaneWrapper from './FloatingPaneWrapper.vue'
import type { CanvasFloatingRect, CanvasPaneState, CanvasWidgetKey } from '@/types/canvasLayout'

defineProps<{
    panes: CanvasPaneState[]
    bounds: { left: number; top: number; right: number; bottom: number }
}>()

const emit = defineEmits<{
    pin: [key: CanvasWidgetKey]
    close: [key: CanvasWidgetKey]
    focus: [key: CanvasWidgetKey]
    maximize: [key: CanvasWidgetKey]
    updateRect: [key: CanvasWidgetKey, rect: Partial<CanvasFloatingRect>]
}>()
</script>

<template>
    <div class="floating-layer" aria-hidden="false">
        <FloatingPaneWrapper
            v-for="pane in panes"
            :key="pane.id"
            :pane-id="pane.id"
            :rect="pane.floating"
            :bounds="bounds"
            @pin="emit('pin', $event)"
            @close="emit('close', $event)"
            @focus="emit('focus', $event)"
            @maximize="emit('maximize', $event)"
            @update-rect="(key, rect) => emit('updateRect', key, rect)"
        >
            <slot :name="pane.id" />
        </FloatingPaneWrapper>
    </div>
</template>

<style scoped>
.floating-layer {
    position: fixed;
    inset: 0;
    z-index: 1000;
    pointer-events: none;
}
</style>
