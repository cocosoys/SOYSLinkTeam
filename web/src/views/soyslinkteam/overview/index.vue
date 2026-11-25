<template>
  <div>
    <el-row :gutter="16">
      <el-col :span="4" v-for="c in cards" :key="c.label">
        <div class="sl-card" style="text-align:center">
          <div style="font-size:28px;font-weight:600;color:#303139">{{ c.value }}</div>
          <div style="color:#909399;margin-top:6px">{{ c.label }}</div>
        </div>
      </el-col>
    </el-row>
    <div class="sl-card" style="margin-top:16px">
      <div style="color:#909399;font-size:13px">
        队伍 ERP 概览：队伍列表、增幅、申请审批、配置与日志见左侧菜单。
      </div>
    </div>
  </div>
</template>

<script>
import api from '@/api/soyslinkteam'
export default {
  name: 'Overview',
  data() {
    return { stats: {} }
  },
  computed: {
    cards() {
      const s = this.stats
      return [
        { label: '队伍总数', value: s.totalTeams },
        { label: '已装载', value: s.loadedTeams },
        { label: '在线玩家', value: s.onlinePlayers },
        { label: '待审申请', value: s.pendingApplications },
        { label: '生效增幅', value: s.activeBuffs },
        { label: '日志条数', value: s.logEntries }
      ]
    }
  },
  created() { this.load() },
  methods: {
    load() {
      api.get('/overview').then(r => { this.stats = r.data || {} })
    }
  }
}
</script>
