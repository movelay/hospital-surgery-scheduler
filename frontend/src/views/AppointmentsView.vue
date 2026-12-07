<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { AxiosError } from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import Shell from '../layouts/Shell.vue'
import { getData, postData, putData } from '../api'
import { priorityLabel, statusLabel } from '../labels'
import { useSession } from '../stores/session'

interface Dict { dictCode: string; dictLabel: string; extraJson?: string }
interface Hint { type: string; message: string; appointmentNos: string[] }
interface Appointment {
  id: number
  appointmentNo: string
  patientId: number
  patientName: string
  gender: string
  phone: string | null
  purposeCode: string
  purposeLabel: string
  purposeCategory: string
  priority: string
  critical: boolean
  emergencyHint: string | null
  status: string
  statusLabel: string
  plannedAdmitDate: string
  plannedDays: number
  diagnosis: string | null
  summary: string | null
  supplementNote: string | null
  rejectReason: string | null
  cancelReason: string | null
  delayReason: string | null
  wardPreferenceId: number | null
  createdAt: string
}
interface Page { total: number; notice: string; records: Appointment[] }
interface Created { appointment: Appointment; hints: Hint[]; emergencyHint: string | null }
interface Log { id: number; fromStatus?: string; toStatus?: string; fromPriority?: string; toPriority?: string; action?: string; reason?: string; operatorName?: string; createdAt: string }
interface Ward { id: number; name: string }

const session = useSession()
const loading = ref(false)
const rows = ref<Appointment[]>([])
const total = ref(0)
const notice = ref('优先级只供查看，系统不自动决定收治顺序。')
const purposes = ref<Dict[]>([])
const wards = ref<Ward[]>([])
const query = reactive({ page: 1, size: 20, status: '', priority: '', category: '', keyword: '', from: '', to: '' })
const editor = ref(false)
const editingId = ref<number | null>(null)
const form = reactive(blank())
const detail = ref<Appointment | null>(null)
const statusLogs = ref<Log[]>([])
const priorityLogs = ref<Log[]>([])
const drawer = ref(false)

function blank() {
  return {
    patientName: '', gender: 'U', birthDate: '', phone: '', idCard: '', address: '',
    purposeCode: '', priority: 'NORMAL', critical: false, source: 'OUTPATIENT',
    plannedAdmitDate: '', plannedDays: 3, diagnosis: '', summary: '', wardPreferenceId: undefined as number | undefined,
    acknowledgeDuplicate: false
  }
}

function payload() {
  return {
    ...form,
    birthDate: form.birthDate || null,
    plannedAdmitDate: form.plannedAdmitDate || null,
    wardPreferenceId: form.wardPreferenceId || null,
    idCard: session.idCardEnabled ? form.idCard : null
  }
}

async function load() {
  loading.value = true
  try {
    const page = await getData<Page>('/api/appointments', {
      page: query.page, size: query.size,
      status: query.status || undefined,
      priority: query.priority || undefined,
      category: query.category || undefined,
      keyword: query.keyword || undefined,
      from: query.from || undefined,
      to: query.to || undefined
    })
    rows.value = page.records
    total.value = page.total
    notice.value = page.notice
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, blank())
  editingId.value = null
  editor.value = true
}

function openEdit(row: Appointment) {
  editingId.value = row.id
  Object.assign(form, {
    ...blank(),
    patientName: row.patientName,
    gender: row.gender,
    phone: row.phone || '',
    purposeCode: row.purposeCode,
    priority: row.priority,
    critical: row.critical,
    plannedAdmitDate: row.plannedAdmitDate,
    plannedDays: row.plannedDays,
    diagnosis: row.diagnosis || '',
    summary: row.summary || '',
    wardPreferenceId: row.wardPreferenceId || undefined
  })
  editor.value = true
}

async function save(submitAfter: boolean) {
  try {
    const body = payload()
    let id = editingId.value
    let created: Created | null = null
    if (id == null) {
      created = await postData<Created>('/api/appointments', body)
      id = created.appointment.id
    } else {
      await putData<Appointment>('/api/appointments/' + id, body)
    }
    if (submitAfter && id != null && session.has('appointment:submit')) {
      await postData('/api/appointments/' + id + '/submit')
    }
    editor.value = false
    const hints = created?.hints ?? []
    if (created?.emergencyHint) ElMessage.warning(created.emergencyHint)
    if (hints.length) ElMessage.info(hints.map((item) => item.message).join('；'))
    else ElMessage.success(submitAfter ? '已提交' : '已暂存')
    await load()
  } catch (error) {
    const axiosError = error as AxiosError<{ error?: string; message?: string; data?: { hints?: Hint[] } }>
    if (axiosError.response?.data?.error === 'DUPLICATE_APPOINTMENT') {
      const hints = axiosError.response.data.data?.hints ?? []
      const text = hints.map((item) => item.message + (item.appointmentNos?.length ? '：' + item.appointmentNos.join('、') : '')).join('\n')
      await ElMessageBox.confirm((text || axiosError.response.data.message) + '\n\n系统不会按姓名合并。确认后才会继续登记。', '重复预约提示', { type: 'warning' })
      form.acknowledgeDuplicate = true
      await save(submitAfter)
    }
  }
}

