<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'
import Shell from '../layouts/Shell.vue'
import { getData } from '../api'
import { bedLabel, priorityLabel, statusLabel, supplyLabel } from '../labels'
import { useSession } from '../stores/session'

interface Home {
  appointments: Record<string, number> | null
  beds: Record<string, number> | null
  pendingReview: number | null
  recentBackupFailures: number | null
  notice: string
}
interface Day {
  date: string
  demand: number
  available: number
  gap: number
  estimate: boolean
  demandByCategory: Record<string, number>
  demandByPriority: Record<string, number>
  demandByStatus: Record<string, number>
  supplyByKind: Record<string, number>
}
interface Forecast {
  days: number
  estimate: boolean
  note: string
  unscheduled: number
  series: Day[]
}

const session = useSession()
const home = ref<Home | null>(null)
const forecast = ref<Forecast | null>(null)
const days = ref(7)
const picked = ref<Day | null>(null)
const chartEl = ref<HTMLDivElement>()
let chart: echarts.ECharts | null = null

async function load() {
  if (session.has('stats:view') || session.has('appointment:query') || session.has('bed:view')) {
    home.value = await getData<Home>('/api/stats/home')
  }
  if (session.has('stats:view')) {
    forecast.value = await getData<Forecast>('/api/stats/forecast', { days: days.value })
    draw()
  }
}

function draw() {
  if (!chartEl.value || !forecast.value) return
  chart ??= echarts.init(chartEl.value)
  const series = forecast.value.series
  chart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['需求', '可安排'] },
    grid: { left: 40, right: 16, top: 32, bottom: 28 },
    xAxis: { type: 'category', data: series.map((item) => item.date.slice(5)) },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      { name: '需求', type: 'bar', data: series.map((item) => item.demand), itemStyle: { color: '#0b3a6e' } },
      { name: '可安排', type: 'bar', data: series.map((item) => item.available), itemStyle: { color: '#1f8a4c' } }
    ]
  })
  chart.off('click')
  chart.on('click', (params) => {
    picked.value = series[params.dataIndex] ?? null
  })
}

function pairs(map?: Record<string, number>, dict?: Record<string, string>) {
  return Object.entries(map ?? {}).map(([key, value]) => ({ key: dict?.[key] || key, value }))
}

watch(days, load)
onMounted(() => {
  load()
  window.addEventListener('resize', () => chart?.resize())
})
onBeforeUnmount(() => chart?.dispose())
</script>

<template>
  <Shell>
    <h1 class="page-title">工作台</h1>
    <div class="hint">优先级只供查看，系统不自动决定收治顺序。{{ home?.notice || session.hisNotice }}</div>
    <div class="cards" v-if="home">
      <div class="stat" v-if="home.pendingReview != null"><div class="k">待临床审核</div><div class="v">{{ home.pendingReview }}</div></div>
      <div class="stat" v-if="home.recentBackupFailures != null"><div class="k">近两日备份失败</div><div class="v">{{ home.recentBackupFailures }}</div></div>
      <div class="stat" v-for="(value, key) in home.appointments || {}" :key="'a' + key">
        <div class="k">预约 · {{ statusLabel[key] || key }}</div><div class="v">{{ value }}</div>
      </div>
      <div class="stat" v-for="(value, key) in home.beds || {}" :key="'b' + key">
        <div class="k">床位 · {{ bedLabel[key] || key }}</div><div class="v">{{ value }}</div>
      </div>
    </div>
    <div class="panel" style="margin-top:12px" v-if="session.has('stats:view')">
      <div class="toolbar">
        <strong>未来供需（估算）</strong>
        <el-radio-group v-model="days">
          <el-radio-button :value="7">7 天</el-radio-button>
          <el-radio-button :value="14">14 天</el-radio-button>
          <el-radio-button :value="30">30 天</el-radio-button>
        </el-radio-group>
      </div>
      <p class="hint">{{ forecast?.note }} 未排期预约 {{ forecast?.unscheduled ?? 0 }} 条，不计入某一天，避免重复计数。</p>
      <div ref="chartEl" style="height:320px" />
      <div v-if="picked">
        <h3>{{ picked.date }} 构成</h3>
        <p>需求 {{ picked.demand }}，可安排 {{ picked.available }}，差额 {{ picked.gap }}。每张床当天只计入一个供给分类。</p>
        <el-descriptions :column="1" border>
          <el-descriptions-item label="需求分类">{{ pairs(picked.demandByCategory).map(i => i.key + ' ' + i.value).join('，') || '无' }}</el-descriptions-item>
          <el-descriptions-item label="优先级">{{ pairs(picked.demandByPriority, priorityLabel).map(i => i.key + ' ' + i.value).join('，') || '无' }}</el-descriptions-item>
          <el-descriptions-item label="预约状态">{{ pairs(picked.demandByStatus).map(i => i.key + ' ' + i.value).join('，') || '无' }}</el-descriptions-item>
          <el-descriptions-item label="供给">{{ pairs(picked.supplyByKind, supplyLabel).map(i => i.key + ' ' + i.value).join('，') || '无' }}</el-descriptions-item>
        </el-descriptions>
      </div>
    </div>
  </Shell>
</template>
