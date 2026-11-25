'use strict'
const path = require('path')

function resolve(dir) {
  return path.join(__dirname, dir)
}

const CompressionPlugin = require('compression-webpack-plugin')
const webpack = require('webpack')

// 构建目标：SL_SUBAPP=1 → SOYSLinkTeam 队伍 ERP 子应用；否则 → SOYSHTTPOverMC-ERP 主模块。
// 两个目标共用同一个 Vue 工程（public/index.html + src/main.js + src/router），
// 只靠路由表与 publicPath/outputDir 区分，不再有独立的多页 HTML 入口。
const isSLSubapp = process.env.SL_SUBAPP === '1'

const name = process.env.VUE_APP_TITLE || (isSLSubapp ? 'SOYSLinkTeam ERP' : 'SOYSHTTPOverMC-ERP') // 网页标题

// 后端接口（仅 dev-server 代理目标，不进生产 bundle；换开发机/后端端口时用
// VUE_APP_PROXY_TARGET 覆盖，无需改代码）
const baseUrl = process.env.VUE_APP_PROXY_TARGET || 'http://localhost:8080'

const port = process.env.port || process.env.npm_config_port || 80 // 端口

// vue.config.js 配置说明
//官方vue.config.js 参考文档 https://cli.vuejs.org/zh/config/#css-loaderoptions
// 这里只列一部分，具体配置参考文档
module.exports = {
  // 部署生产环境和开发环境下的URL。
  // 默认情况下，Vue CLI 会假设你的应用是被部署在一个域名的根路径上
  // 例如 https://www.ruoyi.vip/。如果应用被部署在一个子路径上，你就需要用这个选项指定这个子路径。例如，如果你的应用被部署在 https://www.ruoyi.vip/admin/，则设置 baseUrl 为 /admin/。
  // 生产 publicPath 必须绝对前缀：wujie 微前端 + history 模式下，子应用在深层 URL
  // （如 /web/plugins/SOYSHTTPOverMC-ERP/erp/user）运行，相对路径 "./" 会把异步 chunk
  // 解析到 /web/plugins/SOYSHTTPOverMC-ERP/erp/... → 404 白屏。默认值与插件名一致，
  // 可用 VUE_APP_PUBLIC_PATH 覆盖。dev 保持根路径。
  // SL_SUBAPP=1 时切到 soyslinkteam 附属子应用：独立入口 + 独立输出目录。
  // 注意：子应用前缀必须与宿主挂载段完全同形（大小写敏感）。SOYSHTTPOverMC 按
    // “插件名 / owner” 挂载 jar 内 dist，本插件名是 SOYSLinkTeam，故前缀是大写开头；
    // 写成小写 identifier 会让 HTML 里每一条资源引用都 404，页面全白。
  publicPath: process.env.NODE_ENV === "production"
    ? (process.env.SL_SUBAPP === "1"
        ? (process.env.VUE_APP_PUBLIC_PATH || "/web/plugins/SOYSLinkTeam/")
        : (process.env.VUE_APP_PUBLIC_PATH || "/web/plugins/SOYSHTTPOverMC-ERP/"))
    : "/",
  // 在npm run build 或 yarn build 时 ，生成文件的目录名称（要和baseUrl的生产环境路径一致）（默认dist）
  outputDir: process.env.SL_SUBAPP === "1"
    ? "D:/WorkTools/Project/Minecraft/plugins/spigot/1.12.2/SOYSLinkTeam/src/main/resources/dist"
    : "dist",
  // 用于放置生成的静态资源 (js、css、img、fonts) 的；（项目打包之后，静态资源会放在这个文件夹下）
  assetsDir: 'static',
  // 如果你不需要生产环境的 source map，可以将其设置为 false 以加速生产环境构建。
  productionSourceMap: false,
  transpileDependencies: ['quill'],
  // webpack-dev-server 相关配置
  devServer: {
    host: '0.0.0.0',
    port: port,
    open: true,
    proxy: {
      // detail: https://cli.vuejs.org/config/#devserver-proxy
      [process.env.VUE_APP_BASE_API]: {
        target: baseUrl,
        changeOrigin: true,
        pathRewrite: {
          ['^' + process.env.VUE_APP_BASE_API]: ''
        }
      },
      // springdoc proxy
      '^/v3/api-docs/(.*)': {
        target: baseUrl,
        changeOrigin: true
      }
    },
    disableHostCheck: true
  },
  css: {
    loaderOptions: {
      sass: {
        sassOptions: { outputStyle: "expanded" }
      }
    }
  },
  configureWebpack: {
    name: name,
    resolve: {
      alias: {
        '@': resolve('src')
      }
    },
    // externals：基础库不打包，运行时从主插件公共资源加载（wujie externals 注入）
    // 源代码完全不变，只是打包时不把这些库打进去
    externals: {
      'vue': 'Vue',
      'vuex': 'Vuex',
      'vue-router': 'VueRouter',
      'element-ui': 'ELEMENT'
    },
    plugins: [
      // 把构建目标写进客户端 bundle：路由表据此裁掉不属于本目标的路由与页面 chunk
      // （webpack 会把 process.env.SL_SUBAPP === '1' 判为常量并删掉另一分支）
      new webpack.DefinePlugin({
        'process.env.SL_SUBAPP': JSON.stringify(process.env.SL_SUBAPP || '')
      }),
      // http://doc.ruoyi.vip/ruoyi-vue/other/faq.html#使用gzip解压缩静态文件
      new CompressionPlugin({
        cache: false,                                  // 不启用文件缓存
        test: /\.(js|css|html|jpe?g|png|gif|svg)?$/i,  // 压缩文件格式
        filename: '[path][base].gz[query]',            // 压缩后的文件名
        algorithm: 'gzip',                             // 使用gzip压缩
        minRatio: 0.8,                                 // 压缩比例，小于 80% 的文件不会被压缩
        deleteOriginalAssets: false                    // 压缩后删除原文件
      })
    ],
  },
  chainWebpack(config) {
    config.plugins.delete('preload') // TODO: need test
    config.plugins.delete('prefetch') // TODO: need test

    // set svg-sprite-loader
    config.module
      .rule('svg')
      .exclude.add(resolve('src/assets/icons'))
      .end()
    config.module
      .rule('icons')
      .test(/\.svg$/)
      .include.add(resolve('src/assets/icons'))
      .end()
      .use('svg-sprite-loader')
      .loader('svg-sprite-loader')
      .options({
        symbolId: 'icon-[name]'
      })
      .end()

    config.when(process.env.NODE_ENV !== 'development', config => {
          config
            .plugin('ScriptExtHtmlWebpackPlugin')
            .after('html')
            .use('script-ext-html-webpack-plugin', [{
            // `runtime` must same as runtimeChunk name. default is `runtime`
              inline: /runtime\..*\.js$/
            }])
            .end()

          config.optimization.splitChunks({
            chunks: 'all',
            cacheGroups: {
              libs: {
                name: 'chunk-libs',
                test: /[\\/]node_modules[\\/]/,
                priority: 10,
                chunks: 'initial' // only package third parties that are initially dependent
              },
              elementUI: {
                name: 'chunk-elementUI', // split elementUI into a single package
                test: /[\\/]node_modules[\\/]_?element-ui(.*)/, // in order to adapt to cnpm
                priority: 20 // the weight needs to be larger than libs and app or it will be packaged into libs or app
              },
              commons: {
                name: 'chunk-commons',
                test: resolve('src/components'), // can customize your rules
                minChunks: 3, //  minimum common number
                priority: 5,
                reuseExistingChunk: true
              }
            }
          })
          // 单入口工程（不再走 pages 多页模式），html 插件名仍是 html，
          // ScriptExtHtmlWebpackPlugin 的 after('html') 正常生效：runtime 可独立成包并被内联。
          config.optimization.runtimeChunk('single')
    })
  }
}
