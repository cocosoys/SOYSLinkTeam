import axios from 'axios'
import { Message } from 'element-ui'
import soysContext from '@/soys/context'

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

service.interceptors.response.use(res => {
  const code = res.data.code || 200
  if (code === 200) return res.data
  Message.error(res.data.msg || '请求失败')
  return Promise.reject(new Error(res.data.msg || 'error'))
}, error => {
  const status = error.response && error.response.status
  if (status === 401 || status === 403) {
    if (window.SoysAuth) window.SoysAuth.openLogin()
    return Promise.reject(error)
  }
  Message.error((error.response && error.response.data && error.response.data.msg) || '网络异常')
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
