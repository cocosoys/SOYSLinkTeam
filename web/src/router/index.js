import Vue from 'vue'
import Router from 'vue-router'
import soysContext from '@/soys/context'

Vue.use(Router)

/* Layout：wujie 嵌入时主应用 MCERP 提供侧边栏（空 Layout）；直接访问时用完整 Layout（自带侧边栏） */
import RealLayout from '@/layout'
import EmptyLayout from '@/layout/Empty'
import NestedRouterView from '@/layout/NestedRouterView'

// wujie 子应用标记（主应用加载时注入 window.__POWERED_BY_WUJIE__）
export const isWujie = typeof window !== 'undefined' && !!window.__POWERED_BY_WUJIE__
const Layout = isWujie ? EmptyLayout : RealLayout

// 构建目标：SL_SUBAPP=1 → 队伍 ERP 子应用（/soyslinkteam/*）；否则 → SOYSHTTPOverMC-ERP 主模块。
// 两个目标共用一个 Vue 工程，靠路由表切分，打包时死在代码里（DefinePlugin 注入）。
const isSL = process.env.SL_SUBAPP === '1'

/**
 * 模块路由根：本应用所有业务路由 / 组件绑定的根，等于后端菜单 component URL 里
 * 「插件页面前缀之后的第一段」（/web/plugins/SOYSLinkTeam/soyslinkteam/<menuId> → /soyslinkteam）。
 *
 * 队伍子应用不能直接用 soysContext.moduleRoot：契约只描述 owner 插件名（SOYSLinkTeam），
 * 而队伍模块在 MCERP 侧以 identifier SOYSLinkTeam-ERP 登记，MCERP 合成出的模块路由 path
 * 是 /soyslinkteamerp（NameSafe.path 规则），与本子应用实际被下发的 path 前缀
 * /soyslinkteam 不同源 —— 该段由后端 TeamErpExpansion 的 pageDirRoot() 决定，
 * 修改时必须前后端同步（Java 侧常量 = 'soyslinkteam'）。
 */
export const routeRoot = isSL ? '/soyslinkteam' : soysContext.moduleRoot

// 模块根默认落地页（后端 diff 下发后，前端不再持有菜单条目，只登记这一条跳转规则）
const rootRedirect = routeRoot + (isSL ? '/overview' : '/user')

/**
 * 公共路由：所有模式都加载（基础页面 + 首页）。
 * 业务菜单路由不在此列——由下方 routeBindings / staticRoutes 静态登记，
 * 菜单数据本身来自后端 getRouters（router/menuAdapter.js 适配）。
 */
export const constantRoutes = [
  {
    path: '/redirect',
    component: Layout,
    hidden: true,
    children: [
      {
        path: '/redirect/:path(.*)',
        component: () => import('@/views/redirect')
      }
    ]
  },
  {
    path: '/login',
    component: () => import('@/views/login'),
    hidden: true
  },
  {
    path: '/register',
    component: () => import('@/views/register'),
    hidden: true
  },
  {
    path: '/404',
    component: () => import('@/views/error/404'),
    hidden: true
  },
  {
    path: '/401',
    component: () => import('@/views/error/401'),
    hidden: true
  },
  {
    path: '',
    component: Layout,
    redirect: isSL ? rootRedirect : 'index',
    children: [
      {
        path: 'index',
        component: () => import('@/views/index'),
        name: 'Index',
        meta: { title: '首页', icon: 'dashboard', affix: true }
      }
    ]
  },
  // 开发者模板页：只在 ERP 主模块构建里出现（队伍 ERP 子应用不需要）
  ...(isSL ? [] : [{
    path: '/demo',
    component: Layout,
    redirect: '/demo/index',
    children: [
      {
        path: 'index',
        component: () => import('@/views/soyshttpovermcerp/demo/index'),
        name: 'ErpDemo',
        meta: { title: '示例页（开发模板）', icon: 'guide' }
      }
    ]
  }]),
  {
    path: '/lock',
    component: () => import('@/views/lock'),
    hidden: true,
    meta: { title: '锁定屏幕' }
  }
]