async function openDetail(row: Appointment) {
  detail.value = await getData<Appointment>('/api/appointments/' + row.id)
  statusLogs.value = await getData<Log[]>('/api/appointments/' + row.id + '/status-logs')
  priorityLogs.value = await getData<Log[]>('/api/appointments/' + row.id + '/priority-logs')
  drawer.value = true
}

async function ask(title: string) {
  const { value } = await ElMessageBox.prompt(title, '请填写原因', { inputPattern: /\S+/, inputErrorMessage: '不能为空' })
  return value
}

async function act(path: string, body: unknown, ok: string) {
  if (!detail.value) return
  detail.value = await postData<Appointment>('/api/appointments/' + detail.value.id + path, body)
  ElMessage.success(ok)
  await openDetail(detail.value)
  await load()
}

async function review(action: string) {
  const reason = action === 'APPROVE' ? '' : await ask(action === 'REJECT' ? '审核未通过原因' : '需补充的资料')
  await act('/review', { action, reason }, '审核已处理')
}

async function changePriority() {
  const priority = await ElMessageBox.prompt('填写新优先级代码：URGENT / PRIORITY / NORMAL / ELECTIVE', '调整优先级')
  const reason = await ask('调整原因')
  await act('/priority', { priority: priority.value.trim(), reason }, '优先级已记录')
}

async function reschedule() {
  const date = await ElMessageBox.prompt('新的计划入院日，格式 YYYY-MM-DD', '改期')
  const reason = await ask('改期原因')
  await act('/reschedule', { plannedAdmitDate: date.value.trim(), plannedDays: detail.value?.plannedDays, reason }, '已改期')
}

onMounted(async () => {
  purposes.value = await getData<Dict[]>('/api/dicts', { type: 'admission_purpose' })
  if (session.has('bed:view')) wards.value = await getData<Ward[]>('/api/wards')
  await load()
})
</script>

