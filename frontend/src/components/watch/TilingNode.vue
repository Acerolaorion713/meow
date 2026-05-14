<script setup lang="ts">
import { Splitpanes, Pane } from 'splitpanes'
import 'splitpanes/dist/splitpanes.css'
import type { LayoutNode } from '@/stores/widgetLayout'

defineProps<{
  node: LayoutNode
}>()

const emit = defineEmits<{
  'tear-off': [widgetName: string, clientX: number, clientY: number]
}>()

function getWidgetTitle(name: string): string {
  const titles: Record<string, string> = {
    player: 'Video Player',
    tutorial: 'Interactive Tutorial',
    info: 'Video Information',
    comments: 'Discussion',
    notes: 'My Notes',
  }
  return titles[name] || name
}
</script>

<template>
  <splitpanes
    v-if="node.type === 'row' || node.type === 'column'"
    :horizontal="node.type === 'column'"
    class="tiling-splitpanes"
  >
    <pane
      v-for="child in node.children"
      :key="child.id"
      :size="child.size || undefined"
    >
      <TilingNode :node="child" @tear-off="(name, cx, cy) => emit('tear-off', name, cx, cy)">
        <template v-for="(_, slotName) in $slots" :key="slotName" #[slotName]>
          <slot :name="slotName" />
        </template>
      </TilingNode>
    </pane>
  </splitpanes>

  <div v-else-if="node.type === 'widget' && node.widgetName === '__empty__'" class="tiling-empty-cell" />

  <div v-else-if="node.type === 'widget'" class="tiling-widget-cell">
    <!-- Title bar — drag to tear off (release from tiling back to floating) -->
    <div
      class="tiling-widget-bar"
      @pointerdown.prevent.stop="emit('tear-off', node.widgetName!, $event.clientX, $event.clientY)"
    >
      <span class="tiling-widget-bar__title">
        {{ getWidgetTitle(node.widgetName || '') }}
      </span>
    </div>
    <div class="tiling-widget-body">
      <slot :name="node.widgetName" />
    </div>
  </div>
</template>

<style scoped>
.tiling-splitpanes {
  height: 100%;
  width: 100%;
}

.tiling-empty-cell {
  height: 100%;
  width: 100%;
  background: transparent;
}

.tiling-widget-cell {
  display: flex;
  flex-direction: column;
  height: 100%;
  width: 100%;
  background: rgb(var(--v-theme-surface));
}

.tiling-widget-bar {
  height: 28px;
  display: flex;
  align-items: center;
  padding: 0 10px;
  background: rgba(var(--v-theme-on-surface), 0.04);
  border-bottom: 1px solid rgba(var(--v-theme-on-surface), 0.06);
  flex-shrink: 0;
  cursor: grab;
  user-select: none;
  opacity: 0;
  transition: opacity 0.15s;
}

.tiling-widget-cell:hover .tiling-widget-bar {
  opacity: 1;
}

.tiling-widget-bar:active {
  cursor: grabbing;
}

.tiling-widget-bar__title {
  font-size: 11px;
  font-weight: 700;
  color: rgba(var(--v-theme-on-surface), 0.5);
  pointer-events: none;
}

.tiling-widget-body {
  flex: 1;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}
</style>
