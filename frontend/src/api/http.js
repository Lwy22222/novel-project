import axios from 'axios'

const TOKEN_KEY = 'moji_token'

const http = axios.create({
  baseURL: '/api',
  timeout: 10000,
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) {
    config.headers.Authorization = token
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const payload = response.data
    if (payload && typeof payload.code === 'number') {
      if (payload.code !== 200) {
        return Promise.reject(new Error(payload.message || '请求失败'))
      }
      return payload.data
    }
    return payload
  },
  (error) => {
    const message =
      error.response?.data?.message ||
      error.message ||
      '网络异常，请稍后重试'
    return Promise.reject(new Error(message))
  },
)

export { TOKEN_KEY }
export default http
