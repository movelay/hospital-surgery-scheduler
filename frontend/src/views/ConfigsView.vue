<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import Shell from '../layouts/Shell.vue'
import { getData, putData } from '../api'

interface Config { configKey: string; configValue: string; valueType: string; description: string }
const rows = ref<Config[]>([])
async function load() { rows.value = await getData<Config[]>('/api/configs') }
async function edit(row: Config) {
  const { value } = await ElMessageBox.prompt(row.description, row.configKey, { inputValue: row.configValue })
  await putData('/api/configs/' + encodeURIComponent(row.configKey), { value })
  ElMessage.success('已更新。审核开关只影响之后新提交的预约。')
  await load()
}
onMounted(load)
</script>

<template>
  <Shell>
    <h1 class="page-title">系统参数</h1>
    <div class="hint">身份证采集默认关闭。审核、入院是否必须患者确认、预留天数、备份时间和空闲超时都在这里调整。序列号和看板版本不能手改。</div>
    <el-table :data="rows">
      <el-table-column prop="configKey" label="参数" min-width="220" />
      <el-table-column prop="configValue" label="当前值" width="140" />
      <el-table-column prop="description" label="说明" />
      <el-table-column label="操作" width="80"><template #default="{ row }"><el-button link @click="edit(row)">修改</el-button></template></el-table-column>
    </el-table>
  </Shell>
</template>
