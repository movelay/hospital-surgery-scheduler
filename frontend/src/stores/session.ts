import { defineStore } from 'pinia'
import { getData, postData } from '../api'

export interface LoginResult {
  token: string
  mustChangePassword: boolean
  realName: string
  username: string
  roles: string[]
  permissions: string[]
}

interface MeResult {
  id: number
  username: string
  realName: string
  mustChangePassword: boolean
  roles: string[]
  permissions: string[]
}

interface PublicConfig {
  reviewEnabled: boolean
  idCardEnabled: boolean
  idleMinutes: number
  hisNotice: string
}

export const useSession = defineStore('session', {
  state: () => ({
    token: sessionStorage.getItem('bed_token') || '',
    username: '',
    realName: '',
    roles: [] as string[],
    permissions: [] as string[],
    mustChangePassword: false,
    idleMinutes: 30,
    idCardEnabled: false,
    reviewEnabled: true,
    hisNotice: '床位由人工维护，可能与 HIS 存在时间差',
    ready: false
  }),
  actions: {
    has(code: string) {
      return this.permissions.includes(code)
    },
    hasAny(codes: string[]) {
      return codes.some((code) => this.has(code))
    },
    apply(result: LoginResult) {
      this.token = result.token
      this.username = result.username
      this.realName = result.realName
      this.roles = result.roles
      this.permissions = result.permissions
      this.mustChangePassword = result.mustChangePassword
      sessionStorage.setItem('bed_token', result.token)
    },
    async loadPublic() {
      const config = await getData<PublicConfig>('/api/configs/public')
      this.reviewEnabled = config.reviewEnabled
      this.idCardEnabled = config.idCardEnabled
      this.idleMinutes = config.idleMinutes || 30
      this.hisNotice = config.hisNotice
    },
    async login(username: string, password: string) {
      const result = await postData<LoginResult>('/api/auth/login', { username, password })
      this.apply(result)
      await this.loadPublic()
      this.ready = true
    },
    async restore() {
      if (!this.token) {
        this.ready = true
        return
      }
      try {
        const me = await getData<MeResult>('/api/auth/me')
        this.username = me.username
        this.realName = me.realName
        this.roles = me.roles
        this.permissions = me.permissions
        this.mustChangePassword = me.mustChangePassword
        await this.loadPublic()
      } catch {
        this.clear()
      } finally {
        this.ready = true
      }
    },
    async changePassword(oldPassword: string, newPassword: string) {
      const result = await postData<LoginResult>('/api/auth/change-password', { oldPassword, newPassword })
      this.apply(result)
    },
    async logout() {
      try {
        if (this.token) {
          await postData<void>('/api/auth/logout')
        }
      } catch {
        /* 会话已失效时仍清理本地状态 */
      }
      this.clear()
    },
    clear() {
      this.token = ''
      this.username = ''
      this.realName = ''
      this.roles = []
      this.permissions = []
      this.mustChangePassword = false
      sessionStorage.removeItem('bed_token')
    }
  }
})
