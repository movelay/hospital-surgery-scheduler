<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useSession } from '../stores/session'

const session = useSession()
const router = useRouter()
const loading = ref(false)
const form = reactive({ oldPassword: '', newPassword: '', again: '' })

async function submit() {
  if (form.newPassword !== form.again) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  loading.value = true
  try {
    await session.changePassword(form.oldPassword, form.newPassword)
    ElMessage.success('密码已更新，请使用新密码继续')
    await router.push('/')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login">
    <section>
      <h1>修改密码</h1>
      <p class="sub">首次登录或管理员重置后必须修改密码。新密码至少 8 位，并同时包含大写字母、小写字母和数字。旧登录立即失效。</p>
      <el-form @submit.prevent="submit">
        <el-form-item label="原密码"><el-input v-model="form.oldPassword" type="password" show-password /></el-form-item>
        <el-form-item label="新密码"><el-input v-model="form.newPassword" type="password" show-password /></el-form-item>
        <el-form-item label="确认新密码"><el-input v-model="form.again" type="password" show-password /></el-form-item>
        <el-button type="primary" :loading="loading" style="width:100%" @click="submit">保存并继续</el-button>
      </el-form>
    </section>
  </div>
</template>

<style scoped>
.login { min-height: 100vh; display: grid; place-items: center; background: #f3f6fb; }
section { width: min(460px, calc(100% - 32px)); background: #fff; border-radius: 16px; padding: 28px; border: 1px solid #d7e1ec; }
h1 { margin: 0 0 8px; color: #0b3a6e; }
.sub { color: #5d6b7a; line-height: 1.6; }
</style>
