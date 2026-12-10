<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import Shell from '../layouts/Shell.vue'
import { getData, postData, putData } from '../api'
import { useSession } from '../stores/session'

interface Plan { id: number; appointmentId: number | null; patientId: number; planDate: string; procedureName: string; category: string; note: string; status: string; coordinationOnly: number }
const session = useSession()
const rows = ref<Plan[]>([])
const open = ref(false)
const editing = ref<number | null>(null)
const form = reactive({ appointmentId: undefined as number | undefined, patientId: undefined as number | undefined, planDate: '', procedureName: '', category: '冠脉介入', note: '' })
const selected = ref(new Date().toISOString().slice(0, 10))
const dayRows = computed(() => rows.value.filter((row) => row.planDate === selected.value && row.status !== 'CANCELLED'))

async function load() {
  const start = new Date()
  const end = new Date()
  end.setDate(end.getDate() + 60)
  rows.value = await getData<Plan[]>('/api/surgeries', { from: start.toISOString().slice(0, 10), to: end.toISOString().slice(0, 10) })
}
function create() {
  editing.value = null
  Object.assign(form, { appointmentId: undefined, patientId: undefined, planDate: selected.value, procedureName: '', category: '冠脉介入', note: '' })
  open.value = true
}
async function save() {
  const body = { ...form, appointmentId: form.appointmentId || null }
  if (editing.value) await putData('/api/surgeries/' + editing.value, body)
  else await postData('/api/surgeries', body)
  open.value = false
  ElMessage.success('已保存。此记录只协调入院床位，不替代正式手术排程。')
  await load()
}
async function cancel(row: Plan) {
  await postData('/api/surgeries/' + row.id + '/cancel', { reason: '协调取消' })
  await load()
}
onMounted(load)
</script>

<template>
  <Shell>
    <h1 class="page-title">择期介入协调</h1>
    <div class="hint">日历和列表只用于协调入院床位，不替代医院正式手术排程系统。</div>
    <div class="toolbar">
      <el-date-picker v-model="selected" type="date" value-format="YYYY-MM-DD" />
      <el-button v-if="session.has('surgery:edit')" type="primary" @click="create">新增协调</el-button>
    </div>
    <el-table :data="dayRows">
      <el-table-column prop="planDate" label="日期" width="120" />
      <el-table-column prop="procedureName" label="项目" />
      <el-table-column prop="category" label="分类" />
      <el-table-column prop="patientId" label="患者编号" width="110" />
      <el-table-column prop="note" label="备注" />
      <el-table-column label="操作" width="90">
        <template #default="{ row }"><el-button v-if="session.has('surgery:edit')" link @click="cancel(row)">取消</el-button></template>
      </el-table-column>
    </el-table>
    <h3>近期全部</h3>
    <el-table :data="rows">
      <el-table-column prop="planDate" label="日期" width="120" />
      <el-table-column prop="procedureName" label="项目" />
      <el-table-column prop="status" label="状态" width="120" />
      <el-table-column label="性质" width="160"><template #default>仅协调入院</template></el-table-column>
    </el-table>
    <el-dialog v-model="open" title="择期协调" width="480px">
      <el-form label-width="88px">
        <el-form-item label="预约号"><el-input-number v-model="form.appointmentId" :min="1" /></el-form-item>
        <el-form-item label="患者编号" required><el-input-number v-model="form.patientId" :min="1" /></el-form-item>
        <el-form-item label="日期"><el-date-picker v-model="form.planDate" type="date" value-format="YYYY-MM-DD" /></el-form-item>
        <el-form-item label="项目"><el-input v-model="form.procedureName" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="form.category">
            <el-option v-for="name in ['冠脉介入','电生理','结构性心脏病','心力衰竭','普通心内科']" :key="name" :label="name" :value="name" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="form.note" type="textarea" /></el-form-item>
      </el-form>
      <template #footer><el-button type="primary" @click="save">保存</el-button></template>
    </el-dialog>
  </Shell>
</template>
