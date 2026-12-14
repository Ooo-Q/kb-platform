import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

const TOKEN_KEY = 'kb_token'
const USER_KEY = 'kb_user'

export interface UserInfo {
  id: number
  username: string
  nickname?: string
  roles: string[]
  email?: string | null
}

function readUser(): UserInfo | null {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw) {
    return null
  }
  try {
    return JSON.parse(raw) as UserInfo
  } catch {
    return null
  }
}

/**
 * 登录状态：token 同时存 localStorage 与 Pinia（单 token，无 refresh token）。
 */
export const useUserStore = defineStore('user', () => {
  const token = ref<string>(localStorage.getItem(TOKEN_KEY) ?? '')
  const user = ref<UserInfo | null>(readUser())

  const isLoggedIn = computed(() => token.value.length > 0)
  const isAdmin = computed(() => user.value?.roles.includes('ADMIN') ?? false)

  function setToken(value: string) {
    token.value = value
    if (value) {
      localStorage.setItem(TOKEN_KEY, value)
    } else {
      localStorage.removeItem(TOKEN_KEY)
    }
  }

  function setUser(value: UserInfo | null) {
    user.value = value
    if (value) {
      localStorage.setItem(USER_KEY, JSON.stringify(value))
    } else {
      localStorage.removeItem(USER_KEY)
    }
  }

  function login(payload: { token: string; user: UserInfo }) {
    setToken(payload.token)
    setUser(payload.user)
  }

  function logout() {
    setToken('')
    setUser(null)
  }

  return { token, user, isLoggedIn, isAdmin, setToken, setUser, login, logout }
})
