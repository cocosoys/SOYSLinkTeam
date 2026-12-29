import axios from 'axios'
import { Message } from 'element-ui'
import soysContext from '@/soys/context'

/**
 * 玩家门户专用请求层（对接后端 PlayerPortalController：/user/*）。
 *
 * 与 ERP 的 api/soyslinkteam.js 相互独立：
 * 1. Token 读取优先 window.SoysAuth.getToken()（soys-auth.js 登录后写入 localStorage 'soys_token'），
 *    回退 Cookie soys_session / Admin-Token；
 * 2. 401 不跳转 RuoYi /login 后台登录页，统一弹 core 自带 SoysAuth.openLogin() 登录窗（带并发去重锁）；
 * 3. 403 / 业务失败弹出后端返回的具体原因（如「队伍已满」「口令错误」「请先在服务器内上线」）。
 */
const service = axios.create({
  baseURL: soysContext.apiBaseURL || '/api/plugins/SOYSLinkTeam',
  timeout: 25000,
  headers: { 'Content-Type': 'application/json;charset=utf-8' }
})

let loginOpening = null

function readToken() {
  try {
    if (typeof window !== 'undefined' && window.SoysAuth && typeof window.SoysAuth.getToken === 'function') {
      const t = window.SoysAuth.getToken()
      if (t) return t
    }
  } catch (e) { /* ignore */ }
  const cookies = document.cookie ? document.cookie.split(';') : []
  const match = (name) => {
    for (const item of cookies) {
      const pair = item.trim().split('=')
      if (pair[0] === name && pair[1]) {
        try { return decodeURIComponent(pair.slice(1).join('=')) } catch (e) { return pair[1] }
      }
    }
    return ''
  }
  return match('soys_session') || match('Admin-Token') || ''
}

/** 弹 core 登录窗（并发去重：同一时间只打开一个登录弹窗）。 */
export function openPlayerLogin() {
  if (typeof window === 'undefined' || !window.SoysAuth || typeof window.SoysAuth.openLogin !== 'function') {
    Message.warning('登录组件未就绪，请刷新页面重试')
    return Promise.resolve(false)
  }
  if (loginOpening) return loginOpening
  loginOpening = Promise.resolve()
    .then(() => window.SoysAuth.openLogin())
    .catch(() => false)
    .then(ok => {
      loginOpening = null
      return ok
    })
  return loginOpening
}

function handleAuthError(status, body) {
  if (status === 401 || (body && body.code === 401)) {
    openPlayerLogin()
    const msg = (body && body.msg) || '请先登录'
    return Promise.reject(Object.assign(new Error(msg), { code: 401, auth: true }))
  }
  if (status === 403 || (body && body.code === 403)) {
    const msg = (body && body.msg) || '暂无操作权限：请确认已在服务器上线且拥有对应队伍权限'
    Message.warning(msg)
    return Promise.reject(Object.assign(new Error(msg), { code: 403 }))
  }
  return null
}

service.interceptors.request.use(
  config => {
    const token = readToken()
    if (token) config.headers['Authorization'] = 'Bearer ' + token
    return config
  },
  error => Promise.reject(error)
)

service.interceptors.response.use(
  response => {
    const res = response.data
    if (res === null || typeof res !== 'object') return res
    const code = res.code
    if (code === undefined || code === null || code === 200) {
      return res
    }
    const authErr = handleAuthError(code, res)
    if (authErr) return authErr
    const msg = res.msg || '操作未完成，请稍后重试'
    Message({ message: msg, type: 'warning', duration: 4000 })
    return Promise.reject(Object.assign(new Error(msg), { code, body: res }))
  },
  error => {
    const status = (error.response && error.response.status) || 0
    const body = (error.response && error.response.data) || null
    const authErr = handleAuthError(status, body)
    if (authErr) return authErr
    let msg = (body && body.msg) || error.message || '网络异常，请稍后重试'
    if (status === 404) msg = '请求接口不存在，请确认插件已更新并重启服务端'
    Message({ message: msg, type: 'error', duration: 4000 })
    return Promise.reject(error)
  }
)

export default {
  overview() {
    return service.get('/user/overview')
  },
  teams(params) {
    return service.get('/user/teams', { params })
  },
  teamDetail(id) {
    return service.get('/user/teams/' + encodeURIComponent(id))
  },
  create(name) {
    return service.post('/user/create', { name })
  },
  apply(teamId, message) {
    return service.post('/user/apply', { teamId, message: message || '' })
  },
  join(teamId, password) {
    return service.post('/user/join', { teamId, password: password || '' })
  },
  cancelApplication(teamId) {
    return service.post('/user/application/cancel', null, { params: { teamId } })
  },
  approve(playerId) {
    return service.post('/user/application/approve', { playerId })
  },
  reject(playerId, reason) {
    return service.post('/user/application/reject', { playerId, reason: reason || '' })
  },
  leave() {
    return service.post('/user/leave')
  }
}
