<template>
  <div class="sl-card">
    <div style="margin-bottom:12px">
      <el-select v-model="teamId" placeholder="选择队伍" style="width:260px" @change="load">
        <el-option v-for="t in teams" :key="t.id" :label="t.name" :value="t.id" />
      </el-select>
    </div>
    <el-table :data="rows" border size="small" v-loading="loading">
      <el-table-column prop="displayName" label="效果" />
      <el-table-column prop="kindDisplay" label="类型" width="120" />
      <el-table-column prop="levelDisplay" label="等级" width="80" />
      <el-table-column prop="remainingText" label="剩余时间" width="140" />
      <el-table-column prop="duration" label="总时长(秒)" width="110" />
      <el-table-column prop="grantedBy" label="授予者" />
    </el-table>
  </div>
</template>

<script>
import api from '@/api/soyslinkteam'
export default {
  name: 'Buffs',
  data() { return { teams: [], teamId: '', rows: [], loading: false } },
  created() {
    api.get('/team/list', { params: { pageNum: 1, pageSize: 200 } }).then(r => { this.teams = r.rows || [] })
  },
  methods: {
    load() {
      if (!this.teamId) return
      this.loading = true
      api.get('/buff/list', { params: { teamId: this.teamId } })
        .then(r => { this.rows = r.data || [] })
        .finally(() => { this.loading = false })
    }
  }
}
</script>
