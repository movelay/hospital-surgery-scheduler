<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import Shell from '../layouts/Shell.vue'
import { getData, postData, putData } from '../api'

interface Role { id: number; code: string; name: string }
interface User { id: number; username: string; realName: string; employeeNo: string; enabled: number; mustChangePassword: number; roleIds: number[] }
const users = ref<User[]>([])
const roles = ref<Role[]>([])
const open = ref(false)
const editing = ref<number | null>(null)
const form = reactive({ username: '', password: '', realName: '', employeeNo: '', roleIds: [] as number[] })

async function load() {
  users.value = await getData<User[]>('/api/users')
  roles.value = await getData<Role[]>('/api/roles')
}
function create() {
  editing.value = null
  Object.assign(form, { username: '', password: '', realName: '', employeeNo: '', roleIds: [] })
  open.value = true
}
function edit(row: User) {
  editing.value = row.id
  Object.assign(form, { username: row.username, password: '', realName: row.realName, employeeNo: row.employeeNo || '', roleIds: row.roleIds || [] })
  open.value = true
}
async function save() {
  if (editing.value) await putData('/api/users/' + editing.value, form)
  else await postData('/api/users', form)
  open.value = false
  ElMessage.success('已保存。新建或重置后对方首次登录必须改密。')
  await load()
}
async function reset(row: User) {
  const { value } = await ElMessageBox.prompt('临时密码须含大小写和数字', '重置密码')
  await postData('/api/users/' + row.id + '/reset-password', { password: value })
  ElMessage.success('已重置，对方旧登录已失效')
}
async function toggle(row: User) {
  await postData('/api/users/' + row.id + (row.enabled === 1 ? '/disable' : '/enable'))
  await load()
}
onMounted(load)
</script>

<template>
  <Shell>
    <h1 class="page-title">用户</h1>
    <div class="hint">管理员身份不会自动获得临床审核权。审核权只存在于被明确授予 appointment:review 的角色。</div>
    <el-button type="primary" @click="create">新建用户</el-button>
    <el-table :data="users" style="margin-top:12px">
      <el-table-column prop="username" label="用户名" />
      <el-table-column prop="realName" label="姓名" />
      <el-table-column prop="employeeNo" label="工号" />
      <el-table-column label="状态"><template #default="{ row }">{{ row.enabled === 1 ? '启用' : '停用' }}</template></el-table-column>
      <el-table-column label="操作" width="220">
        <template #default="{ row }">
          <el-button link @click="edit(row)">编辑</el-button>
          <el-button link @click="reset(row)">重置密码</el-button>
          <el-button link @click="toggle(row)">{{ row.enabled === 1 ? '停用' : '启用' }}</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-dialog v-model="open" title="用户" width="480px">
      <el-form label-width="88px">
        <el-form-item label="用户名"><el-input v-model="form.username" :disabled="editing != null" /></el-form-item>
        <el-form-item v-if="!editing" label="初始密码"><el-input v-model="form.password" type="password" show-password /></el-form-item>
        <el-form-item label="姓名"><el-input v-model="form.realName" /></el-form-item>
        <el-form-item label="工号"><el-input v-model="form.employeeNo" /></el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.roleIds" multiple style="width:100%">
            <el-option v-for="role in roles" :key="role.id" :label="role.name" :value="role.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer><el-button type="primary" @click="save">保存</el-button></template>
    </el-dialog>
  </Shell>
</template>
