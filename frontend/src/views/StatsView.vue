<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import Shell from '../layouts/Shell.vue'
import { http, postData } from '../api'
import { priorityLabel, statusLabel } from '../labels'
import { useSession } from '../stores/session'

interface Row { appointmentNo: string; patientNo: string; patientName: string; gender: string; age: number | null; phone: string | null; category: string; priority: string; status: string; plannedAdmitDate: string }
interface Result { total: number; byStatus: Record<string, number>; byCategory: Record<string, number>; byPriority: Record<string, number>; admissionOrderAutomatic: boolean; records: Row[] }
const session = useSession()
const query = reactive({ from: '', to: '', keyword: '', statuses: [] as string[], categories: [] as string[], priorities: [] as string[], page: 1, size: 20 })
const result = ref<Result | null>(null)

function body() {
  return { ...query, from: query.from || null, to: query.to || null, keyword: query.keyword || null }
}
async function search() {
  result.value = await postData<Result>('/api/stats/query', body())
}
async function download() {
  const response = await http.post('/api/stats/export', body(), { responseType: 'blob' })
  const blob = new Blob([response.data], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = 'cardiology-appointments.xlsx'
  link.click()
  URL.revokeObjectURL(url)
  ElMessage.success('已导出。默认不含电话、身份证、地址和诊断，并已写入审计日志。')
}
</script>

<template>
  <Shell>
    <h1 class="page-title">组合查询与统计</h1>
    <div class="hint">列表按计划入院日排列，不按优先级自动决定收治顺序。导出是独立权限，默认脱敏。</div>
    <div class="toolbar">
      <el-date-picker v-model="query.from" type="date" value-format="YYYY-MM-DD" placeholder="起" />
      <el-date-picker v-model="query.to" type="date" value-format="YYYY-MM-DD" placeholder="止" />
      <el-select v-model="query.statuses" multiple collapse-tags placeholder="状态" style="width:180px">
        <el-option v-for="(label, code) in statusLabel" :key="code" :label="label" :value="code" />
      </el-select>
      <el-select v-model="query.categories" multiple collapse-tags placeholder="分类" style="width:180px">
        <el-option v-for="name in ['冠脉介入','电生理','结构性心脏病','心力衰竭','普通心内科']" :key="name" :label="name" :value="name" />
      </el-select>
      <el-select v-model="query.priorities" multiple collapse-tags placeholder="优先级" style="width:160px">
        <el-option v-for="(label, code) in priorityLabel" :key="code" :label="label" :value="code" />
      </el-select>
      <el-input v-model="query.keyword" placeholder="姓名或单号" style="width:140px" />
      <el-button type="primary" @click="search">查询</el-button>
      <el-button v-if="session.has('stats:export')" @click="download">导出 Excel</el-button>
    </div>
    <div class="cards" v-if="result">
      <div class="stat"><div class="k">合计</div><div class="v">{{ result.total }}</div></div>
      <div class="stat" v-for="(value, key) in result.byCategory" :key="key"><div class="k">{{ key }}</div><div class="v">{{ value }}</div></div>
    </div>
    <el-table v-if="result" :data="result.records" style="margin-top:12px">
      <el-table-column prop="appointmentNo" label="预约号" width="170" />
      <el-table-column prop="patientName" label="姓名" />
      <el-table-column prop="phone" label="电话" />
      <el-table-column prop="category" label="分类" />
      <el-table-column label="优先级" width="90"><template #default="{ row }">{{ priorityLabel[row.priority] || row.priority }}</template></el-table-column>
      <el-table-column label="状态" width="120"><template #default="{ row }">{{ statusLabel[row.status] || row.status }}</template></el-table-column>
      <el-table-column prop="plannedAdmitDate" label="计划入院" width="120" />
    </el-table>
  </Shell>
</template>
