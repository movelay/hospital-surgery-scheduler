<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import Shell from '../layouts/Shell.vue'
import { getData, postData } from '../api'
import { useSession } from '../stores/session'

interface Log { id: number; backupType: string; action: string; fileName: string; status: string; message: string; startedAt: string; sizeBytes: number }
const session = useSession()
const rows = ref<Log[]>([])
async function load() { rows.value = await getData<Log[]>('/api/backups') }
async function create() {
  await postData('/api/backups')
  ElMessage.success('备份已生成并加密')
  await load()
}
async function verify(row: Log) {
  const result = await postData<{ ok: boolean }>('/api/backups/' + row.id + '/verify')
  ElMessage.success(result.ok ? '校验通过' : '校验未通过')
  await load()
}
async function restore(row: Log) {
  await ElMessageBox.confirm('恢复会替换当前业务数据，且不可从本界面撤销。审计日志不会被回滚。', '恢复确认', { type: 'warning' })
  const { value } = await ElMessageBox.prompt('请准确输入：确认恢复', '二次确认')
  await postData('/api/backups/' + row.id + '/restore', { confirmText: value, acknowledgeRisk: true })
  ElMessage.success('恢复完成')
  await load()
}
onMounted(load)
</script>

<template>
  <Shell>
    <h1 class="page-title">备份与恢复</h1>
    <div class="hint">备份文件使用独立密钥加密，并带内容校验。定时任务默认每天 02:00（Asia/Shanghai）。失败会通知有备份查看权的用户。恢复需要独立权限、确认文字和风险确认，并写入日志。</div>
    <el-button v-if="session.has('backup:create')" type="primary" @click="create">立即备份</el-button>
    <el-table :data="rows" style="margin-top:12px">
      <el-table-column prop="startedAt" label="开始" width="180" />
      <el-table-column prop="action" label="动作" width="100" />
      <el-table-column prop="backupType" label="类型" width="110" />
      <el-table-column prop="status" label="状态" width="100" />
      <el-table-column prop="fileName" label="文件" />
      <el-table-column label="操作" width="160">
        <template #default="{ row }">
          <el-button v-if="row.action === 'BACKUP' && row.status === 'SUCCESS'" link @click="verify(row)">校验</el-button>
          <el-button v-if="session.has('backup:restore') && row.action === 'BACKUP' && row.status === 'SUCCESS'" link type="danger" @click="restore(row)">恢复</el-button>
        </template>
      </el-table-column>
    </el-table>
  </Shell>
</template>
