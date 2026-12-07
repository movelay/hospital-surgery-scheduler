<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import Shell from '../layouts/Shell.vue'
import { getData, postData } from '../api'
import { bedColor, bedLabel } from '../labels'
import { useSession } from '../stores/session'

interface Card {
  id: number
  wardName: string
  roomName: string
  bedNo: string
  displayStatus: string
  expectedDischarge: boolean
  expectedDate: string | null
  patientName: string | null
  reservationStart: string | null
  reservationEnd: string | null
  reservationId: number | null
  inpatientId: number | null
}
interface Snapshot { version: number; notice: string; cards: Card[] }
interface Appointment { id: number; appointmentNo: string; patientName: string; status: string; plannedAdmitDate: string }

const session = useSession()
const cards = ref<Card[]>([])
const notice = ref('')
const version = ref(0)
const live = ref('连接中')
let socket: WebSocket | null = null
let poll = 0

async function load() {
  const board = await getData<Snapshot>('/api/beds/board')
  cards.value = board.cards
  notice.value = board.notice
  version.value = board.version
}

function connect() {
  const token = session.token
  const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
  socket = new WebSocket(`${protocol}://${location.host}/ws/beds?token=${encodeURIComponent(token)}`)
  socket.onopen = () => { live.value = '实时' }
  socket.onmessage = () => { load() }
  socket.onclose = () => { live.value = '轮询' }
}

async function refreshIfChanged() {
  const current = await getData<{ version: number }>('/api/beds/board/version')
  if (current.version !== version.value) await load()
}

async function reasonOf(title: string) {
  const { value } = await ElMessageBox.prompt(title, '原因', { inputPattern: /\S+/, inputErrorMessage: '不能为空' })
  return value
}

async function chooseAppointment() {
  const statuses = ['PENDING_BED', 'BED_RESERVED', 'PENDING_NOTIFY', 'NOTIFIED', 'PATIENT_CONFIRMED', 'DELAYED', 'OVERDUE']
  const pages = await Promise.all(statuses.map((status) => getData<{ records: Appointment[] }>('/api/appointments', { status, size: 50 })))
  const options = pages.flatMap((page) => page.records)
  if (!options.length) {
    ElMessage.info('没有可安排的预约')
    return null
  }
  const { value } = await ElMessageBox.prompt(
    options.map((item) => `${item.id} ${item.appointmentNo} ${item.patientName} ${item.plannedAdmitDate || ''}`).join('\n'),
    '填写预约编号（左侧数字）'
  )
  return Number(value)
}

async function onCard(card: Card) {
  const actions: { label: string; run: () => Promise<void> }[] = []
  if (session.has('bed:assign') && ['FREE', 'RESERVED', 'OCCUPIED', 'EXPECTED_DISCHARGE'].includes(card.displayStatus)) {
    actions.push({
      label: '预留',
      run: async () => {
        const appointmentId = await chooseAppointment()
        if (!appointmentId) return
        const start = await ElMessageBox.prompt('开始日期 YYYY-MM-DD。预计出院当日仍视为在院，预留从次日开始。', '预留')
        const end = await ElMessageBox.prompt('结束日期 YYYY-MM-DD', '预留')
        await postData('/api/beds/reservations', { appointmentId, bedId: card.id, startDate: start.value.trim(), endDate: end.value.trim() })
      }
    })
    actions.push({
      label: '办理入院',
      run: async () => {
        const appointmentId = await chooseAppointment()
        if (!appointmentId) return
        await postData('/api/beds/admissions', { appointmentId, bedId: card.id })
      }
    })
  }
  if (session.has('bed:release') && card.reservationId) {
    actions.push({
      label: '解除预留',
      run: async () => {
        const reason = await reasonOf('解除原因')
        await postData('/api/beds/reservations/' + card.reservationId + '/release', { reason })
      }
    })
  }
  if (card.inpatientId && session.has('bed:transfer')) {
    actions.push({
      label: '调床',
      run: async () => {
        const target = await ElMessageBox.prompt('目标床位编号（卡片上的内部编号见列表，填写床位 ID）', '调床')
        const reason = await reasonOf('调床原因')
        await postData('/api/beds/transfers', { inpatientId: card.inpatientId, toBedId: Number(target.value), reason })
      }
    })
  }
  if (card.inpatientId && session.has('bed:discharge')) {
    actions.push({
      label: '出院',
      run: async () => {
        await postData('/api/beds/discharges', { inpatientId: card.inpatientId, reason: '办理出院' })
      }
    })
  }
  if (card.inpatientId && session.has('bed:assign')) {
    actions.push({
      label: '预计出院',
      run: async () => {
        const date = await ElMessageBox.prompt('预计出院日 YYYY-MM-DD。当日仍显示在院，后续预约只提醒不自动取消。', '预计出院')
        await postData('/api/beds/expected-discharge', { inpatientId: card.inpatientId, expectedDate: date.value.trim(), note: '看板登记' })
      }
    })
  }
  if (card.displayStatus === 'CLEANING' && session.has('bed:clean')) {
    actions.push({ label: '清洁完成', run: async () => { await postData('/api/beds/' + card.id + '/clean-complete') } })
  }
  if (session.has('bed:disable') && card.displayStatus === 'FREE') {
    actions.push({
      label: '停用',
      run: async () => {
        const reason = await reasonOf('停用原因')
        await postData('/api/beds/' + card.id + '/disable', { reason })
      }
    })
  }
  if (session.has('bed:disable') && card.displayStatus === 'DISABLED') {
    actions.push({
      label: '恢复',
      run: async () => {
        const reason = await reasonOf('恢复原因')
        await postData('/api/beds/' + card.id + '/enable', { reason })
      }
    })
  }
  if (!actions.length) return
  const { value } = await ElMessageBox.prompt('可执行：' + actions.map((item) => item.label).join('、'), '填写要执行的操作名称')
  const action = actions.find((item) => item.label === value.trim())
  if (!action) {
    ElMessage.warning('请完整填写操作名称')
    return
  }
  await action.run()
  ElMessage.success('已提交')
  await load()
}

onMounted(() => {
  load()
  connect()
  poll = window.setInterval(refreshIfChanged, 15000)
})
onBeforeUnmount(() => {
  socket?.close()
  window.clearInterval(poll)
})
</script>

<template>
  <Shell>
    <h1 class="page-title">床位看板 <small style="font-size:13px;color:#5d6b7a">{{ live }} · 版本 {{ version }}</small></h1>
    <div class="hint">{{ notice }} 颜色：空闲绿、在院蓝、预计出院黄（仍占用）、已预留紫、待清洁橙、停用灰。其他在线用户会收到床位变更，无需整页刷新。</div>
    <div class="legend">
      <span v-for="(label, code) in bedLabel" :key="code"><i :style="{ background: bedColor[code] }" />{{ label }}</span>
    </div>
    <div class="bed-grid">
      <button v-for="card in cards" :key="card.id" class="bed-card" :style="{ background: bedColor[card.displayStatus] || '#8b95a5' }" @click="onCard(card)">
        <div>
          <div class="meta">{{ card.wardName }} {{ card.roomName }}</div>
          <div class="no">{{ card.bedNo }}</div>
        </div>
        <div class="meta">
          {{ bedLabel[card.displayStatus] || card.displayStatus }}
          <template v-if="card.patientName"> · {{ card.patientName }}</template>
          <template v-if="card.expectedDate"> · 预计 {{ card.expectedDate }}</template>
          <template v-if="card.reservationStart"> · 预留 {{ card.reservationStart }} 至 {{ card.reservationEnd }}</template>
        </div>
      </button>
    </div>
  </Shell>
</template>