/**
 * 前端唯一需要维护的绑定：完整路由 path → Vue 组件。
 *
 * routeBindings 是「纯 path → component 表」——不含 title / icon / alwaysShow / children
 * 等任何展示元数据。菜单的层级、标题、图标、顺序、可见性、权限全部以后端 MCERP
 * MenuRouteServiceImpl 合成的 RouterVO 树为准（GET /auth/getRouters → 按模块裁剪）。
 *
 * 键必须是「完整递归 path」而不是相对段：dir("config") 与其下同名叶子 config（核心配置）
 * 都叫 config，用相对段建表会撞键。目录节点统一用 NestedRouterView（纯 <router-view/>）——
 * 复用 RealLayout 会叠出多层侧边栏，复用 Empty.vue 会叠出多层 100vh 外壳。
 *
 * name 只用于 vue-router 的路由身份（TagsView / keep-alive 缓存键），
 * 与菜单展示无关；后端生成的 name 不参与渲染，见 router/menuAdapter.js。
 */
const slRouteBindings = {
  [routeRoot]: { component: Layout, name: 'SlRoot' },
  // 玩家向玻璃门户（独立全屏 Layout：wujie 下 EmptyLayout 本就无外壳，独立访问时也不套 RuoYi 侧边栏）
  [routeRoot + '/portal']: { component: EmptyLayout, name: 'SlPortal' },
  [routeRoot + '/portal/my-team']: { component: () => import('@/views/soyslinkteam/portal/MyTeam'), name: 'SlPortalMyTeam' },
  [routeRoot + '/overview']: { component: () => import('@/views/soyslinkteam/overview/index'), name: 'SlOverview' },
  [routeRoot + '/team']: { component: () => import('@/views/soyslinkteam/team/index'), name: 'SlTeam' },
  [routeRoot + '/buff']: { component: () => import('@/views/soyslinkteam/buff/index'), name: 'SlBuff' },
  [routeRoot + '/application']: { component: () => import('@/views/soyslinkteam/application/index'), name: 'SlApplication' },
  [routeRoot + '/settings']: { component: () => import('@/views/soyslinkteam/settings/index'), name: 'SlSettings' },
  [routeRoot + '/log']: { component: () => import('@/views/soyslinkteam/log/index'), name: 'SlLog' },
  [routeRoot + '/voice']: { component: () => import('@/views/soyslinkteam/voice/index'), name: 'SlVoice' },
  [routeRoot + '/config']: { component: () => import('@/views/soyslinkteam/config/index'), name: 'SlConfig' }
}

const erpRouteBindings = {
  [routeRoot]: { component: Layout, name: 'SoysErpRoot' },
  [routeRoot + '/user']: { component: () => import('@/views/soyshttpovermcerp/user/index'), name: 'ErpUser' },
  [routeRoot + '/group']: { component: () => import('@/views/soyshttpovermcerp/group/index'), name: 'ErpGroup' },
  [routeRoot + '/apikey']: { component: () => import('@/views/soyshttpovermcerp/apikey/index'), name: 'ErpApiKey' },
  [routeRoot + '/lang']: { component: () => import('@/views/soyshttpovermcerp/lang/index'), name: 'ErpLang' },
  [routeRoot + '/config']: { component: NestedRouterView, name: 'ErpConfig' },
  [routeRoot + '/config/config']: { component: () => import('@/views/soyshttpovermcerp/config/config'), name: 'ConfigConfig' },
  [routeRoot + '/config/language']: { component: () => import('@/views/soyshttpovermcerp/config/language'), name: 'ConfigLanguage' },
  [routeRoot + '/config/pages']: { component: () => import('@/views/soyshttpovermcerp/config/pages'), name: 'ConfigPages' },
  [routeRoot + '/config/eula']: { component: () => import('@/views/soyshttpovermcerp/config/eula'), name: 'ConfigEula' },
  [routeRoot + '/config/gateway']: { component: NestedRouterView, name: 'ErpGateway' },
  [routeRoot + '/config/gateway/gw-config']: { component: () => import('@/views/soyshttpovermcerp/config/gateway/gw-config'), name: 'GwConfig' },
  [routeRoot + '/config/gateway/gw-https']: { component: () => import('@/views/soyshttpovermcerp/config/gateway/gw-https'), name: 'GwHttps' },
  [routeRoot + '/config/gateway/gw-auth']: { component: () => import('@/views/soyshttpovermcerp/config/gateway/gw-auth'), name: 'GwAuth' },
  [routeRoot + '/config/gateway/gw-rate']: { component: () => import('@/views/soyshttpovermcerp/config/gateway/gw-rate'), name: 'GwRate' },
  [routeRoot + '/config/gateway/gw-access']: { component: () => import('@/views/soyshttpovermcerp/config/gateway/gw-access'), name: 'GwAccess' },
  [routeRoot + '/config/gateway/gw-allow']: { component: () => import('@/views/soyshttpovermcerp/config/gateway/gw-allow'), name: 'GwAllow' },
  [routeRoot + '/config/gateway/gw-tls']: { component: () => import('@/views/soyshttpovermcerp/config/gateway/gw-tls'), name: 'GwTls' },
  [routeRoot + '/config/gateway/gw-session']: { component: () => import('@/views/soyshttpovermcerp/config/gateway/gw-session'), name: 'GwSession' }
}

