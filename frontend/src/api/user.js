import http from './http'

/** 登录：POST /users/login，body: { userName, password } */
export function login(userName, password) {
  return http.post('/users/login', { userName, password })
}

/** 退出：POST /users/logout（需要 Authorization） */
export function logout() {
  return http.post('/users/logout')
}

/** 注册：POST /users，body: { nickName, password } */
export function signUp(nickName, password) {
  return http.post('/users', { nickName, password })
}
