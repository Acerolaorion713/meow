<script setup lang="ts">
defineProps<{
    notes: unknown[]
}>()
</script>

<template>
    <v-card class="profile-empty-state profile-notes-placeholder pa-10" variant="flat">
        <div class="profile-empty-icon">
            <v-icon icon="mdi-note-text-outline" size="42" />
        </div>
        <h3>还没有学习笔记</h3>
        <p>在教程工作台记录过的笔记会汇总到这里，方便你回看自己的重点和操作记录。</p>
    </v-card>
</template>
