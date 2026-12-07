<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useSession } from '../stores/session'

const session = useSession()
const router = useRouter()
const loading = ref(false)
const form = reactive({ username: '', password: '' })

async function submit() {
  loading.value = true
  try {
    await session.login(form.username.trim(), form.password)
    await router.push(session.mustChangePassword ? '/password' : '/')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login">
    <section>
      <p class="org">宝鸡市中心医院 · 港务区院区</p>
      <h1>心血管内科住院床位预约</h1>
      <p class="sub">局域网内部系统。请使用科室发放的账号登录。初始口令仅在首次初始化说明中配置，不在页面预置。</p>
      <el-form @submit.prevent="submit">
        <el-form-item label="用户名">
          <el-input v-model="form.username" autocomplete="username" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password autocomplete="current-password" @keyup.enter="submit" />
        </el-form-item>
        <el-button type="primary" :loading="loading" style="width:100%" @click="submit">登录</el-button>
      </el-form>
    </section>
  </div>
</template>

<style scoped>
.login { min-height: 100vh; display: grid; place-items: center; background: linear-gradient(160deg, #0b3a6e, #1d6fbf 55%, #f3f6fb 55%); }
section { width: min(420px, calc(100% - 32px)); background: #fff; border-radius: 16px; padding: 28px; box-shadow: 0 12px 40px rgba(7, 24, 45, 0.18); }
.org { margin: 0; color: #5d6b7a; }
h1 { margin: 6px 0 8px; color: #0b3a6e; font-size: 26px; }
.sub { color: #5d6b7a; line-height: 1.6; }
</style>
