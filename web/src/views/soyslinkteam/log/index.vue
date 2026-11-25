<template>
  <div class="sl-card">
    <div style="margin-bottom:12px">
      <el-select v-model="level" placeholder="级别" style="width:120px" clearable @change="load(1)">
        <el-option label="INFO" value="INFO" /><el-option label="WARN" value="WARN" /><el-option label="ERROR" value="ERROR" />
      </el-select>
      <el-input v-model="keyword" placeholder="关键词" style="width:200px;margin-left:8px" clearable
                @keyup.enter.native="load(1)" @clear="load(1)" />
      <el-button type="primary" icon="el-icon-search" style="margin-left:8px" @click="load(1)">查询</el-button>
    </div>
    <el-table :data="rows" border size="small" v-loading="loading">
      <el-table-column prop="timeText" label="时间" width="170" />
      <el-table-column prop="levelDisplay" label="级别" width="80" />
      <el-table-column prop="operator" label="操作人" width="120" />
      <el-table-column prop="action" label="动作" width="140" />
      <el-table-column prop="detail" label="详情" />
      <el-table-column prop="ip" label="IP" width="130" />
    </el-table>
    <el-pagination style="margin-top:12px" layout="total,prev,pager,next" :total="total"
                   :page-size="20" :current-page="page" @current-change="load" />
  </div>
</template>

<script>
import api from '@/api/soyslinkteam'
export default {
  name: 'Logs',
  data() { return { rows: [], total: 0, page: 1, loading: false, level: '', keyword: '' } },
  created() { this.load(1) },
  methods: {
    load(p) {
      this.page = p || 1
      this.loading = true
      api.get('/log/list', { params: { level: this.level, keyword: this.keyword, pageNum: this.page, pageSize: 20 } })
        .then(r => { this.rows = r.rows || []; this.total = r.total || 0 })
        .finally(() => { this.loading = false })
    }
  }
}
</script>
