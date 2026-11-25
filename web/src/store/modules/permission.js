/**
 * permission store：后端菜单树 → 前端菜单数据。
 *
 * 数据源：MCERP GET /auth/getRouters 合成的 RouterVO 树，按本模块裁剪后适配
 * （router/menuAdapter.js）。前端不再持有任何菜单展示元数据，也不再调 router.addRoutes ——
 * 业务路由由 router/index.js 的 routeBindings 静态登记，后端只提供「展示什么、怎么排」。
 *
 * 决策②：加载失败（网络异常 / 契约问题 / 缺组件绑定）一律 catch + console.error + 置空，
 * 并始终 resolve 空数组。调用方 .then 跑 next({ ...to, replace: true })，
 * 且 catch 也调 next(...) 跳首页 —— 前端主动兜底，不会把用户卡在路由中间态（NProgress 常驻）。
 * 置空后直接访问深层 URL 会落到 404 页；wujie 嵌入模式侧边栏由主应用提供，不受影响。
 */
import { constantRoutes, routeRoot } from '@/router'
import { getRouters } from '@/api/menu'
import { pickModuleTree, buildMenuTree, normalizeModuleTree } from '@/router/menuAdapter'

const permission = {
  state: {
    routes: [],
    addRoutes: [],
    defaultRoutes: [],
    topbarRouters: [],
    sidebarRouters: []
  },
  mutations: {
    SET_ROUTES: (state, routes) => {
      state.addRoutes = routes
      state.routes = constantRoutes.concat(routes)
    },
    SET_DEFAULT_ROUTES: (state, routes) => {
      state.defaultRoutes = constantRoutes.concat(routes)
    },
    SET_TOPBAR_ROUTES: (state, routes) => {
      state.topbarRouters = routes
    },
    SET_SIDEBAR_ROUTERS: (state, routes) => {
      state.sidebarRouters = routes
    },
  },
  actions: {
    // 生成路由
    GenerateRoutes({ commit }) {
      // 置空：清四个槽；sidebar 只留公共路由（至少保留首页，避免侧边栏整块空白）
      const empty = () => {
        commit('SET_ROUTES', [])
        commit('SET_SIDEBAR_ROUTERS', constantRoutes.slice())
        commit('SET_DEFAULT_ROUTES', [])
        commit('SET_TOPBAR_ROUTERS', [])
        return []
      }

      // 向后端请求路由数据（只在独立访问时走到这里，wujie 模式见 permission.js）
      return getRouters().then(res => {
        const moduleTree = pickModuleTree(res && res.data)
        if (!moduleTree) return empty()

        // 四个槽各调一次 buildMenuTree，拿到四棵互相独立的树：
        // TopNav.childrenMenus 会原地改写 router.children[].path，共享引用会污染侧边栏。
        const tree = () => buildMenuTree([normalizeModuleTree(moduleTree)])
        commit('SET_ROUTES', tree())
        commit('SET_SIDEBAR_ROUTERS', constantRoutes.concat(tree()))
        commit('SET_DEFAULT_ROUTES', tree())
        commit('SET_TOPBAR_ROUTERS', tree())
        return []
      }).catch(err => {
        console.error('[SOYS] 加载后端菜单失败，侧边栏已置空，模块路由根：' + routeRoot, err)
        return empty()
      })
    }
  }
}

export default permission
