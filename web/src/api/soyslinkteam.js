import axios from 'axios'
import { Message } from 'element-ui'
import soysContext from '@/soys/context'
import errorCode from '@/utils/errorCode'

// 轻量 axios：baseURL 走 SOYS 契约 apiBaseURL（由 window.SOYS_CONTEXT.apiFullPrefix 注入，生产 = /api/plugins/SOYSLinkTeam，大写、大小写敏感）
const service = axios.create({
  baseURL: soysContext.apiBaseURL,
  timeout: 15000
})

function readToken() {
  const m = document.cookie.match(/(?:^|;\s*)Admin-Token=([^;]+)/)
  return m ? decodeURIComponent(m[1]) : ''
}

service.interceptors.request.use(config => {
  const token = readToken()
  if (token) config.headers['Authorization'] = 'Bearer ' + token
  return config
})

// 响应拦截器：与 utils/request.js 保持同一套语义
// 网关（SOYSHTTPOverMC ApiRegistry）对权限/限流等拒绝一律返回 HTTP 200 + 业务码信封，
// 因此这里必须按「业务码 → 标准文案」映射，不能直接回显 res.data.msg（那是后端审计信息，
// 形如「无权限访问: xxx（需要 soyslinkteam.admin）」）。
service.interceptors.response.use(res => {
  const code = res.data.code || 200
  if (code === 200) return res.data
  // 401：会话失效 → 复用主插件 SoysAuth 登录窗（与 utils/request.js 行为一致）
  if (code === 401) {
    if (typeof window !== 'undefined' && window.SoysAuth) window.SoysAuth.openLogin()
    return Promise.reject(new Error(errorCode['401']))
  }
  // 403：已登录但无权限 → 只给标准文案，不暴露 apiName / 权限节点
  if (code === 403) {
    Message.warning(errorCode['403'])
    return Promise.reject(new Error(errorCode['403']))
  }
  const msg = errorCode[code] || res.data.msg || errorCode['default']
  Message.error(msg)
  return Promise.reject(new Error(msg))
}, error => {
  const status = error.response && error.response.status
  if (status === 401 || status === 403) {
    if (typeof window !== 'undefined' && window.SoysAuth) window.SoysAuth.openLogin()
    return Promise.reject(error)
  }
  const msg = errorCode[status] ||
    (error.response && error.response.data && error.response.data.msg) || '网络异常'
  Message.error(msg)
  return Promise.reject(error)
})

/* ================= 插件配置（配置文件可视化编辑） ================= */
/* 端点挂载在 owner 命名空间 /api/plugins/SOYSLinkTeam/erp/config/*（经 TeamErpExpansion 注册） */
export function listConfigFiles() {
  return service({ url: '/erp/config/files', method: 'get' })
}
export function loadConfigFile(file) {
  return service({ url: '/erp/config/load', method: 'get', params: { file } })
}
export function saveConfigFile(file, data) {
  return service({ url: '/erp/config/save', method: 'post', params: { file }, data })
}

export default service
