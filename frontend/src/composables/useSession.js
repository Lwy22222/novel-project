import { reactive } from 'vue'
import { TOKEN_KEY } from '../api/http'

const USER_KEY = 'moji_user'

function readStoredUser() {
  try {
    const raw = localStorage.getItem(USER_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

function toSessionUser(userInfo) {
  const name = userInfo.nickName || userInfo.userName || '读者'
  return {
    id: userInfo.id,
    userName: userInfo.userName || '',
    name,
    initial: name.slice(0, 1),
    avatarUrl: userInfo.avaterUrl || userInfo.avatarUrl || '',
  }
}

export const session = reactive({
  token: localStorage.getItem(TOKEN_KEY) || '',
  user: readStoredUser(),

  setAuth(token, userInfo) {
    this.token = token || ''
    this.user = userInfo ? toSessionUser(userInfo) : null
    if (this.token) localStorage.setItem(TOKEN_KEY, this.token)
    else localStorage.removeItem(TOKEN_KEY)
    if (this.user) localStorage.setItem(USER_KEY, JSON.stringify(this.user))
    else localStorage.removeItem(USER_KEY)
  },

  clear() {
    this.token = ''
    this.user = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  },
})
