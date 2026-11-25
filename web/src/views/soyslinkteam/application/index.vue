<template>
  <div class="sl-card">
    <div style="margin-bottom:12px">
      <el-select v-model="teamId" placeholder="选择队伍" style="width:260px" @change="load">
        <el-option v-for="t in teams" :key="t.id" :label="t.name" :value="t.id" />
      </el-select>
    </div>
    <el-table :data="rows" border size="small" v-loading="loading">
      <el-table-column prop="applicantName" label="玩家" width="160" />
      <el-table-column prop="message" label="留言" />
      <el-table-column prop="createdAtText" label="申请时间" width="180" />
      <el-table-column label="操作" width="160">
        <template slot-scope="s">
          <el-button size="mini" type="text" @click="approve(s.row)">批准</el-button>
          <el-button size="mini" type="text" style="color:#f56c6c" @click="deny(s.row)">拒绝</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script>
import api from '@/api/soyslinkteam'
export default {
  name: 'Applications',
  data() { return { teams: [], teamId: '', rows: [], loading: false } },
  created() {
    api.get('/team/list', { params: { pageNum: 1, pageSize: 200 } }).then(r => { this.teams = r.rows || [] })
  },
  methods: {
    load() {
      if (!this.teamId) return
      this.loading = true
      api.get('/application/list', { params: { teamId: this.teamId } })
        .then(r => { this.rows = r.data || [] })
        .finally(() => { this.loading = false })
    },
    approve(row) {
      api.post('/application/approve', { teamId: this.teamId, playerId: row.applicant, playerName: row.applicantName })
        .then(() => { this.$message.success('已批准'); this.load() })
    },
    deny(row) {
      api.post('/application/deny', { teamId: this.teamId, playerId: row.applicant, reason: '管理员拒绝' })
        .then(() => { this.$message.success('已拒绝'); this.load() })
    }
  }
}
</script>
