<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useSession } from '../stores/session'

const session = useSession()
const route = useRoute()
const router = useRouter()
const open = ref(false)
let timer = 0

const items = [
  { path: '/', title: '首页' },
  { path: '/appointments', title: '住院预约', perm: 'appointment:query' },
  { path: '/board', title: '床位看板', perm: 'bed:view' },
  { path: '/board/public', title: '公共屏', perm: 'bed:board:public' },
  { path: '/contacts', title: '电话通知', any: ['contact:worklist', 'contact:record'] },
  { path: '/surgeries', title: '择期介入', perm: 'surgery:view' },
  { path: '/messages', title: '消息待办', perm: 'notify:view' },
  { path: '/stats', title: '查询统计', perm: 'stats:view' },
  { path: '/wards', title: '病区床位', perm: 'bed:config' },
  { path: '/groups', title: '医疗组', perm: 'group:manage' },
  { path: '/users', title: '用户', perm: 'user:manage' },
  { path: '/roles', title: '角色权限', perm: 'role:manage' },
  { path: '/dicts', title: '字典', perm: 'dict:manage' },
  { path: '/configs', title: '系统参数', perm: 'config:manage' },
  { path: '/audit', title: '审计日志', perm: 'audit:view' },
  { path: '/backups', title: '备份恢复', perm: 'backup:view' },
  { path: '/his', title: 'HIS 适配', perm: 'his:view' }
]

function visible(item: { perm?: string; any?: string[] }) {
  if (item.perm) return session.has(item.perm)
  if (item.any) return session.hasAny(item.any)
  return true
}

function arm() {
  window.clearTimeout(timer)
  const minutes = session.idleMinutes || 30
  timer = window.setTimeout(async () => {
    await session.logout()
    await router.push('/login')
  }, minutes * 60 * 1000)
}

async function logout() {
  await session.logout()
  await router.push('/login')
}

onMounted(() => {
  window.addEventListener('pointerdown', arm)
  window.addEventListener('keydown', arm)
  arm()
})
onBeforeUnmount(() => {
  window.removeEventListener('pointerdown', arm)
  window.removeEventListener('keydown', arm)
  window.clearTimeout(timer)
})
</script>

<template>
  <div class="shell">
    <header class="topbar">
      <el-button class="menu-btn" text style="color:#fff" @click="open = !open">菜单</el-button>
      <div class="brand">
        <strong>宝鸡市中心医院港务区院区</strong>
        <span>心血管内科住院床位预约</span>
      </div>
      <div class="spacer" />
      <span class="top-user">{{ session.realName }} · {{ session.roles.join('、') }}</span>
      <el-button text style="color:#fff" @click="logout">退出</el-button>
    </header>
    <div class="body">
      <aside class="sider" :class="{ open }">
        <el-menu :default-active="route.path" router @select="open = false">
          <el-menu-item v-for="item in items.filter(visible)" :key="item.path" :index="item.path">
            {{ item.title }}
          </el-menu-item>
        </el-menu>
      </aside>
      <main class="main">
        <slot />
      </main>
    </div>
  </div>
</template>