const routeBindings = isSL ? slRouteBindings : erpRouteBindings

/** 对外暴露的纯 path → component 表（供 router/menuAdapter.js 查表）。 */
export const moduleRoutes = Object.keys(routeBindings).reduce((table, fullPath) => {
  table[fullPath] = routeBindings[fullPath].component
  return table
}, {})

/**
 * 由绑定表生成 vue-router 静态路由树（保留静态注册）。
 * 层级由 path 前缀自动推导，前端不再手写 children 嵌套 ——
 * 「层级或图标忘了对齐后端」的回归面被彻底移除。
 * 树里不含 meta.title / meta.icon / alwaysShow：这些是展示元数据，全部来自后端。
 */
function buildStaticRoutes(bindings) {
  const allPaths = Object.keys(bindings)
  if (!bindings[routeRoot]) {
    throw new Error('[SOYS] 组件绑定表缺少模块根：' + routeRoot)
  }
  const build = (fullPath) => {
    const binding = bindings[fullPath]
    const node = {
      path: fullPath === routeRoot ? routeRoot : fullPath.substring(fullPath.lastIndexOf('/') + 1),
      component: binding.component,
      name: binding.name
    }
    // 根路径重定向到第一个业务页（vue-router 行为，不是菜单展示数据）
    if (fullPath === routeRoot) {
      node.redirect = rootRedirect
    }
    // 直接子级：以 fullPath + '/' 开头、且剩余部分不再含 '/'
    const childPaths = allPaths.filter(p =>
      p.indexOf(fullPath + '/') === 0 && p.substring(fullPath.length + 1).indexOf('/') === -1
    )
    if (childPaths.length) {
      node.children = childPaths.map(build)
    }
    return node
  }
  return [build(routeRoot)]
}

/** 仅用于 vue-router 注册；不作为菜单数据源（菜单走后端 RouterVO 树）。 */
export const staticRoutes = buildStaticRoutes(routeBindings)

// 动态路由（预留）：菜单由后端 getRouters 驱动但静态注册，此处保持空
export const dynamicRoutes = []

// 防止连续点击多次路由报错
let routerPush = Router.prototype.push
let routerReplace = Router.prototype.replace
// push
Router.prototype.push = function push(location) {
  return routerPush.call(this, location).catch(err => err)
}
// replace
Router.prototype.replace = function push(location) {
  return routerReplace.call(this, location).catch(err => err)
}

export default new Router({
  // 契约声明插件级 SPA 回退才可用 history；否则 hash，避免深层 URL 刷新 404
  mode: soysContext.capabilities.spaFallback ? 'history' : 'hash',
  base: soysContext.pageBase,
  scrollBehavior: () => ({ y: 0 }),
  routes: constantRoutes.concat(staticRoutes)
})
