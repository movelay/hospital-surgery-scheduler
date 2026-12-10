<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getData } from '../api'
import { bedColor, bedLabel, shanghaiNow } from '../labels'
import { useSession } from '../stores/session'

interface Card {
  id: number
  wardName: string
  roomName: string
  bedNo: string
  displayStatus: string
  expectedDate: string | null
  hasReservation: boolean
}
interface Snapshot { version: number; notice: string; publicCards: Card[] }

const session = useSession()
const router = useRouter()
const cards = ref<Card[]>([])
const notice = ref('')
const version = ref(0)
const clock = ref(shanghaiNow())
let socket: WebSocket | null = null
let poll = 0
let tick = 0

async function load() {
  const board = await getData<Snapshot>('/api/beds/board/public')
  cards.value = board.publicCards
  notice.value = board.notice
  version.value = board.version
}

onMounted(() => {
  load()
  const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
  socket = new WebSocket(`${protocol}://${location.host}/ws/beds?token=${encodeURIComponent(session.token)}`)
  socket.onmessage = () => load()
  poll = window.setInterval(() => { load() }, 15000)
  tick = window.setInterval(() => { clock.value = shanghaiNow() }, 1000)
})
onBeforeUnmount(() => {
  socket?.close()
  window.clearInterval(poll)
  window.clearInterval(tick)
})
</script>

<template>
  <div class="public-screen">
    <div class="public-head">
      <div>
        <h1>心血管内科床位</h1>
        <p>宝鸡市中心医院港务区院区 · 公共屏不显示姓名、电话和诊断 · {{ notice }}</p>
      </div>
      <div>
        <div>{{ clock }}（Asia/Shanghai）</div>
        <el-button text style="color:#fff" @click="router.push('/board')">返回工作台</el-button>
      </div>
    </div>
    <div class="legend">
      <span v-for="(label, code) in bedLabel" :key="code"><i :style="{ background: bedColor[code] }" />{{ label }}</span>
    </div>
    <div class="public-grid">
      <div v-for="card in cards" :key="card.id" class="bed-card" :style="{ background: bedColor[card.displayStatus] || '#8b95a5' }">
        <div>
          <div class="meta">{{ card.wardName }} {{ card.roomName }}</div>
          <div class="no">{{ card.bedNo }}</div>
        </div>
        <div class="meta">{{ bedLabel[card.displayStatus] || card.displayStatus }}<template v-if="card.expectedDate"> · {{ card.expectedDate }}</template><template v-if="card.hasReservation"> · 已有预留</template></div>
      </div>
    </div>
  </div>
</template>
