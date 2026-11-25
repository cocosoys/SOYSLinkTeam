<template>
  <config-layout title="核心配置" file="config.yml" :help-map="helpMap" :dirty="dirty"
                 :loading="loading" :saving="saving" @reload="reload" @save="save">

    <!-- ready 守卫：首次渲染 model 尚为空、或个别节点缺失时，先不渲染深链表单，避免 TypeError 白屏 -->
    <div v-if="ready">

      <!-- ============ 通用 ============ -->
      <el-card shadow="never" class="mb">
        <div slot="header">通用 (general)</div>
        <el-form label-width="170px" size="small">
          <el-form-item label="消息语言">
            <el-input v-model="model.general.language" style="width:200px" />
            <div class="hint">对应 language/&lt;language&gt;.yml，内置 zh_cn / en_us。</div>
          </el-form-item>
          <el-form-item label="调试模式">
            <el-switch v-model="model.general.debug" />
            <div class="hint">开启后控制台输出存储读写、队伍装载/卸载等详细日志。</div>
          </el-form-item>
        </el-form>
      </el-card>

      <!-- ============ 数据存储 - 内存 ============ -->
      <el-card shadow="never" class="mb">
        <div slot="header">数据存储 - 内存策略 (storage.memory)</div>
        <el-form label-width="200px" size="small">
          <el-form-item label="队伍活跃存活时间(分钟)">
            <el-input-number v-model="model.storage.memory['active-timeout']" :min="0" />
            <div class="hint">队伍在此时间内无成员活动，写回存储并从内存卸载。</div>
          </el-form-item>
          <el-form-item label="活跃检测间隔(秒)">
            <el-input-number v-model="model.storage.memory['check-interval']" :min="1" />
          </el-form-item>
          <el-form-item label="自动保存间隔(秒)">
            <el-input-number v-model="model.storage.memory['auto-save-interval']" :min="0" />
            <div class="hint">0 = 关闭，仅在卸载与关服时保存（默认 300）。</div>
          </el-form-item>
          <el-form-item label="上线即装载">
            <el-switch v-model="model.storage.memory['load-on-join']" />
            <div class="hint">玩家上线即装载其队伍，PAPI 变量立即可用（推荐）。</div>
          </el-form-item>
          <el-form-item label="在线时常驻内存">
            <el-switch v-model="model.storage.memory['keep-loaded-while-online']" />
            <div class="hint">队伍内有人在线时禁止卸载，避免频繁装卸（推荐）。</div>
          </el-form-item>
        </el-form>
      </el-card>

      <!-- ============ 数据存储 - 后端 ============ -->
      <el-card shadow="never" class="mb">
        <div slot="header">数据存储 - 后端 (storage.backends)</div>
        <el-form label-width="170px" size="small">
          <el-divider content-position="left">YAML 后端（默认启用，零依赖）</el-divider>
          <el-form-item label="启用 YAML">
            <el-switch v-model="model.storage.backends.yaml.enabled" />
          </el-form-item>
          <el-form-item label="YAML 数据文件">
            <el-input v-model="model.storage.backends.yaml.file" style="width:280px" />
          </el-form-item>
          <el-form-item label="保存前备份">
            <el-switch v-model="model.storage.backends.yaml['backup-on-save']" />
          </el-form-item>

          <el-divider content-position="left">SQLite 后端</el-divider>
          <el-form-item label="启用 SQLite">
            <el-switch v-model="model.storage.backends.sqlite.enabled" />
          </el-form-item>
          <el-form-item label="SQLite 数据库文件">
            <el-input v-model="model.storage.backends.sqlite.file" style="width:280px" />
          </el-form-item>
          <el-form-item label="SQLite 表前缀">
            <el-input v-model="model.storage.backends.sqlite['table-prefix']" style="width:200px" />
          </el-form-item>

          <el-divider content-position="left">MySQL 后端（优先级最高）</el-divider>
          <el-form-item label="启用 MySQL">
            <el-switch v-model="model.storage.backends.mysql.enabled" />
            <div class="hint">启用后自动成为主存储（MYSQL &gt; SQLITE &gt; YAML）。</div>
          </el-form-item>
          <el-form-item label="JDBC 连接串">
            <el-input v-model="model.storage.backends.mysql.url" style="width:100%" />
          </el-form-item>
          <el-form-item label="MySQL 用户名">
            <el-input v-model="model.storage.backends.mysql.username" style="width:200px" />
          </el-form-item>
          <el-form-item label="MySQL 密码">
            <el-input v-model="model.storage.backends.mysql.password" show-password style="width:200px" />
          </el-form-item>
          <el-form-item label="MySQL 表前缀">
            <el-input v-model="model.storage.backends.mysql['table-prefix']" style="width:200px" />
          </el-form-item>
          <el-form-item label="连接保活间隔(秒)">
            <el-input-number v-model="model.storage.backends.mysql['keepalive-interval']" :min="0" />
            <div class="hint">0 = 关闭。</div>
          </el-form-item>
        </el-form>
      </el-card>

      <!-- ============ 数据存储 - 镜像与备份 ============ -->
      <el-card shadow="never" class="mb">
        <div slot="header">数据存储 - 镜像与备份 (storage.mirror / storage.backup)</div>
        <el-form label-width="180px" size="small">
          <el-divider content-position="left">辅助存储镜像写入</el-divider>
          <el-form-item label="启用写入镜像">
            <el-switch v-model="model.storage.mirror.enabled" />
            <div class="hint">主存储写成功后同步到其余启用的辅助存储（热备份/降级）。</div>
          </el-form-item>
          <el-form-item label="镜像异步写入">
            <el-switch v-model="model.storage.mirror.async" />
          </el-form-item>
          <el-form-item label="启动时全量同步">
            <el-switch v-model="model.storage.mirror['sync-on-startup']" />
          </el-form-item>
          <el-divider content-position="left">定时快照备份</el-divider>
          <el-form-item label="启用定时快照备份">
            <el-switch v-model="model.storage.backup.enabled" />
          </el-form-item>
          <el-form-item label="备份间隔(分钟)">
            <el-input-number v-model="model.storage.backup.interval" :min="1" />
          </el-form-item>
          <el-form-item label="保留最近份数">
            <el-input-number v-model="model.storage.backup['keep-last']" :min="1" />
          </el-form-item>
          <el-form-item label="备份目录">
            <el-input v-model="model.storage.backup.directory" style="width:200px" />
          </el-form-item>
        </el-form>
      </el-card>

      <!-- ============ 队伍语音 ============ -->
      <el-card shadow="never" class="mb">
        <div slot="header">队伍语音 (voice)</div>
        <el-form label-width="170px" size="small">
          <el-form-item label="启用语音中继">
            <el-switch v-model="model.voice.enabled" />
          </el-form-item>
          <el-form-item label="语音端口">
            <el-input-number v-model="model.voice.port" :min="1" :max="65535" />
            <div class="hint">独立于 HTTP 端口的 WebSocket 中继端口。</div>
          </el-form-item>
          <el-form-item label="监听地址">
            <el-input v-model="model.voice['bind-host']" style="width:200px" />
            <div class="hint">0.0.0.0 表示接受所有网卡。</div>
          </el-form-item>
          <el-form-item label="外部可达地址">
            <el-input v-model="model.voice['public-url']" style="width:320px" />
            <div class="hint">公网场景填完整 wss://域名:端口，由反向代理终止 TLS；中继本身为明文 ws。留空则按当前页面协议自动推断。</div>
          </el-form-item>
          <el-form-item label="处理模式">
            <el-input v-model="model.voice.mode" style="width:160px" />
            <div class="hint">relay = 透明转发（CPU 极低，默认）。</div>
          </el-form-item>
          <el-form-item label="目标码率(kbps)">
            <el-input-number v-model="model.voice['bitrate-kbps']" :min="1" />
            <div class="hint">仅作前端编码参考。</div>
          </el-form-item>
          <el-form-item label="单房间最大成员">
            <el-input-number v-model="model.voice['max-members']" :min="1" />
          </el-form-item>
          <el-form-item label="加入所需权限">
            <el-input v-model="model.voice['require-permission']" style="width:240px" />
          </el-form-item>
        </el-form>
      </el-card>

    </div>
    <el-empty v-else description="配置加载中…" />

  </config-layout>
