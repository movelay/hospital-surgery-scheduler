<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import Shell from '../layouts/Shell.vue'
import { getData, postData } from '../api'

interface Group { id: number; code: string; name: string; specialty: string; enabled: number }
const rows = ref<Group[]>([])
const form = reactive({ code: '', name: '', specialty: 'CORONARY' })
async function load() { rows.value = await getData<Group[]>('/api/medical-groups') }
async function save() {
  await postData('/api/medical-groups', { ...form, enabled: true })
  form.code = ''
  form.name = ''
  await load()
}
onMounted(load)
</script>

<template>
  <Shell>
    <h1 class="page-title">医疗组</h1>
    <div class="toolbar">
      <el-input v-model="form.code" placeholder="编码" style="width:120px" />
      <el-input v-model="form.name" placeholder="名称" style="width:180px" />
      <el-select v-model="form.specialty" style="width:160px">
        <el-option label="冠脉介入" value="CORONARY" />
        <el-option label="电生理" value="EP" />
        <el-option label="结构性心脏病" value="STRUCTURAL" />
        <el-option label="心力衰竭" value="HF" />
        <el-option label="普通心内科" value="GENERAL" />
      </el-select>
      <el-button type="primary" @click="save">新增</el-button>
    </div>
    <el-table :data="rows">
      <el-table-column prop="code" label="编码" />
      <el-table-column prop="name" label="名称" />
      <el-table-column prop="specialty" label="亚专业" />
    </el-table>
  </Shell>
</template>
