<template>
  <div class="sl-card">
    <div style="margin-bottom:12px">
      <el-input v-model="keyword" placeholder="搜索队伍名/队长" style="width:260px" clearable
                @keyup.enter.native="load(1)" @clear="load(1)" />
      <el-button type="primary" icon="el-icon-search" style="margin-left:8px" @click="load(1)">查询</el-button>
      <el-button style="margin-left:8px" icon="el-icon-magic-stick"
                 @click="$router.push('/soyslinkteam/portal/my-team')">玻璃版门户</el-button>
    </div>

    <el-alert v-if="!canManageBuff" type="info" :closable="false" show-icon style="margin-bottom:12px"
              title="当前账号缺少 soyslinkteam.admin，队伍增幅入口不可用（列表与只读信息仍可查看）" />

    <el-table :data="rows" v-loading="loading" border size="small">
      <el-table-column prop="name" label="队伍名" width="140" />
      <el-table-column prop="leaderName" label="队长" width="120" />
      <el-table-column label="人数" width="80">
        <template slot-scope="s">{{ s.row.size }}/{{ s.row.maxSize }}</template>
      </el-table-column>
      <el-table-column prop="onlineCount" label="在线" width="60" />
      <el-table-column label="入队" width="90">
        <template slot-scope="s">
          <el-tag size="mini" :type="s.row.open ? 'success' : 'warning'">{{ s.row.open ? '公开' : '密码' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="buffCount" label="增幅" width="60" />
      <el-table-column prop="applicationCount" label="申请" width="60" />
      <el-table-column label="操作" width="320">
        <template slot-scope="s">
          <el-button size="mini" type="text" @click="openConfig(s.row)">配置</el-button>
          <el-button v-hasPermi="['soyslinkteam.admin']" size="mini" type="text" @click="openBuff(s.row)">队伍增幅</el-button>
          <el-button size="mini" type="text" @click="openApp(s.row)">申请列表</el-button>
          <el-button size="mini" type="text" @click="openTransfer(s.row)">更换队长</el-button>
          <el-button size="mini" type="text" style="color:#f56c6c" @click="doDisband(s.row)">解散</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination style="margin-top:12px" layout="total,prev,pager,next" :total="total"
                   :page-size="20" :current-page="page" @current-change="load" />

    <!-- 配置弹窗 -->
    <el-dialog title="队伍配置" :visible.sync="cfgVisible" width="520px">
      <el-form label-width="90px" size="small">
        <el-form-item label="队伍名">
          <el-input v-model="cfg.name" />
        </el-form-item>
        <el-form-item label="公开加入">
          <el-switch v-model="cfg.open" />
        </el-form-item>
        <el-form-item label="入队密码">
          <el-input v-model="cfg.password" placeholder="留空=不设置密码" />
        </el-form-item>
        <el-form-item label="入队花费">
          <el-input v-model.number="cfg.cost" type="number" :min="0" placeholder="0=免费" />
        </el-form-item>
        <el-form-item label="公告">
          <el-input v-model="cfg.notice" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <div slot="footer">
        <el-button size="small" @click="cfgVisible = false">取消</el-button>
        <el-button size="small" type="primary" @click="saveConfig">保存</el-button>
      </div>
    </el-dialog>

    <!-- 增幅弹窗 -->
    <el-dialog :title="'队伍增幅 - ' + (buffTeam.name || '')" :visible.sync="buffVisible" width="680px">
      <el-table :data="buffs" border size="small" max-height="300">
        <el-table-column prop="displayName" label="效果" width="160" />
        <el-table-column prop="levelDisplay" label="等级" width="70" />
        <el-table-column prop="remainingText" label="剩余" width="120" />
        <el-table-column prop="grantedBy" label="授予者" width="110" />
        <el-table-column label="操作" width="80">
          <template slot-scope="s">
            <el-button size="mini" type="text" style="color:#f56c6c" @click="removeBuff(s.row)">移除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div style="margin-top:12px;padding-top:12px;border-top:1px solid #eee">
        <el-form inline size="small">
          <el-form-item label="效果">
            <el-select v-model="buffForm.effectKey" placeholder="选择药水效果" style="width:180px">
              <el-option v-for="p in potionOptions" :key="p.key" :label="p.name" :value="p.key" />
            </el-select>
          </el-form-item>
          <el-form-item label="等级">
            <el-input-number v-model="buffForm.amplifier" :min="0" :max="9" />
          </el-form-item>
          <el-form-item label="秒数">
            <el-input-number v-model="buffForm.duration" :min="1" :max="86400" />
          </el-form-item>
          <el-button type="primary" size="small" @click="addBuff">添加</el-button>
        </el-form>
      </div>
    </el-dialog>

    <!-- 申请弹窗 -->
    <el-dialog :title="'申请列表 - ' + (appTeam.name || '')" :visible.sync="appVisible" width="620px">
      <el-table :data="apps" border size="small" max-height="360">
        <el-table-column prop="applicantName" label="玩家" width="130" />
        <el-table-column prop="message" label="留言" />
        <el-table-column prop="createdAtText" label="申请时间" width="150" />
        <el-table-column label="操作" width="150">
          <template slot-scope="s">
            <el-button size="mini" type="text" @click="approve(s.row)">批准</el-button>
            <el-button size="mini" type="text" style="color:#f56c6c" @click="deny(s.row)">拒绝</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <!-- 更换队长 -->
    <el-dialog title="更换队长" :visible.sync="trVisible" width="440px">
      <el-alert type="info" :closable="false" style="margin-bottom:10px"
                title="输入新队长的玩家 UUID（可在队伍成员详情中查看）" />
      <el-input v-model="trPlayerId" placeholder="新队长 UUID" />
      <div slot="footer">
        <el-button size="small" @click="trVisible = false">取消</el-button>
        <el-button size="small" type="primary" @click="doTransfer">确认更换</el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script>
import api from '@/api/soyslinkteam'
export default {
  name: 'Teams',
  data() {
    return {
      rows: [], total: 0, page: 1, loading: false, keyword: '',
      cfgVisible: false, cfg: { teamId: '', name: '', open: true, password: '', cost: 0, notice: '' },
      buffVisible: false, buffTeam: {}, buffs: [], buffForm: { effectKey: '', amplifier: 0, duration: 600 }, potionOptions: [],
      appVisible: false, appTeam: {}, apps: [],
      trVisible: false, trTeam: {}, trPlayerId: ''
    }
  },
  created() { this.load(1); this.loadOptions() },
  computed: {
    // 增幅相关端点（/buff/*）为类级 @ApiPermission("soyslinkteam.admin")，无权限者不应发起请求
    canManageBuff() {
      return this.$auth ? this.$auth.hasPermi('soyslinkteam.admin') : false
    }
  },
  methods: {
    load(p) {
      this.page = p || 1
      this.loading = true
      api.get('/team/list', { params: { keyword: this.keyword, pageNum: this.page, pageSize: 20 } })
        .then(r => { this.rows = r.rows || []; this.total = r.total || 0 })
        .finally(() => { this.loading = false })
    },
    loadOptions() {
      // 无 admin 权限时不预取增幅可选项，避免页面首屏就弹出「无权限访问」提示
      if (!this.canManageBuff) return
      api.get('/buff/options').then(r => { this.potionOptions = (r.data && r.data.potions) || [] })
    },
    openConfig(row) {
      this.cfg = { teamId: row.id, name: row.name, open: row.open, password: '', cost: row.cost || 0, notice: '' }
      this.cfgVisible = true
    },
    saveConfig() {
      api.post('/team/config', this.cfg).then(() => {
        this.$message.success('已保存'); this.cfgVisible = false; this.load(this.page)
      })
    },
    openBuff(row) {
      if (!this.canManageBuff) {
        this.$message.warning('当前操作没有权限')
        return
      }
      this.buffTeam = row; this.buffVisible = true; this.buffs = []
      api.get('/buff/list', { params: { teamId: row.id } }).then(r => { this.buffs = r.data || [] })
    },
    addBuff() {
      api.post('/buff/add', {
        teamId: this.buffTeam.id, kind: 'potion', effectKey: this.buffForm.effectKey,
        amplifier: this.buffForm.amplifier, duration: this.buffForm.duration
      }).then(() => {
        this.$message.success('已添加')
        api.get('/buff/list', { params: { teamId: this.buffTeam.id } }).then(r => { this.buffs = r.data || [] })
      })
    },
    removeBuff(row) {
      api.post('/buff/remove', { teamId: this.buffTeam.id, buffId: row.id }).then(() => {
        this.$message.success('已移除')
        api.get('/buff/list', { params: { teamId: this.buffTeam.id } }).then(r => { this.buffs = r.data || [] })
      })
    },
    openApp(row) {
      this.appTeam = row; this.appVisible = true; this.apps = []
      api.get('/application/list', { params: { teamId: row.id } }).then(r => { this.apps = r.data || [] })
    },
    approve(row) {
      api.post('/application/approve', { teamId: this.appTeam.id, playerId: row.applicant, playerName: row.applicantName }).then(() => {
        this.$message.success('已批准')
        api.get('/application/list', { params: { teamId: this.appTeam.id } }).then(r => { this.apps = r.data || [] })
      })
    },
    deny(row) {
      api.post('/application/deny', { teamId: this.appTeam.id, playerId: row.applicant, reason: '管理员拒绝' }).then(() => {
        this.$message.success('已拒绝')
        api.get('/application/list', { params: { teamId: this.appTeam.id } }).then(r => { this.apps = r.data || [] })
      })
    },
    openTransfer(row) { this.trTeam = row; this.trPlayerId = ''; this.trVisible = true },
    doTransfer() {
      api.post('/team/transfer', { teamId: this.trTeam.id, playerId: this.trPlayerId }).then(() => {
        this.$message.success('已更换队长'); this.trVisible = false; this.load(this.page)
      })
    },
    doDisband(row) {
      this.$confirm('确定解散队伍「' + row.name + '」？该操作不可恢复。', '解散确认', { type: 'warning' })
        .then(() => api.post('/team/disband', { teamId: row.id }))
        .then(() => { this.$message.success('已解散'); this.load(this.page) })
        .catch(() => {})
    }
  }
}
</script>
