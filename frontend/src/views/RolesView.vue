<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import Shell from '../layouts/Shell.vue'
import { getData, putData } from '../api'

interface Role { id: number; code: string; name: string; description: string }
interface Perm { id: number; code: string; name: string; module: string }
const roles = ref<Role[]>([])
const perms = ref<Perm[]>([])
const roleId = ref<number>()
const selected = ref<number[]>([])

async function load() {
  roles.value = await getData<Role[]>('/api/roles')
  perms.value = await getData<Perm[]>('/api/permissions')
}
async function pick(id: number) {
  roleId.value = id
  const codes = await getData<string[]>('/api/roles/' + id + '/permissions')
  selected.value = perms.value.filter((item) => codes.includes(item.code)).map((item) => item.id)
}
async function save() {
  if (!roleId.value) return
  const review = perms.value.find((item) => item.code === 'appointment:review')
  if (review && selected.value.includes(review.id)) {
    await ElMessageBox.confirm('本次将显式授予临床审核权。管理员身份本身不包含该权限，授权会写入审计。', '确认授权')
  }
  await putData('/api/roles/' + roleId.value + '/permissions', { permissionIds: selected.value })
  ElMessage.success('角色权限已更新')
}
onMounted(load)
</script>

<template>
  <Shell>
    <h1 class="page-title">角色权限</h1>
    <div class="hint">临床审核权必须单独勾选。系统管理员角色默认没有该权限，也不会因为管理员身份自动通过审核接口。</div>
    <el-select v-model="roleId" placeholder="选择角色" style="width:240px" @change="pick">
      <el-option v-for="role in roles" :key="role.id" :label="role.name + '（' + role.code + '）'" :value="role.id" />
    </el-select>
    <el-checkbox-group v-model="selected" style="display:grid;grid-template-columns:repeat(auto-fill,minmax(240px,1fr));margin-top:12px">
      <el-checkbox v-for="perm in perms" :key="perm.id" :value="perm.id">{{ perm.name }} · {{ perm.code }}</el-checkbox>
    </el-checkbox-group>
    <el-button type="primary" style="margin-top:12px" :disabled="!roleId" @click="save">保存授权</el-button>
  </Shell>
</template>