<template>
  <Shell>
    <h1 class="page-title">住院预约</h1>
    <div class="hint">{{ notice }} 急危重症请走急诊流程。同名只提示，不合并患者。</div>
    <div class="toolbar">
      <el-select v-model="query.status" clearable placeholder="状态" style="width:140px">
        <el-option v-for="(label, code) in statusLabel" :key="code" :label="label" :value="code" />
      </el-select>
      <el-select v-model="query.priority" clearable placeholder="优先级" style="width:120px">
        <el-option v-for="(label, code) in priorityLabel" :key="code" :label="label" :value="code" />
      </el-select>
      <el-select v-model="query.category" clearable placeholder="分类" style="width:150px">
        <el-option v-for="name in ['冠脉介入','电生理','结构性心脏病','心力衰竭','普通心内科']" :key="name" :label="name" :value="name" />
      </el-select>
      <el-date-picker v-model="query.from" type="date" value-format="YYYY-MM-DD" placeholder="计划日起" />
      <el-date-picker v-model="query.to" type="date" value-format="YYYY-MM-DD" placeholder="计划日止" />
      <el-input v-model="query.keyword" placeholder="姓名或预约号" style="width:160px" />
      <el-button type="primary" @click="query.page = 1; load()">查询</el-button>
      <el-button v-if="session.has('appointment:create')" @click="openCreate">登记</el-button>
    </div>
    <el-table :data="rows" v-loading="loading" @row-click="openDetail">
      <el-table-column prop="appointmentNo" label="预约号" width="170" />
      <el-table-column prop="patientName" label="患者" width="120" />
      <el-table-column prop="purposeLabel" label="住院目的" min-width="160" />
      <el-table-column prop="purposeCategory" label="分类" width="120" />
      <el-table-column label="优先级" width="90"><template #default="{ row }">{{ priorityLabel[row.priority] || row.priority }}</template></el-table-column>
      <el-table-column prop="statusLabel" label="状态" width="120" />
      <el-table-column prop="plannedAdmitDate" label="计划入院" width="120" />
      <el-table-column label="操作" width="90">
        <template #default="{ row }">
          <el-button v-if="session.has('appointment:update')" link type="primary" @click.stop="openEdit(row)">修改</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination layout="prev, pager, next, total" :total="total" :page-size="query.size" :current-page="query.page" @current-change="(p:number) => { query.page = p; load() }" style="margin-top:12px" />

    <el-dialog v-model="editor" :title="editingId ? '修改预约' : '登记预约'" width="680px">
      <el-form label-width="96px">
        <el-form-item label="姓名" required><el-input v-model="form.patientName" /></el-form-item>
        <el-form-item label="性别">
          <el-radio-group v-model="form.gender"><el-radio value="M">男</el-radio><el-radio value="F">女</el-radio><el-radio value="U">未知</el-radio></el-radio-group>
        </el-form-item>
        <el-form-item label="出生日期"><el-date-picker v-model="form.birthDate" type="date" value-format="YYYY-MM-DD" /></el-form-item>
        <el-form-item label="电话"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item v-if="session.idCardEnabled" label="身份证"><el-input v-model="form.idCard" /></el-form-item>
        <el-form-item v-else label="身份证"><span>默认不采集。需管理员开启参数后才可填写，查看时脱敏。</span></el-form-item>
        <el-form-item label="地址"><el-input v-model="form.address" /></el-form-item>
        <el-form-item label="住院目的" required>
          <el-select v-model="form.purposeCode" filterable style="width:100%">
            <el-option v-for="item in purposes" :key="item.dictCode" :label="item.dictLabel" :value="item.dictCode" />
          </el-select>
        </el-form-item>
        <el-form-item label="优先级">
          <el-select v-model="form.priority"><el-option v-for="(label, code) in priorityLabel" :key="code" :label="label" :value="code" /></el-select>
        </el-form-item>
        <el-form-item label="急危重症"><el-switch v-model="form.critical" /> <span>打开后只提示急诊流程，不自动排序。</span></el-form-item>
        <el-form-item label="计划入院"><el-date-picker v-model="form.plannedAdmitDate" type="date" value-format="YYYY-MM-DD" /></el-form-item>
        <el-form-item label="预计天数"><el-input-number v-model="form.plannedDays" :min="1" :max="60" /></el-form-item>
        <el-form-item label="倾向病区">
          <el-select v-model="form.wardPreferenceId" clearable><el-option v-for="ward in wards" :key="ward.id" :label="ward.name" :value="ward.id" /></el-select>
        </el-form-item>
        <el-form-item label="诊断"><el-input v-model="form.diagnosis" type="textarea" /></el-form-item>
        <el-form-item label="摘要"><el-input v-model="form.summary" type="textarea" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editor = false">关闭</el-button>
        <el-button @click="save(false)">暂存</el-button>
        <el-button v-if="session.has('appointment:submit')" type="primary" @click="save(true)">提交</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="drawer" title="预约详情" size="480px">
      <template v-if="detail">
        <el-alert v-if="detail.emergencyHint" :title="detail.emergencyHint" type="warning" show-icon :closable="false" />
        <el-descriptions :column="1" border style="margin-top:12px">
          <el-descriptions-item label="预约号">{{ detail.appointmentNo }}</el-descriptions-item>
          <el-descriptions-item label="患者">{{ detail.patientName }}</el-descriptions-item>
          <el-descriptions-item label="电话">{{ detail.phone || '—' }}</el-descriptions-item>
          <el-descriptions-item label="目的">{{ detail.purposeLabel }} / {{ detail.purposeCategory }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ detail.statusLabel }}</el-descriptions-item>
          <el-descriptions-item label="诊断">{{ detail.diagnosis || '—' }}</el-descriptions-item>
          <el-descriptions-item label="未通过">{{ detail.rejectReason || '—' }}</el-descriptions-item>
          <el-descriptions-item label="补充">{{ detail.supplementNote || '—' }}</el-descriptions-item>
        </el-descriptions>
        <div class="toolbar" style="margin-top:12px">
          <el-button v-if="session.has('appointment:submit') && ['DRAFT','PENDING_SUPPLEMENT'].includes(detail.status)" @click="act('/submit', {}, '已提交')">提交</el-button>
          <el-button v-if="session.has('appointment:cancel')" @click="ask('撤销原因').then(reason => act('/cancel', { reason }, '已撤销'))">撤销</el-button>
          <el-button v-if="session.has('appointment:review') && detail.status === 'PENDING_REVIEW'" type="primary" @click="review('APPROVE')">通过</el-button>
          <el-button v-if="session.has('appointment:review') && detail.status === 'PENDING_REVIEW'" @click="review('SUPPLEMENT')">补充资料</el-button>
          <el-button v-if="session.has('appointment:review') && detail.status === 'PENDING_REVIEW'" type="danger" @click="review('REJECT')">不通过</el-button>
          <el-button v-if="session.has('appointment:priority')" @click="changePriority">调整优先级</el-button>
          <el-button v-if="session.has('appointment:reschedule')" @click="reschedule">改期</el-button>
        </div>
        <h3>状态历史</h3>
        <el-timeline>
          <el-timeline-item v-for="log in statusLogs" :key="log.id" :timestamp="log.createdAt">
            {{ statusLabel[log.fromStatus || ''] || '新建' }} → {{ statusLabel[log.toStatus || ''] || log.toStatus }} {{ log.reason || '' }} {{ log.operatorName || '' }}
          </el-timeline-item>
        </el-timeline>
        <h3>优先级日志</h3>
        <el-timeline>
          <el-timeline-item v-for="log in priorityLogs" :key="log.id" :timestamp="log.createdAt">
            {{ priorityLabel[log.fromPriority || ''] || log.fromPriority }} → {{ priorityLabel[log.toPriority || ''] || log.toPriority }} {{ log.reason }}
          </el-timeline-item>
        </el-timeline>
      </template>
    </el-drawer>
  </Shell>
</template>
