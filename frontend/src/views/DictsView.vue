<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import Shell from '../layouts/Shell.vue'
import { getData, postData } from '../api'

interface Dict { id: number; dictType: string; dictCode: string; dictLabel: string; sortNo: number; enabled: number }
const rows = ref<Dict[]>([])
const type = ref('admission_purpose')
const form = reactive({ dictType: 'admission_purpose', dictCode: '', dictLabel: '', sortNo: 200, extraJson: '' })
async function load() { rows.value = await getData<Dict[]>('/api/dicts', { type: type.value || undefined }) }
async function save() {
  await postData('/api/dicts', { ...form, enabled: true })
  await load()
}
onMounted(load)
</script>

<template>
  <Shell>
    <h1 class="page-title">字典</h1>
    <div class="toolbar">
      <el-select v-model="type" style="width:200px" @change="load">
        <el-option label="住院目的" value="admission_purpose" />
        <el-option label="目的分类" value="purpose_category" />
        <el-option label="优先级" value="priority" />
        <el-option label="联系结果" value="contact_result" />
        <el-option label="亚专业" value="specialty" />
      </el-select>
    </div>
    <el-table :data="rows">
      <el-table-column prop="dictCode" label="编码" />
      <el-table-column prop="dictLabel" label="名称" />
      <el-table-column prop="sortNo" label="排序" width="80" />
    </el-table>
    <h3>新增</h3>
    <div class="toolbar">
      <el-input v-model="form.dictType" placeholder="类型" style="width:160px" />
      <el-input v-model="form.dictCode" placeholder="编码" style="width:140px" />
      <el-input v-model="form.dictLabel" placeholder="名称" style="width:180px" />
      <el-input v-model="form.extraJson" placeholder='附加 JSON，如 {"category":"冠脉介入"}' style="width:280px" />
      <el-button type="primary" @click="save">保存</el-button>
    </div>
  </Shell>
</template>
