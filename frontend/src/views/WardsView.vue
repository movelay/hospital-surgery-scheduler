<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import Shell from '../layouts/Shell.vue'
import { getData, postData } from '../api'

interface Ward { id: number; code: string; name: string; building: string; floorNo: string }
interface Room { id: number; code: string; name: string }
interface Bed { id: number; bedNo: string; code: string; status: string }
const wards = ref<Ward[]>([])
const rooms = ref<Room[]>([])
const beds = ref<Bed[]>([])
const wardId = ref<number>()
const roomId = ref<number>()
const wardForm = reactive({ code: '', name: '', building: '', floorNo: '' })
const roomForm = reactive({ code: '', name: '' })
const bedForm = reactive({ bedNo: '', code: '' })

async function loadWards() { wards.value = await getData<Ward[]>('/api/wards') }
async function pickWard(id: number) {
  wardId.value = id
  rooms.value = await getData<Room[]>('/api/wards/' + id + '/rooms')
  beds.value = []
  roomId.value = undefined
}
async function pickRoom(id: number) {
  roomId.value = id
  beds.value = await getData<Bed[]>('/api/rooms/' + id + '/beds')
}
async function addWard() {
  await postData('/api/wards', { ...wardForm, enabled: true })
  ElMessage.success('病区已增加。床位数量由配置决定，系统没有写死上限。')
  await loadWards()
}
async function addRoom() {
  if (!wardId.value) return
  await postData('/api/wards/' + wardId.value + '/rooms', { ...roomForm, enabled: true })
  await pickWard(wardId.value)
}
async function addBed() {
  if (!roomId.value) return
  await postData('/api/rooms/' + roomId.value + '/beds', bedForm)
  await pickRoom(roomId.value)
}
onMounted(loadWards)
</script>

<template>
  <Shell>
    <h1 class="page-title">病区、病房与床位</h1>
    <div class="hint">数量不写死。新增床位初始为空闲。停用、清洁和入住请在床位看板办理。床位由人工维护，可能与 HIS 有时间差。</div>
    <div class="toolbar">
      <el-input v-model="wardForm.code" placeholder="病区编码" style="width:120px" />
      <el-input v-model="wardForm.name" placeholder="病区名称" style="width:160px" />
      <el-input v-model="wardForm.building" placeholder="楼" style="width:80px" />
      <el-input v-model="wardForm.floorNo" placeholder="层" style="width:80px" />
      <el-button type="primary" @click="addWard">新增病区</el-button>
    </div>
    <el-table :data="wards" @row-click="(row: Ward) => pickWard(row.id)">
      <el-table-column prop="code" label="编码" />
      <el-table-column prop="name" label="名称" />
      <el-table-column prop="building" label="楼" />
      <el-table-column prop="floorNo" label="层" />
    </el-table>
    <div class="toolbar" style="margin-top:12px" v-if="wardId">
      <el-input v-model="roomForm.code" placeholder="病房编码" style="width:120px" />
      <el-input v-model="roomForm.name" placeholder="病房名称" style="width:160px" />
      <el-button @click="addRoom">新增病房</el-button>
    </div>
    <el-table v-if="wardId" :data="rooms" @row-click="(row: Room) => pickRoom(row.id)">
      <el-table-column prop="code" label="病房编码" />
      <el-table-column prop="name" label="病房" />
    </el-table>
    <div class="toolbar" style="margin-top:12px" v-if="roomId">
      <el-input v-model="bedForm.bedNo" placeholder="床号" style="width:100px" />
      <el-input v-model="bedForm.code" placeholder="床位编码" style="width:140px" />
      <el-button @click="addBed">新增床位</el-button>
    </div>
    <el-table v-if="roomId" :data="beds">
      <el-table-column prop="bedNo" label="床号" />
      <el-table-column prop="code" label="编码" />
      <el-table-column prop="status" label="状态" />
    </el-table>
  </Shell>
</template>
