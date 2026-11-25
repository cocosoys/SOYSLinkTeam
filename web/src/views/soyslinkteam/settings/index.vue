<template>
  <div class="sl-card">
    <div style="color:#909399;font-size:13px;margin-bottom:12px">系统设置（只读展示；编辑请修改插件 config.yml 后重载）</div>
    <el-descriptions :column="2" border size="small">
      <el-descriptions-item label="语言">{{ s.language }}</el-descriptions-item>
      <el-descriptions-item label="调试模式">{{ s.debug ? '开启' : '关闭' }}</el-descriptions-item>
      <el-descriptions-item label="默认队伍上限">{{ s.defaultMaxSize }}</el-descriptions-item>
      <el-descriptions-item label="硬上限">{{ s.hardMaxSize }}</el-descriptions-item>
      <el-descriptions-item label="镜像存储">{{ s.mirrorEnabled ? '开启' : '关闭' }}</el-descriptions-item>
      <el-descriptions-item label="镜像异步">{{ s.mirrorAsync ? '开启' : '关闭' }}</el-descriptions-item>
      <el-descriptions-item label="队伍聊天">{{ s.teamChatEnabled ? '开启' : '关闭' }}</el-descriptions-item>
      <el-descriptions-item label="名牌显示">{{ s.nametagEnabled ? '开启' : '关闭' }}</el-descriptions-item>
      <el-descriptions-item label="增幅默认时长(秒)">{{ s.buffDefaultDuration }}</el-descriptions-item>
      <el-descriptions-item label="增幅上限(秒)">{{ s.buffMaxDuration }}</el-descriptions-item>
      <el-descriptions-item label="申请过期(秒)">{{ s.applicationExpireSeconds }}</el-descriptions-item>
      <el-descriptions-item label="日志容量">{{ s.webLogCapacity }}</el-descriptions-item>
    </el-descriptions>
  </div>
</template>

<script>
import api from '@/api/soyslinkteam'
export default {
  name: 'Settings',
  data() { return { s: {} } },
  created() { api.get('/settings').then(r => { this.s = r.data || {} }) }
}
</script>
