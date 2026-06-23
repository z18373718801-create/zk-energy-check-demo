import { defineStore } from 'pinia'
import { api } from '@/services/api'

export const useUserStore = defineStore('user', {
  state: () => ({
    name: localStorage.getItem('zk_user_name') || '',
    role: localStorage.getItem('zk_user_role') || ''
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.name)
  },
  actions: {
    async login(username: string, password = '123456') {
      const user = await api.login(username, password)
      this.name = user.name
      this.role = user.role
      localStorage.setItem('zk_user_name', user.name)
      localStorage.setItem('zk_user_role', user.role)
    },
    logout() {
      this.name = ''
      this.role = ''
      localStorage.removeItem('zk_user_name')
      localStorage.removeItem('zk_user_role')
    }
  }
})
