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
        <h3>笔记聚合暂未开放</h3>
        <p>当前版本暂未开放笔记聚合功能，未来这里会展示你在各个教程 Step 中记录的学习笔记。</p>
    </v-card>
</template>