</template>

<script>
import configPage from './configPage'
import ConfigLayout from '@/views/soyshttpovermcerp/components/ConfigLayout.vue'

export default {
  name: 'SlConfigEdit',
  mixins: [configPage],
  components: { ConfigLayout },
  data() {
    return {
      ready: false,
      fileId: 'config',
      helpMap: {
        '消息语言': 'general.language：消息语言文件标识，对应 language/<language>.yml，内置 zh_cn / en_us。',
        '调试模式': 'general.debug：开启后控制台输出存储读写、队伍装载/卸载等详细日志，生产环境保持 false。',
        '队伍活跃存活时间(分钟)': 'storage.memory.active-timeout：队伍在此时间内无成员活动，写回存储并从内存卸载。',
        '活跃检测间隔(秒)': 'storage.memory.check-interval：活跃检测任务运行间隔。',
        '自动保存间隔(秒)': 'storage.memory.auto-save-interval：内存数据自动落盘间隔，0 关闭。',
        '上线即装载': 'storage.memory.load-on-join：玩家上线即装载其队伍，PAPI 变量立即可用。',
        '在线时常驻内存': 'storage.memory.keep-loaded-while-online：有人在线时队伍常驻内存，避免频繁装卸。',
        '启用 YAML': 'YAML 后端（默认启用，零依赖），数据写入 data/teams.yml。',
        'YAML 数据文件': 'YAML 数据文件相对插件数据目录的路径。',
        '保存前备份': '每次保存前生成 .bak 备份。',
        '启用 SQLite': 'SQLite 后端，1.12.2 服务端自带驱动，适合中等数据量。',
        'SQLite 数据库文件': 'SQLite 数据库文件相对路径，默认 data/teams.db。',
        'SQLite 表前缀': '多插件共用库时区分表名。',
        '启用 MySQL': 'MySQL 后端，优先级最高（MYSQL > SQLITE > YAML），启用后自动成为主存储。',
        'JDBC 连接串': '通过 url 直接建立连接，含编码与时区参数。',
        'MySQL 用户名': 'MySQL 登录用户名。',
        'MySQL 密码': 'MySQL 登录密码。',
        'MySQL 表前缀': '同一库多插件共用时区分表名。',
        '连接保活间隔(秒)': '连接保活探测间隔，0 关闭。',
        '启用写入镜像': '主存储写成功后同步到其余启用的辅助存储，作为热备份/降级方案。',
        '镜像异步写入': '镜像写入是否异步执行，避免阻塞主线程。',
        '启动时全量同步': '启动时把主存储全量覆盖同步到辅助存储。',
        '启用定时快照备份': '定时导出主存储全量数据为 YAML 快照。',
        '备份间隔(分钟)': '快照备份间隔，最小 1。',
        '保留最近份数': '超出后自动删除最旧的备份。',
        '备份目录': '快照备份文件存放目录，相对插件数据目录。',
        '启用语音中继': '是否启用队伍语音 WebSocket 中继。',
        '语音端口': '语音中继监听端口，独立于 HTTP 端口。',
        '监听地址': '语音中继监听地址，0.0.0.0 接受所有网卡。',
        '外部可达地址': '公网场景填完整 wss://域名:端口，由反向代理终止 TLS；中继本身为明文 ws。留空则按当前页面协议推断。',
        '处理模式': 'relay = 透明转发（默认，CPU 极低）。',
        '目标码率(kbps)': '仅作前端编码参考的码率。',
        '单房间最大成员': '单个语音房间（队伍）的最大成员数。',
        '加入所需权限': '加入语音所需的权限节点（网关层拦截）。'
      }
    }
  },
  watch: {
    // mixin 异步 load 完成后整体替换 model；此时补齐缺失的嵌套对象，再放行渲染
    model(d) {
      if (d && typeof d === 'object') {
        this.ensureSkeleton(d)
        this.ready = true
      }
    }
  },
  methods: {
    // 只保证模板深链访问到的对象链存在，不臆造标量值；升级后缺失的节也能正常显示并可补录
    ensureSkeleton(d) {
      const ensure = (parent, key) => {
        if (!parent[key] || typeof parent[key] !== 'object') parent[key] = {}
        return parent[key]
      }
      ensure(d, 'general')
      const storage = ensure(d, 'storage')
      const memory = ensure(storage, 'memory')
      const backends = ensure(storage, 'backends')
      ensure(backends, 'yaml')
      ensure(backends, 'sqlite')
      ensure(backends, 'mysql')
      ensure(storage, 'mirror')
      ensure(storage, 'backup')
      ensure(d, 'voice')
    }
  }
}
</script>

<style scoped>
.mb { margin-bottom: 14px; }
.hint { font-size: 12px; color: #a8abb2; line-height: 1.5; }
</style>
