import { createRouter, createWebHistory } from 'vue-router'
import { useSession } from '../stores/session'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: () => import('../views/LoginView.vue'), meta: { blank: true } },
    { path: '/password', component: () => import('../views/PasswordView.vue'), meta: { blank: true } },
    { path: '/', component: () => import('../views/HomeView.vue') },
    { path: '/appointments', component: () => import('../views/AppointmentsView.vue'), meta: { perm: 'appointment:query' } },
    { path: '/board', component: () => import('../views/BoardView.vue'), meta: { perm: 'bed:view' } },
    { path: '/board/public', component: () => import('../views/PublicBoardView.vue'), meta: { perm: 'bed:board:public', blank: true } },
    { path: '/contacts', component: () => import('../views/ContactsView.vue'), meta: { any: ['contact:worklist', 'contact:record'] } },
    { path: '/surgeries', component: () => import('../views/SurgeryView.vue'), meta: { perm: 'surgery:view' } },
    { path: '/messages', component: () => import('../views/MessagesView.vue'), meta: { perm: 'notify:view' } },
    { path: '/stats', component: () => import('../views/StatsView.vue'), meta: { perm: 'stats:view' } },
    { path: '/wards', component: () => import('../views/WardsView.vue'), meta: { perm: 'bed:config' } },
    { path: '/groups', component: () => import('../views/GroupsView.vue'), meta: { perm: 'group:manage' } },
    { path: '/users', component: () => import('../views/UsersView.vue'), meta: { perm: 'user:manage' } },
    { path: '/roles', component: () => import('../views/RolesView.vue'), meta: { perm: 'role:manage' } },
    { path: '/dicts', component: () => import('../views/DictsView.vue'), meta: { perm: 'dict:manage' } },
    { path: '/configs', component: () => import('../views/ConfigsView.vue'), meta: { perm: 'config:manage' } },
    { path: '/audit', component: () => import('../views/AuditView.vue'), meta: { perm: 'audit:view' } },
    { path: '/backups', component: () => import('../views/BackupView.vue'), meta: { perm: 'backup:view' } },
    { path: '/his', component: () => import('../views/HisView.vue'), meta: { perm: 'his:view' } }
  ]
})

router.beforeEach((to) => {
  const session = useSession()
  if (!session.ready) {
    return true
  }
  if (!session.token) {
    return to.path === '/login' ? true : '/login'
  }
  if (session.mustChangePassword && to.path !== '/password') {
    return '/password'
  }
  if (!session.mustChangePassword && (to.path === '/login' || to.path === '/password')) {
    return '/'
  }
  const perm = to.meta.perm as string | undefined
  const any = to.meta.any as string[] | undefined
  if (perm && !session.has(perm)) {
    return '/'
  }
  if (any && !session.hasAny(any)) {
    return '/'
  }
  return true
})

export default router
