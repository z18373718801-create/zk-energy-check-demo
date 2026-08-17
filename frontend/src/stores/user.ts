import { defineStore } from 'pinia'
import { api } from '@/services/api'

type UserPayload = {
  name: string
  realName?: string
  role: string
  customerId?: string | number | null
  companyName?: string | null
  token?: string
  menus?: Record<string, any>[]
  permissions?: string[]
}

const readJson = <T>(key: string, defaultValue: T): T => {
  try {
    const text = localStorage.getItem(key)
    return text ? (JSON.parse(text) as T) : defaultValue
  } catch {
    return defaultValue
  }
}

const collectPaths = (menus: Record<string, any>[] = [], result: string[] = []) => {
  menus.forEach((menu) => {
    if (menu.path) result.push(String(menu.path))
    if (Array.isArray(menu.children)) collectPaths(menu.children, result)
  })
  return result
}

const readToken = () => {
  const token = localStorage.getItem('zk_user_token') || ''
  if (!token || token.startsWith('session-token-')) return token
  ;['zk_user_name', 'zk_user_real_name', 'zk_user_role', 'zk_user_customer_id', 'zk_user_company_name', 'zk_user_token', 'zk_user_menus', 'zk_user_permissions'].forEach((key) => {
    localStorage.removeItem(key)
  })
  return ''
}

const initialToken = readToken()

export const useUserStore = defineStore('user', {
  state: () => ({
    name: initialToken ? localStorage.getItem('zk_user_name') || '' : '',
    realName: initialToken ? localStorage.getItem('zk_user_real_name') || '' : '',
    role: initialToken ? localStorage.getItem('zk_user_role') || '' : '',
    customerId: initialToken ? localStorage.getItem('zk_user_customer_id') || '' : '',
    companyName: initialToken ? localStorage.getItem('zk_user_company_name') || '' : '',
    token: initialToken,
    menus: initialToken ? readJson<Record<string, any>[]>('zk_user_menus', []) : [],
    permissions: initialToken ? readJson<string[]>('zk_user_permissions', []) : []
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.name && state.token),
    menuPaths: (state) => (state.permissions.length ? state.permissions : collectPaths(state.menus)),
    firstVisiblePath(): string {
      const paths = this.menuPaths.filter((path: string) => path && path !== '/')
      return paths.includes('/dashboard') ? '/dashboard' : paths[0] || '/dashboard'
    }
  },
  actions: {
    canAccess(path: string) {
      if (!path || path === '/login') return true
      if (this.role === '系统管理员') return true
      const paths = this.menuPaths
      if (!paths.length) return true
      // AI management is displayed under 系统设置 in the new navigation,
      // while existing sessions still carry the V22 /ai-management paths.
      if (path.startsWith('/settings/ai-management')) {
        const legacyPath = path.replace('/settings/ai-management', '/ai-management')
        return paths.includes('/settings/ai-management') || paths.includes('/ai-management') || paths.includes(path) || paths.some((item) => item === legacyPath || item.startsWith(`${legacyPath}/`))
      }
      if (path.startsWith('/basic/customers/')) return paths.includes('/basic/customers')
      if (path.startsWith('/data-analysis/alerts')) return paths.includes('/data-analysis/alerts') || paths.includes('/profile-analysis/alerts')
      if (path.startsWith('/report-analysis/results')) return paths.includes('/report-analysis/tasks')
      return paths.includes(path)
    },
    saveSession(user: UserPayload) {
      this.name = user.name
      this.realName = user.realName || ''
      this.role = user.role
      this.customerId = user.customerId == null ? '' : String(user.customerId)
      this.companyName = user.companyName || ''
      this.token = user.token || ''
      this.menus = user.menus || []
      this.permissions = user.permissions || collectPaths(this.menus)
      localStorage.setItem('zk_user_name', this.name)
      localStorage.setItem('zk_user_real_name', this.realName)
      localStorage.setItem('zk_user_role', this.role)
      localStorage.setItem('zk_user_customer_id', this.customerId)
      localStorage.setItem('zk_user_company_name', this.companyName)
      localStorage.setItem('zk_user_token', this.token)
      localStorage.setItem('zk_user_menus', JSON.stringify(this.menus))
      localStorage.setItem('zk_user_permissions', JSON.stringify(this.permissions))
    },
    async login(username: string, password: string) {
      const user = await api.login(username, password)
      this.saveSession(user as UserPayload)
    },
    async register(payload: Record<string, any>) {
      const user = await api.register(payload)
      this.saveSession(user as UserPayload)
    },
    async refreshProfile() {
      if (!this.token) return
      const user = await api.getCurrentUser()
      this.saveSession(user as UserPayload)
    },
    logout() {
      this.name = ''
      this.realName = ''
      this.role = ''
      this.customerId = ''
      this.companyName = ''
      this.token = ''
      this.menus = []
      this.permissions = []
      localStorage.removeItem('zk_user_name')
      localStorage.removeItem('zk_user_real_name')
      localStorage.removeItem('zk_user_role')
      localStorage.removeItem('zk_user_customer_id')
      localStorage.removeItem('zk_user_company_name')
      localStorage.removeItem('zk_user_token')
      localStorage.removeItem('zk_user_menus')
      localStorage.removeItem('zk_user_permissions')
    }
  }
})
