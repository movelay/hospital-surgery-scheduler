<script setup lang="ts">
import { onMounted, ref } from 'vue'
import Shell from '../layouts/Shell.vue'
import { getData } from '../api'

interface Page<T> { records: T[]; total: number }
interface Op { id: number; username: string; module: string; action: string; detail: string; success: number; createdAt: string }
interface Login { id: number; username: string; success: number; ip: string; message: string; createdAt: string }
const ops = ref<Op[]>([])
const logins = ref<Login[]>([])
async function load() {
  ops.value = (await getData<Page<Op>>('/api/audit/operations', { page: 1, size: 50 })).records
  logins.value = (await getData<Page<Login>>('/api/audit/logins', { page: 1, size: 50 })).records
}
onMounted(load)
</script>

<template>
  <Shell>
    <h1 class="page-title">审计日志</h1>
    <div class="hint">操作日志、登录日志、状态日志和备份日志只追加。数据库触发器拒绝普通更新和删除，界面不提供改删。</div>
    <h3>操作</h3>
    <el-table :data="ops">
      <el-table-column prop="createdAt" label="时间" width="180" />
      <el-table-column prop="username" label="用户" width="120" />
      <el-table-column prop="module" label="模块" width="120" />
      <el-table-column prop="action" label="动作" width="140" />
      <el-table-column prop="detail" label="说明" />
    </el-table>
    <h3>登录</h3>
    <el-table :data="logins">
      <el-table-column prop="createdAt" label="时间" width="180" />
      <el-table-column prop="username" label="用户" />
      <el-table-column label="结果" width="80"><template #default="{ row }">{{ row.success === 1 ? '成功' : '失败' }}</template></el-table-column>
      <el-table-column prop="ip" label="地址" />
      <el-table-column prop="message" label="说明" />
    </el-table>
  </Shell>
</template>
