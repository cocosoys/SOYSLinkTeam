import router from './router'
import store from './store'
import { Message } from 'element-ui'
import NProgress from 'nprogress'
import 'nprogress/nprogress.css'
import { getToken } from '@/utils/auth'
import { isPathMatch } from '@/utils/validate'
import { isRelogin } from '@/utils/request'

NProgress.configure({ showSpinner: false })

const whiteList = ['/login', '/register']

const isWhiteList = (path) => {
  return whiteList.some(pattern => isPathMatch(pattern, path))
}

// wujie 嵌入：主应用 MCERP 已统一鉴权，子应用不做自己的登录跳转
const isWujie = typeof window !== 'undefined' && !!window.__POWERED_BY_WUJIE__

router.beforeEach((to, from, next) => {
  NProgress.start()

  // 玩家门户（独立单页、不套 RuoYi Layout）：不走 MCERP 后台 GetInfo / 菜单树守卫，
  // 也不因缺少后台角色强制跳 RuoYi /login。玩家身份与登录凭证由页面内 SoysAuth 会话
  // 和 /user/* 接口 401 弹窗自行闭环，与 ERP 管理面完全隔离。
  if (to.matched.some(r => r.meta && r.meta.playerPortal)) {
    NProgress.done()
    next()
    return
  }

  if (isWujie) {
    // wujie 模式：路由已在 constantRoutes 静态写死，主应用统一鉴权，直接放行
    next()
    return
  }
  if (getToken()) {
    to.meta.title && store.dispatch('settings/setTitle', to.meta.title)
    const isLock = store.getters.isLock
    /* has token*/
    if (to.path === '/login') {
      next({ path: '/' })
      NProgress.done()
    } else if (isWhiteList(to.path)) {
      next()
    } else if (isLock && to.path !== '/lock') {
      next({ path: '/lock' })
      NProgress.done()
    } else if (!isLock && to.path === '/lock') {
      next({ path: '/' })
      NProgress.done()
    } else {
      if (store.getters.roles.length === 0) {
        isRelogin.show = true
        store.dispatch('GetInfo').then(() => {
          isRelogin.show = false
          // 路由已由 routeBindings 静态注册，GenerateRoutes 只负责拉后端菜单树填 store 四个槽
          // （wujie 模式下 main.js 不碰 SET_SIDEBAR_ROUTERS，侧边栏由主应用提供）。
          // GenerateRoutes 始终 resolve 空数组，因此这里只需保证下一步一定被执行。
          store.dispatch('GenerateRoutes').then(() => {
            next({ ...to, replace: true })
          }).catch(() => {
            NProgress.done()
            next({ ...to, replace: true })
          })
        }).catch(err => {
          store.dispatch('LogOut').then(() => {
            Message.error(err)
            next({ path: '/' })
          })
        })
      } else {
        next()
      }
    }
  } else {
    if (isWhiteList(to.path)) {
      next()
    } else {
      next(`/login?redirect=${encodeURIComponent(to.fullPath)}`)
      NProgress.done()
    }
  }
})

router.afterEach(() => {
  NProgress.done()
})
