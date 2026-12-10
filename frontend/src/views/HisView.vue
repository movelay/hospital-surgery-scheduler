<script setup lang="ts">
import { onMounted, ref } from 'vue'
import Shell from '../layouts/Shell.vue'
import { getData } from '../api'

const status = ref<Record<string, unknown>>({})
const patients = ref<unknown[]>([])
async function load() {
  status.value = await getData<Record<string, unknown>>('/api/his/status')
  patients.value = await getData<unknown[]>('/api/his/patients', { keyword: '' })
}
onMounted(load)
</script>

<template>
  <Shell>
    <h1 class="page-title">HIS 适配</h1>
    <div class="hint">第一阶段独立运行。患者查询、门诊、在院、出院、床位和医生科室同步都走适配接口，当前实现不连接 HIS 数据库。床位由人工维护，可能与 HIS 存在时间差。</div>
    <el-descriptions :column="1" border>
      <el-descriptions-item v-for="(value, key) in status" :key="key" :label="String(key)">{{ typeof value === 'object' ? JSON.stringify(value) : value }}</el-descriptions-item>
    </el-descriptions>
    <p>患者查询返回 {{ patients.length }} 条。未连接 HIS 时列表为空，这是预期结果。</p>
  </Shell>
</template>
