<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import Shell from '../layouts/Shell.vue'
import { getData, postData } from '../api'
import { useSession } from '../stores/session'

interface Row { id: number; appointmentNo: string; patientName: string; phone: string | null; statusLabel: string; plannedAdmitDate: string }
const session = useSession()
const rows = ref<Row[]>([])
const open = ref(false)
const form = reactive({ appointmentId: 0, result: 'CONNECTED', content: '', delayDate: '', delayReason: '' })

async function load() {
  rows.value = await getData<Row[]>('/api/contacts/worklist')
}
function call(row: Row) {
  form.appointmentId = row.id
  form.result = 'CONNECTED'
  form.content = ''
  form.delayDate = ''
  form.delayReason = ''
  open.value = true
}
async function save() {
  await postData('/api/contacts', {
    appointmentId: form.appointmentId,
    result: form.result,
    content: form.content,
    delayDate: form.delayDate || null,
    delayReason: form.delayReason || null
  })
  open.value = false
  ElMessage.success('电话记录已保存。系统不发送短信或微信。')
  await load()
}
onMounted(load)
</script>

<template>
  <Shell>
    <h1 class="page-title">电话通知</h1>
    <div class="hint">只记录电话联系。未接通、号码有误或患者放弃不会自动取消住院资格。延期需填写日期和原因。</div>
    <el-table :data="rows">
      <el-table-column prop="appointmentNo" label="预约号" width="170" />
      <el-table-column prop="patientName" label="患者" />
      <el-table-column prop="phone" label="电话" />
      <el-table-column prop="statusLabel" label="状态" />
      <el-table-column prop="plannedAdmitDate" label="计划入院" />
      <el-table-column label="操作" width="100">
        <template #default="{ row }">
          <el-button v-if="session.has('contact:record')" link type="primary" @click="call(row)">记录</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-dialog v-model="open" title="电话记录" width="480px">
      <el-form label-width="88px">
        <el-form-item label="结果">
          <el-select v-model="form.result">
            <el-option label="已接通" value="CONNECTED" />
            <el-option label="未接通" value="NO_ANSWER" />
            <el-option label="患者已确认" value="CONFIRMED" />
            <el-option label="延期" value="DELAYED" />
            <el-option label="患者放弃" value="REFUSED" />
            <el-option label="号码有误" value="WRONG_NUMBER" />
          </el-select>
        </el-form-item>
        <el-form-item label="内容"><el-input v-model="form.content" type="textarea" /></el-form-item>
        <el-form-item v-if="form.result === 'DELAYED'" label="延期至"><el-date-picker v-model="form.delayDate" type="date" value-format="YYYY-MM-DD" /></el-form-item>
        <el-form-item v-if="form.result === 'DELAYED'" label="原因"><el-input v-model="form.delayReason" /></el-form-item>
      </el-form>
      <template #footer><el-button type="primary" @click="save">保存</el-button></template>
    </el-dialog>
  </Shell>
</template>
