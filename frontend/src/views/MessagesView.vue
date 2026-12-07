<script setup lang="ts">
import { onMounted, ref } from 'vue'
import Shell from '../layouts/Shell.vue'
import { getData, postData } from '../api'

interface Note { id: number; title: string; content: string; category: string; todoStatus: string; readFlag: number; createdAt: string }
const rows = ref<Note[]>([])
const unread = ref(false)
async function load() {
  rows.value = await getData<Note[]>('/api/notifications', { unread: unread.value })
}
async function read(row: Note) {
  await postData('/api/notifications/' + row.id + '/read')
  await load()
}
async function done(row: Note) {
  await postData('/api/notifications/' + row.id + '/done')
  await load()
}
onMounted(load)
</script>

<template>
  <Shell>
    <h1 class="page-title">站内消息与待办</h1>
    <div class="toolbar">
      <el-switch v-model="unread" active-text="只看未读" @change="load" />
      <el-button @click="load">刷新</el-button>
    </div>
    <el-table :data="rows">
      <el-table-column prop="createdAt" label="时间" width="180" />
      <el-table-column prop="category" label="类型" width="100" />
      <el-table-column prop="title" label="标题" width="180" />
      <el-table-column prop="content" label="内容" />
      <el-table-column prop="todoStatus" label="待办" width="100" />
      <el-table-column label="操作" width="140">
        <template #default="{ row }">
          <el-button link @click="read(row)">已读</el-button>
          <el-button v-if="row.todoStatus === 'PENDING'" link type="primary" @click="done(row)">完成</el-button>
        </template>
      </el-table-column>
    </el-table>
  </Shell>
</template>
