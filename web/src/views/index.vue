<template>
  <div class="app-container home">
    <el-row :gutter="20">
      <el-col :sm="24" :lg="16" style="padding-left: 20px">
        <h2>{{ title }}</h2>
        <p>
          欢迎回来，<b>{{ nickName || name }}</b>。{{ intro }}
        </p>
      </el-col>
      <el-col :sm="24" :lg="8">
        <el-card shadow="hover" style="margin-top: 20px">
          <div slot="header"><b>快捷入口</b></div>
          <div style="line-height: 2.4">
            <el-button
              v-for="link in links"
              :key="link.path"
              :type="link.type"
              size="mini"
              plain
              :icon="link.icon"
              @click="go(link.path)"
            >{{ link.title }}</el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script>
import { mapGetters } from 'vuex'
import { routeRoot } from '@/router'

// 构建目标：SL_SUBAPP=1 → 队伍 ERP 子应用；否则 → SOYSHTTPOverMC-ERP 主模块
const isSL = process.env.SL_SUBAPP === '1'

/**
 * 快捷入口路径一律由 routeRoot 派生，不再写死 /soyshttpovermcerp/... 字面量：
 * 路由根来自契约 / 构建目标（router/index.js），后端改模块标识或页面前缀时这里自动跟随。
 */
const SL_LINKS = [
  { title: '管理概览', path: routeRoot + '/overview', type: 'primary', icon: 'el-icon-data-line' },
  { title: '队伍管理', path: routeRoot + '/team', type: 'success', icon: 'el-icon-user' },
  { title: '操作日志', path: routeRoot + '/log', type: 'warning', icon: 'el-icon-document' },
  { title: '队伍语音', path: routeRoot + '/voice', type: 'info', icon: 'el-icon-microphone' }
]

const ERP_LINKS = [
  { title: '用户列表', path: routeRoot + '/user', type: 'primary', icon: 'el-icon-user' },
  { title: '权限组列表', path: routeRoot + '/group', type: 'success', icon: 'el-icon-key' },
  { title: 'APIKEY 管理', path: routeRoot + '/apikey', type: 'warning', icon: 'el-icon-lock' },
  { title: '语言管理', path: routeRoot + '/lang', type: 'info', icon: 'el-icon-document' }
]

export default {
  name: 'Index',
  data() {
    return {
      title: isSL ? 'SOYSLinkTeam 队伍管理台' : 'SOYSHTTPOverMC ERP 管理台',
      intro: isSL
        ? '这里是 SOYSLinkTeam 的 ERP 管理界面，提供队伍、增幅、申请与语音的统一管理。'
        : '这里是 SOYSHTTPOverMC 的 ERP 专属管理界面，提供用户权限、权限组与 X-API-KEY 的统一管理。',
      links: isSL ? SL_LINKS : ERP_LINKS
    }
  },
  computed: {
    ...mapGetters(['name', 'nickName'])
  },
  methods: {
    go(path) {
      // wujie 模式：通知主应用跳；直接访问：子应用自己 router.push
      if (window.__POWERED_BY_WUJIE__ && window.$wujie && window.$wujie.bus) {
        window.$wujie.bus.$emit('router-push', path)
      } else {
        this.$router.push(path)
      }
    }
  }
}
</script>
