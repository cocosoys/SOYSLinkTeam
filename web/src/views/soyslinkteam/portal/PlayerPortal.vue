<template>
  <div class="pt-page">
    <!-- 玻璃版背景层（沿用原玻璃门户视觉资产） -->
    <div class="pt-bg">
      <img :src="bgImage" class="pt-bg-img" alt="" />
      <img :src="bgEdgeLeft" class="pt-bg-edge pt-bg-edge--left" alt="" />
      <img :src="bgEdgeRight" class="pt-bg-edge pt-bg-edge--right" alt="" />
      <div class="pt-blob pt-blob--blue"></div>
      <div class="pt-blob pt-blob--mint"></div>
      <div class="pt-blob pt-blob--white"></div>
      <div class="pt-clouds pt-clouds--left"></div>
      <div class="pt-clouds pt-clouds--right"></div>
      <div class="pt-dots"></div>
      <div class="pt-gridlines"></div>
      <svg class="pt-arcs" viewBox="0 0 2047 1152" preserveAspectRatio="none" aria-hidden="true">
        <defs>
          <linearGradient id="ptArcGrad" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stop-color="#9cc8ee" stop-opacity=".0" />
            <stop offset="50%" stop-color="#8adfd2" stop-opacity=".45" />
            <stop offset="100%" stop-color="#a6b7f0" stop-opacity=".0" />
          </linearGradient>
        </defs>
        <path d="M-80 940 C 380 580, 820 540, 1520 180" fill="none" stroke="url(#ptArcGrad)" stroke-width="2" />
        <path d="M140 1120 C 560 760, 1180 680, 2140 120" fill="none" stroke="url(#ptArcGrad)" stroke-width="1.5" />
      </svg>
      <div class="pt-particles">
        <span
          v-for="(p, i) in particles"
          :key="i"
          class="pt-particle"
          :class="p.kind === 'spark' ? 'is-spark' : 'is-dot'"
          :style="{ left: p.x, top: p.y, width: p.s + 'px', height: p.s + 'px', opacity: p.o }"
        ></span>
      </div>
      <svg class="pt-waves" viewBox="0 0 2047 230" preserveAspectRatio="none" aria-hidden="true">
        <defs>
          <linearGradient id="ptWaveMint" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0%" stop-color="#9be7d4" stop-opacity=".28" />
            <stop offset="100%" stop-color="#74c9ee" stop-opacity=".22" />
          </linearGradient>
          <linearGradient id="ptWaveBlue" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0%" stop-color="#9ec3ef" stop-opacity=".24" />
            <stop offset="100%" stop-color="#7fe3cc" stop-opacity=".26" />
          </linearGradient>
          <linearGradient id="ptRingGrad" x1="0" y1="1" x2="1" y2="0">
            <stop offset="0%" stop-color="#6fb6f2"/>
            <stop offset="52%" stop-color="#35d3be"/>
            <stop offset="100%" stop-color="#5be28c"/>
          </linearGradient>
        </defs>
        <path d="M0 150 C 260 92 420 182 700 142 C 980 102 1120 42 1420 72 C 1680 98 1840 152 2047 112 L2047 230 L0 230 Z" fill="url(#ptWaveMint)" />
        <path d="M0 184 C 300 132 520 202 820 170 C 1120 138 1320 98 1600 124 C 1800 142 1930 178 2047 160 L2047 230 L0 230 Z" fill="url(#ptWaveBlue)" />
      </svg>
    </div>

    <!-- 顶部：品牌 + 页内 Tab + 玩家身份（无任何 ERP 跳转入口） -->
    <header class="pt-header">
      <div class="pt-brand is-full-lockup">
        <img :src="brandFullImage" class="pt-brand-logo is-full-lockup" alt="SOYSLinkTeam" />
      </div>

      <nav class="pt-nav">
        <a
          v-for="tab in tabs"
          :key="tab.key"
          href="javascript:;"
          class="pt-nav-item"
          :class="{ 'is-active': activeTab === tab.key }"
          @click="switchTab(tab.key)"
        >
          {{ tab.label }}
          <span
            v-if="tabBadge(tab.key) > 0"
            class="pt-tab-badge"
          >{{ tabBadge(tab.key) }}</span>
        </a>
      </nav>

      <div class="pt-header-right">
        <el-dropdown trigger="click" @command="onUserCommand">
          <div class="pt-user">
            <div class="pt-user-avatar">
              <span class="pt-avatar-fallback" :style="avatarStyle(playerName || '游')">{{ initial(playerName || '游') }}</span>
              <img v-if="playerUuid" :src="headUrl(playerUuid)" class="pt-avatar-img" alt="" @error="onImgError" />
            </div>
            <div class="pt-user-meta">
              <div class="pt-user-name">{{ playerName || '未登录' }}</div>
              <div class="pt-user-sub">
                <span class="pt-live-dot" :class="{ 'is-off': !loggedIn }"></span>
                <span>{{ loggedIn ? (overview.online ? '游戏内在线' : '网页已登录') : '点击登录' }}</span>
              </div>
            </div>
            <span class="pt-user-caret">▾</span>
          </div>
          <el-dropdown-menu slot="dropdown">
            <el-dropdown-item command="refresh" icon="el-icon-refresh">刷新当前数据</el-dropdown-item>
            <el-dropdown-item command="copyLink" icon="el-icon-link">复制门户链接</el-dropdown-item>
            <el-dropdown-item v-if="loggedIn" command="login" icon="el-icon-switch-button">切换账号 / 重新登录</el-dropdown-item>
          </el-dropdown-menu>
        </el-dropdown>
        <button v-if="!loggedIn" type="button" class="pt-btn pt-btn--primary pt-login-top-btn" @click="manualLogin">立即登录</button>
      </div>
    </header>

    <!-- 未登录引导面板（不套后台登录页，登录后原地刷新） -->
    <section v-if="needLogin" class="pt-state pt-card">
      <div class="pt-edge-skew"></div>
      <div class="pt-state-icon">✦</div>
      <div class="pt-state-title">登录后开启你的队伍之旅</div>
      <div class="pt-state-desc">使用 Minecraft 角色名登录 SOYS 网页通行证，即可查看我的队伍、浏览队伍、申请入队与审批成员。</div>
      <div class="pt-state-actions">
        <button type="button" class="pt-btn pt-btn--primary pt-btn--lg" @click="manualLogin">使用角色名登录</button>
      </div>
    </section>

    <!-- Tab 1：我的队伍 -->
    <main v-else-if="activeTab === 'mine'" class="pt-portal-body">
      <div v-if="overview.hasTeam && overview.team" class="pt-mine-wrap">
        <div class="pt-mine-grid">
          <!-- 左：队伍详情 + 成员 -->
          <div class="pt-left-col">
            <section class="pt-card pt-hero">
              <div class="pt-edge-skew"></div>
              <div class="pt-hero-head">
                <div class="pt-emblem">✦</div>
                <div>
                  <div class="pt-hero-title">{{ overview.team.name }}</div>
                  <div class="pt-hero-slogan">
                    <span v-if="overview.team.tag" class="pt-role-tag">#{{ overview.team.tag }}</span>
                    <span class="pt-tag-chip">{{ overview.team.open ? '公开加入' : '申请/口令加入' }}</span>
                    <span v-if="overview.team.hasPassword" class="pt-tag-chip">设口令</span>
                  </div>
                </div>
              </div>
              <div class="pt-hero-body">
                <div class="pt-hero-metrics">
                  <div class="pt-metrics">
                    <div><div class="pt-m-label">队长</div><div class="pt-m-value">{{ overview.team.leaderName || '—' }}</div></div>
                    <div><div class="pt-m-label">成员</div><div class="pt-m-value">{{ overview.team.size }}/{{ overview.team.maxSize }}</div></div>
                    <div><div class="pt-m-label">在线</div><div class="pt-m-value">{{ overview.team.onlineCount }}</div></div>
                    <div><div class="pt-m-label">创建于</div><div class="pt-m-value pt-m-value--sm">{{ overview.team.createdAtText || '—' }}</div></div>
                  </div>
                  <div v-if="overview.isLeader" class="pt-leader-pill">我是队长</div>
                </div>
                <div class="pt-ring">
                  <svg viewBox="0 0 200 200" class="pt-ring-svg">
                    <circle cx="100" cy="100" r="82" class="pt-ring-track" />
                    <circle cx="100" cy="100" r="82" class="pt-ring-arc" :stroke-dasharray="ringDash" transform="rotate(-90 100 100)" />
                  </svg>
                  <div class="pt-ring-center">
                    <div class="pt-ring-num">{{ overview.team.size }}</div>
                    <div class="pt-ring-label">/ {{ overview.team.maxSize }} 人</div>
                  </div>
                </div>
              </div>
              <div class="pt-notice-box">
                <div class="pt-sub-title">队伍公告</div>
                <p class="pt-notice-text">{{ overview.team.notice || '队长暂未发布公告' }}</p>
              </div>
              <div class="pt-hero-actions">
                <button type="button" class="pt-btn pt-btn--ghost" :disabled="overviewLoading" @click="loadOverview(true)">刷新队伍</button>
                <button v-if="overview.canLeave" type="button" class="pt-btn pt-btn--danger-ghost" :disabled="actionBusy" @click="confirmLeave">退出队伍</button>
              </div>
            </section>

            <!-- 队长审批区（有 APPROVE 权限时显示） -->
            <section v-if="overview.canApprove" class="pt-card pt-section-card">
              <div class="pt-edge-skew"></div>
              <div class="pt-card-head pt-between">
                <div class="pt-card-head-left">
                  <h3>入队申请审批</h3>
                  <span class="pt-count-pill">{{ overview.teamApplications.length }} 条待处理</span>
                </div>
                <button type="button" class="pt-btn pt-btn--ghost pt-btn--sm" @click="loadOverview(true)">刷新</button>
              </div>
              <div v-if="overview.teamApplications.length" class="pt-apply-list pt-apply-list--wide">
                <div v-for="a in overview.teamApplications" :key="a.applicant" class="pt-apply-item pt-apply-item--row">
                  <div class="pt-avatar pt-avatar--md">
                    <span class="pt-avatar-fallback" :style="avatarStyle(a.applicantName)">{{ initial(a.applicantName) }}</span>
                    <img :src="headUrl(a.applicant)" class="pt-avatar-img" alt="" @error="onImgError" />
                  </div>
                  <div class="pt-apply-info">
                    <div class="pt-apply-name">
                      {{ a.applicantName }}
                      <span class="pt-online-mini" :class="{ 'is-off': !a.online }">{{ a.online ? '在线' : '离线' }}</span>
                    </div>
                    <div class="pt-apply-sub">{{ a.message || '申请加入队伍' }} · {{ a.createdAtText }}</div>
                  </div>
                  <div class="pt-apply-ops">
                    <button type="button" class="pt-btn pt-btn--primary pt-btn--sm" :disabled="actionBusy" @click="approveOne(a)">同意</button>
                    <button type="button" class="pt-btn pt-btn--ghost pt-btn--sm" :disabled="actionBusy" @click="rejectOne(a)">拒绝</button>
                  </div>
                </div>
              </div>
              <div v-else class="pt-mini-empty">暂无待处理的入队申请</div>
            </section>

            <!-- 成员列表 -->
            <section class="pt-card pt-section-card">
              <div class="pt-edge-skew"></div>
              <div class="pt-card-head pt-between">
                <div class="pt-card-head-left">
                  <h3>队伍成员</h3>
                  <span class="pt-count-pill">{{ overview.team.size || members.length }}</span>
                </div>
                <div class="pt-search">
                  <input v-model="memberKeyword" type="text" placeholder="搜索成员..." />
                </div>
              </div>
              <div class="pt-member-grid">
                <div v-for="m in filteredMembers" :key="m.uuid || m.name" class="pt-member-card">
                  <div class="pt-avatar pt-avatar--md">
                    <span class="pt-avatar-fallback" :style="avatarStyle(m.name)">{{ initial(m.name) }}</span>
                    <img v-if="m.uuid" :src="headUrl(m.uuid)" class="pt-avatar-img" alt="" @error="onImgError" />
                  </div>
                  <div class="pt-member-info">
                    <div class="pt-member-name">{{ m.name }}</div>
                    <div class="pt-member-tags">
                      <span class="pt-role-tag" :class="{ 'is-leader': isLeader(m) }">{{ m.roleDisplay || m.role || '成员' }}</span>
                      <span class="pt-member-status" :class="{ 'is-online': m.online }">{{ m.online ? '在线' : '离线' }}</span>
                    </div>
                  </div>
                </div>
              </div>
              <div v-if="!filteredMembers.length" class="pt-mini-empty">没有匹配的成员</div>
            </section>
          </div>

          <!-- 右：增幅只读 -->
          <div class="pt-right-col">
            <section class="pt-card pt-section-card">
              <div class="pt-edge-skew"></div>
              <div class="pt-card-head">
                <h3>队伍增幅</h3>
                <span class="pt-count-pill">{{ buffs.length }}</span>
              </div>
              <p class="pt-section-tip">队伍当前生效的增益效果（只读）</p>
              <div v-if="buffs.length" class="pt-buff-list">
                <div v-for="(b, idx) in buffs" :key="b.id || idx" class="pt-buff-item">
                  <div class="pt-buff-dot"></div>
                  <div class="pt-buff-info">
                    <div class="pt-buff-name">{{ b.displayName || b.effectKey || b.kindDisplay || '队伍增幅' }}</div>
                    <div class="pt-buff-sub">{{ b.kindDisplay || '增益效果' }}<span v-if="b.levelDisplay || b.amplifier != null"> · {{ b.levelDisplay || ('Lv.' + (b.amplifier + 1)) }}</span></div>
                  </div>
                  <div class="pt-buff-time">{{ b.remainingText || '生效中' }}</div>
                </div>
              </div>
              <div v-else class="pt-mini-empty">当前暂无生效的队伍增幅</div>
            </section>

            <section class="pt-card pt-section-card pt-tip-card">
              <div class="pt-card-head"><h3>游戏内联动</h3></div>
              <p class="pt-tip-line">在游戏内输入 <code>/steam</code> 可随时获取本门户的可点击链接与常用指令帮助。</p>
              <button type="button" class="pt-btn pt-btn--ghost pt-btn--full" @click="copyPortalLink">复制门户链接</button>
            </section>
          </div>
        </div>
      </div>

      <!-- 未加入队伍空态 -->
      <section v-else class="pt-state pt-card">
        <div class="pt-edge-skew"></div>
        <div class="pt-state-icon">☁</div>
        <div class="pt-state-title">你还没有加入任何队伍</div>
        <div class="pt-state-desc">
          <template v-if="overview.myApplications.length">你已有 {{ overview.myApplications.length }} 条待处理的入队申请，也可以继续浏览其它队伍。</template>
          <template v-else>浏览全服队伍提交入队申请，或者亲手创建属于你的队伍。</template>
        </div>
        <div class="pt-state-actions">
          <button type="button" class="pt-btn pt-btn--primary pt-btn--lg" @click="switchTab('browse')">浏览队伍</button>
          <button type="button" class="pt-btn pt-btn--ghost pt-btn--lg" @click="switchTab('create')">创建队伍</button>
        </div>
      </section>
    </main>

    <!-- Tab 2：浏览队伍 -->
    <main v-else-if="activeTab === 'browse'" class="pt-portal-body">
      <section class="pt-card pt-section-card pt-browse-toolbar-card">
        <div class="pt-edge-skew"></div>
        <div class="pt-browse-toolbar">
          <div class="pt-card-head-left">
            <h3>全部队伍</h3>
            <span class="pt-count-pill">共 {{ teamTotal }} 支</span>
          </div>
          <div class="pt-toolbar-right">
            <el-input
              v-model="teamKeyword"
              size="small"
              clearable
              placeholder="搜索队伍名称或队长..."
              class="pt-toolbar-input"
              @keyup.enter.native="searchTeams"
              @clear="searchTeams"
            >
              <el-button slot="append" icon="el-icon-search" @click="searchTeams"></el-button>
            </el-input>
            <button type="button" class="pt-btn pt-btn--ghost pt-btn--sm" :disabled="teamListLoading" @click="loadTeams()">刷新</button>
          </div>
        </div>
      </section>

      <div v-loading="teamListLoading" class="pt-browse-area">
        <div v-if="teamList.length" class="pt-team-cards">
          <section v-for="t in teamList" :key="t.id" class="pt-card pt-team-card">
            <div class="pt-edge-skew"></div>
            <div class="pt-tc-head">
              <div class="pt-tc-name" :title="t.name">{{ t.name }}</div>
              <span class="pt-status-chip" :class="t.open ? 'is-open' : 'is-apply'">{{ t.open ? '公开' : '申请' }}</span>
            </div>
            <div class="pt-tc-tags">
              <span v-if="t.tag" class="pt-role-tag">#{{ t.tag }}</span>
              <span v-if="t.hasPassword" class="pt-tag-chip">口令</span>
              <span v-if="t.hasCost" class="pt-tag-chip">入队费用 {{ t.cost }}</span>
            </div>
            <div class="pt-tc-stats">
              <div><span class="pt-tc-k">队长</span><span class="pt-tc-v">{{ t.leaderName || '—' }}</span></div>
              <div><span class="pt-tc-k">人数</span><span class="pt-tc-v" :class="{ 'is-full': t.maxSize > 0 && t.size >= t.maxSize }">{{ t.size }}/{{ t.maxSize }}</span></div>
              <div><span class="pt-tc-k">在线</span><span class="pt-tc-v">{{ t.onlineCount }}</span></div>
            </div>
            <p class="pt-tc-notice">{{ t.notice || '暂无队伍公告' }}</p>
            <div class="pt-tc-foot">
              <button type="button" class="pt-btn pt-btn--ghost pt-btn--sm" @click="openTeamDetail(t.id)">详情</button>
              <div class="pt-tc-actions">
                <template v-if="t.mine">
                  <button type="button" class="pt-btn pt-btn--primary pt-btn--sm" @click="switchTab('mine')">进入我的队伍</button>
                </template>
                <template v-else-if="overview.hasTeam">
                  <span class="pt-muted-sm">已在其它队伍</span>
                </template>
                <template v-else>
                  <button v-if="t.applied" type="button" class="pt-btn pt-btn--ghost pt-btn--sm" :disabled="actionBusy" @click="cancelApply(t.id)">取消申请</button>
                  <button v-if="t.open" type="button" class="pt-btn pt-btn--primary pt-btn--sm" :disabled="actionBusy" @click="joinTeam(t)">直接加入</button>
                  <button v-else-if="!t.applied" type="button" class="pt-btn pt-btn--primary pt-btn--sm" :disabled="actionBusy" @click="openApplyDialog(t)">申请入队</button>
                  <button v-if="t.hasPassword" type="button" class="pt-btn pt-btn--ghost pt-btn--sm" :disabled="actionBusy" @click="openPasswordDialog(t)">口令加入</button>
                </template>
              </div>
            </div>
          </section>
        </div>
        <section v-else-if="!teamListLoading" class="pt-state pt-card">
          <div class="pt-edge-skew"></div>
          <div class="pt-state-icon">✧</div>
          <div class="pt-state-title">{{ teamKeyword ? '没有找到匹配的队伍' : '服务器暂未开放任何队伍' }}</div>
          <div class="pt-state-desc">{{ teamKeyword ? '换个关键字试试，或清空搜索条件。' : '你可以成为第一个创建队伍的人！' }}</div>
          <div class="pt-state-actions">
            <button v-if="teamKeyword" type="button" class="pt-btn pt-btn--ghost" @click="clearTeamSearch">清空搜索</button>
            <button type="button" class="pt-btn pt-btn--primary" @click="switchTab('create')">创建队伍</button>
          </div>
        </section>

        <div v-if="teamTotal > teamPageSize" class="pt-pagination-wrap">
          <el-pagination
            background
            layout="prev, pager, next, total"
            :total="teamTotal"
            :page-size="teamPageSize"
            :current-page="teamPageNum"
            @current-change="onTeamPageChange"
          />
        </div>
      </div>
    </main>

    <!-- Tab 3：创建队伍 -->
    <main v-else-if="activeTab === 'create'" class="pt-portal-body pt-create-body">
      <section class="pt-card pt-create-card">
        <div class="pt-edge-skew"></div>
        <div class="pt-card-head"><h3>创建新队伍</h3></div>
        <p class="pt-section-tip">创建后你将成为队长，可在游戏内或本门户「我的队伍」页审批入队申请。</p>
        <div v-if="!overview.online" class="pt-create-warn">请先在 Minecraft 服务器内上线，再回到本页创建队伍。</div>
        <div v-else-if="overview.hasTeam" class="pt-create-warn">你当前已在队伍「{{ overview.team && overview.team.name }}」中，需退出当前队伍后才能创建新队伍。</div>
        <div v-else-if="!overview.canCreate" class="pt-create-warn">当前角色未拥有创建队伍的权限（soyslinkteam.create），请联系服主开启。</div>
        <div class="pt-form-item">
          <label class="pt-form-label">队伍名称</label>
          <el-input
            v-model="createName"
            maxlength="24"
            placeholder="输入队伍名称（支持中英文，具体规则以服务器设定为准）"
            :disabled="!overview.online || overview.hasTeam"
            @keyup.enter.native="submitCreate"
          />
        </div>
        <div class="pt-create-actions">
          <button
            type="button"
            class="pt-btn pt-btn--primary pt-btn--lg"
            :disabled="actionBusy || !overview.online || overview.hasTeam || !overview.canCreate"
            @click="submitCreate"
          >{{ actionBusy ? '正在创建...' : '提交创建' }}</button>
        </div>
      </section>
    </main>

    <!-- Tab 4：我的申请 -->
    <main v-else-if="activeTab === 'apply'" class="pt-portal-body">
      <section class="pt-card pt-section-card">
        <div class="pt-edge-skew"></div>
        <div class="pt-card-head pt-between">
          <div class="pt-card-head-left">
            <h3>我的入队申请</h3>
            <span class="pt-count-pill">{{ overview.myApplications.length }} 条待处理</span>
          </div>
          <button type="button" class="pt-btn pt-btn--ghost pt-btn--sm" :disabled="overviewLoading" @click="loadOverview(true)">刷新</button>
        </div>

        <div v-if="overview.myApplications.length" class="pt-my-apps">
          <div v-for="(a, i) in overview.myApplications" :key="a.teamId || i" class="pt-my-app-item">
            <div class="pt-my-app-main">
              <div class="pt-my-app-title">
                {{ a.teamName || '未知队伍' }}
                <span class="pt-tag-chip">剩余 {{ formatRemain(a.remaining) }}</span>
              </div>
              <div class="pt-apply-sub">留言：{{ a.message || '无（申请加入队伍）' }} · 提交于 {{ a.createdAtText || '—' }}</div>
            </div>
            <div class="pt-apply-ops">
              <button type="button" class="pt-btn pt-btn--ghost pt-btn--sm" @click="openTeamDetail(a.teamId)">查看队伍</button>
              <button type="button" class="pt-btn pt-btn--danger-ghost pt-btn--sm" :disabled="actionBusy" @click="cancelApply(a.teamId)">撤回申请</button>
            </div>
          </div>
        </div>
        <div v-else class="pt-mini-empty">你当前没有待处理的入队申请</div>

        <div class="pt-apply-bottom">
          <button type="button" class="pt-btn pt-btn--primary" @click="switchTab('browse')">去浏览全部队伍</button>
        </div>
      </section>
    </main>

    <!-- 底部真实信息条（替代原设计稿假经验/假任务指标） -->
    <footer class="pt-portal-foot">
      <span>SOYSLinkTeam 玩家门户</span>
      <span class="pt-foot-sep">·</span>
      <span v-if="loggedIn">登录角色：{{ playerName }}</span>
      <span v-else>未登录</span>
      <span class="pt-foot-sep">·</span>
      <span>数据刷新于 {{ lastRefreshText }}</span>
    </footer>

    <!-- 队伍详情弹窗 -->
    <el-dialog title="队伍详情" custom-class="pt-portal-dialog" :visible.sync="detailVisible" width="640px" append-to-body>
      <div v-loading="detailLoading" class="pt-detail-dialog">
        <template v-if="detailData">
          <div class="pt-detail-head">
            <div>
              <div class="pt-detail-title">{{ detailData.team.name }}</div>
              <div class="pt-apply-sub">队长：{{ detailData.team.leaderName }} · 创建于 {{ detailData.team.createdAtText }}</div>
            </div>
            <span class="pt-status-chip" :class="detailData.team.open ? 'is-open' : 'is-apply'">{{ detailData.team.open ? '公开加入' : '申请/口令加入' }}</span>
          </div>
          <div class="pt-detail-block">
            <div class="pt-sub-title">队伍公告</div>
            <p class="pt-notice-text">{{ detailData.team.notice || '暂无公告' }}</p>
          </div>
          <div class="pt-detail-block">
            <div class="pt-sub-title">成员（{{ detailData.team.size }}/{{ detailData.team.maxSize }}）</div>
            <div class="pt-detail-members">
              <span v-for="m in detailData.team.members" :key="m.uuid" class="pt-member-chip">{{ m.name }}<em v-if="isLeader(m)">（队长）</em></span>
            </div>
          </div>
          <div class="pt-detail-block">
            <div class="pt-sub-title">当前增幅（{{ (detailData.team.buffs || []).length }}）</div>
            <div v-if="(detailData.team.buffs || []).length" class="pt-detail-members">
              <span v-for="(b, i) in detailData.team.buffs" :key="b.id || i" class="pt-member-chip">{{ b.displayName || b.effectKey }}</span>
            </div>
            <div v-else class="pt-muted-sm">暂无生效增幅</div>
          </div>
        </template>
      </div>
      <span slot="footer" class="dialog-footer">
        <el-button size="small" @click="detailVisible = false">关闭</el-button>
        <template v-if="detailData && !detailData.mine && !overview.hasTeam">
          <el-button v-if="detailData.applied" size="small" type="warning" plain @click="cancelApply(detailData.team.id)">取消申请</el-button>
          <el-button v-if="detailData.team.open" size="small" type="primary" @click="joinTeam(detailData.team)">直接加入</el-button>
          <el-button v-else size="small" type="primary" @click="openApplyDialog(detailData.team)">申请入队</el-button>
          <el-button v-if="detailData.team.hasPassword" size="small" plain @click="openPasswordDialog(detailData.team)">口令加入</el-button>
        </template>
      </span>
    </el-dialog>

    <!-- 申请入队弹窗 -->
    <el-dialog :title="'申请加入「' + (targetTeam.name || '') + '」'" custom-class="pt-portal-dialog" :visible.sync="applyVisible" width="460px" append-to-body>
      <el-input
        v-model="applyMessage"
        type="textarea"
        :rows="3"
        maxlength="200"
        show-word-limit
        placeholder="给队长留一句申请说明（可选）"
      />
      <span slot="footer">
        <el-button size="small" @click="applyVisible = false">取消</el-button>
        <el-button size="small" type="primary" :loading="actionBusy" @click="submitApply">提交申请</el-button>
      </span>
    </el-dialog>

    <!-- 口令加入弹窗 -->
    <el-dialog :title="'口令加入「' + (targetTeam.name || '') + '」'" custom-class="pt-portal-dialog" :visible.sync="passwordVisible" width="420px" append-to-body>
      <el-input
        v-model="joinPassword"
        show-password
        placeholder="请输入该队伍的加入口令"
        @keyup.enter.native="submitPasswordJoin"
      />
      <span slot="footer">
        <el-button size="small" @click="passwordVisible = false">取消</el-button>
        <el-button size="small" type="primary" :loading="actionBusy" @click="submitPasswordJoin">确认加入</el-button>
      </span>
    </el-dialog>
  </div>
</template>

<script>
import api, { openPlayerLogin } from '@/api/playerPortal'
import bgImage from '@/assets/portal/bg-glass.jpg'
import bgEdgeLeft from '@/assets/portal/bg-edge-left.jpg'
import bgEdgeRight from '@/assets/portal/bg-edge-right.jpg'
import brandFullImage from '@/assets/portal/exact-brand-full.png'

const VALID_TABS = ['mine', 'browse', 'create', 'apply']

export default {
  name: 'PlayerPortal',
  data() {
    return {
      bgImage,
      bgEdgeLeft,
      bgEdgeRight,
      brandFullImage,
      activeTab: 'mine',
      tabs: [
        { key: 'mine', label: '我的队伍' },
        { key: 'browse', label: '浏览队伍' },
        { key: 'create', label: '创建队伍' },
        { key: 'apply', label: '我的申请' }
      ],
      loggedIn: false,
      needLogin: false,
      overviewLoading: false,
      actionBusy: false,
      lastRefreshText: '—',
      overview: {
        playerName: '',
        uuid: '',
        online: false,
        hasTeam: false,
        teamId: '',
        team: null,
        isLeader: false,
        canApprove: false,
        canLeave: false,
        canCreate: false,
        canJoin: false,
        teamApplications: [],
        myApplications: []
      },
      memberKeyword: '',
      teamKeyword: '',
      teamList: [],
      teamTotal: 0,
      teamPageNum: 1,
      teamPageSize: 12,
      teamListLoading: false,
      teamsLoadedOnce: false,
      createName: '',
      detailVisible: false,
      detailLoading: false,
      detailData: null,
      applyVisible: false,
      applyMessage: '',
      passwordVisible: false,
      joinPassword: '',
      targetTeam: {},
      refreshTimer: null,
      lastLoginRefreshAt: 0,
      particles: [
        { x: '5.5%', y: '21%', s: 8, kind: 'spark', o: .8 },
        { x: '11.5%', y: '29%', s: 6, kind: 'dot', o: .9 },
        { x: '3.2%', y: '52%', s: 9, kind: 'dot', o: .75 },
        { x: '17.5%', y: '60%', s: 6, kind: 'dot', o: .85 },
        { x: '21.5%', y: '69%', s: 12, kind: 'spark', o: .7 },
        { x: '8.5%', y: '82%', s: 7, kind: 'dot', o: .8 },
        { x: '46.5%', y: '7.5%', s: 10, kind: 'spark', o: .75 },
        { x: '69.5%', y: '5.5%', s: 5, kind: 'dot', o: .7 },
        { x: '81.5%', y: '17%', s: 6, kind: 'dot', o: .8 },
        { x: '93.5%', y: '28%', s: 11, kind: 'spark', o: .8 },
        { x: '96.2%', y: '50%', s: 5, kind: 'dot', o: .75 },
        { x: '90.5%', y: '86%', s: 9, kind: 'spark', o: .7 },
        { x: '5.8%', y: '91%', s: 6, kind: 'dot', o: .7 },
        { x: '29.5%', y: '95%', s: 5, kind: 'dot', o: .6 },
        { x: '60.5%', y: '94%', s: 9, kind: 'spark', o: .65 },
        { x: '76.5%', y: '39%', s: 4, kind: 'dot', o: .7 },
        { x: '37.5%', y: '28%', s: 5, kind: 'dot', o: .65 },
        { x: '52.5%', y: '90%', s: 5, kind: 'dot', o: .6 }
      ]
    }
  },
  computed: {
    playerName() {
      return (this.overview && this.overview.playerName) || ''
    },
    playerUuid() {
      return (this.overview && this.overview.uuid) || ''
    },
    members() {
      return (this.overview.team && this.overview.team.members) || []
    },
    buffs() {
      return (this.overview.team && this.overview.team.buffs) || []
    },
    filteredMembers() {
      const kw = this.memberKeyword.trim().toLowerCase()
      const list = this.members.slice().sort((a, b) => {
        if (!!b.online !== !!a.online) return a.online ? -1 : 1
        return 0
      })
      if (!kw) return list
      return list.filter(m => (m.name || '').toLowerCase().includes(kw))
    },
    ringDash() {
      const c = 2 * Math.PI * 82
      const size = (this.overview.team && this.overview.team.size) || 0
      const max = (this.overview.team && this.overview.team.maxSize) || 20
      const pct = Math.max(0.04, Math.min(1, size / (max || 20)))
      return (c * pct).toFixed(1) + ' ' + c.toFixed(1)
    }
  },
  watch: {
    '$route.query.tab'(val) {
      if (val && VALID_TABS.indexOf(val) >= 0 && val !== this.activeTab) {
        this.activeTab = val
        this.afterTabChange(val)
      }
    }
  },
  created() {
    const qTab = this.$route && this.$route.query && this.$route.query.tab
    if (qTab && VALID_TABS.indexOf(qTab) >= 0) {
      this.activeTab = qTab
    }
    this.hookAuthSuccess()
    this.loadOverview(false)
    this.loadTeams(true)
    this.refreshTimer = setInterval(() => {
      if (this.loggedIn && !this.actionBusy && !document.hidden) {
        this.loadOverview(true, true)
      }
    }, 30000)
  },
  beforeDestroy() {
    if (this.refreshTimer) clearInterval(this.refreshTimer)
    this.restoreAuthSuccess()
  },
  methods: {
    /* ---------------- 认证与加载 ---------------- */
    hookAuthSuccess() {
      this._prevLoginSuccess = (typeof window !== 'undefined' && window.SoysAuth) ? window.SoysAuth.onLoginSuccess : null
      const self = this
      if (typeof window !== 'undefined' && window.SoysAuth) {
        window.SoysAuth.onLoginSuccess = function () {
          const now = Date.now()
          if (now - self.lastLoginRefreshAt < 300) return
          self.lastLoginRefreshAt = now
          self.needLogin = false
          self.loadOverview(true)
          self.loadTeams(false)
        }
      }
    },
    restoreAuthSuccess() {
      if (typeof window !== 'undefined' && window.SoysAuth && this._prevLoginSuccess !== undefined) {
        window.SoysAuth.onLoginSuccess = this._prevLoginSuccess
      }
    },
    manualLogin() {
      openPlayerLogin()
    },
    loadOverview(force, silent) {
      if (this.overviewLoading && !force) return Promise.resolve()
      this.overviewLoading = true
      return api.overview().then(res => {
        const d = (res && res.data) || {}
        this.overview = Object.assign({
          teamApplications: [],
          myApplications: []
        }, d, {
          teamApplications: d.teamApplications || [],
          myApplications: d.myApplications || []
        })
        this.loggedIn = true
        this.needLogin = false
        this.lastRefreshText = this.nowText()
      }).catch(err => {
        if (err && (err.code === 401 || err.auth)) {
          this.loggedIn = false
          this.needLogin = true
        } else if (!silent) {
          this.lastRefreshText = this.nowText()
        }
      }).finally(() => {
        this.overviewLoading = false
      })
    },
    loadTeams(force) {
      if (this.teamsLoadedOnce && !force && this.teamList.length) return Promise.resolve()
      this.teamListLoading = true
      return api.teams({
        keyword: this.teamKeyword,
        pageNum: this.teamPageNum,
        pageSize: this.teamPageSize
      }).then(res => {
        const d = (res && res.data) || {}
        this.teamList = d.list || []
        this.teamTotal = d.total || 0
        this.teamsLoadedOnce = true
      }).catch(() => {}).finally(() => {
        this.teamListLoading = false
      })
    },

    /* ---------------- 页内 Tab ---------------- */
    switchTab(key) {
      if (VALID_TABS.indexOf(key) < 0) return
      this.activeTab = key
      const query = Object.assign({}, (this.$route && this.$route.query) || {}, { tab: key })
      if (this.$route.query.tab !== key) {
        this.$router.replace({ path: this.$route.path, query }).catch(() => {})
      }
      this.afterTabChange(key)
    },
    afterTabChange(key) {
      if (key === 'browse') this.loadTeams(false)
      if ((key === 'mine' || key === 'apply') && this.loggedIn) this.loadOverview(true, true)
    },
    tabBadge(key) {
      if (!this.overview) return 0
      if (key === 'mine') return this.overview.canApprove ? (this.overview.teamApplications || []).length : 0
      if (key === 'apply') return (this.overview.myApplications || []).length
      return 0
    },

    /* ---------------- 浏览 / 详情 ---------------- */
    searchTeams() {
      this.teamPageNum = 1
      this.loadTeams(true)
    },
    clearTeamSearch() {
      this.teamKeyword = ''
      this.searchTeams()
    },
    onTeamPageChange(page) {
      this.teamPageNum = page
      this.loadTeams(true)
    },
    openTeamDetail(id) {
      if (!id) return
      this.detailVisible = true
      this.detailLoading = true
      this.detailData = null
      api.teamDetail(id).then(res => {
        this.detailData = (res && res.data) || null
      }).catch(() => {
        this.detailVisible = false
      }).finally(() => {
        this.detailLoading = false
      })
    },

    /* ---------------- 创建 / 申请 / 加入 / 撤回 ---------------- */
    submitCreate() {
      const name = (this.createName || '').trim()
      if (!name) {
        this.$message.warning('请输入队伍名称')
        return
      }
      if (this.actionBusy) return
      this.actionBusy = true
      api.create(name).then(res => {
        this.$message.success((res && res.msg) || '创建队伍成功')
        this.createName = ''
        return this.loadOverview(true)
      }).then(() => {
        this.switchTab('mine')
      }).catch(() => {}).finally(() => {
        this.actionBusy = false
      })
    },
    openApplyDialog(teamLike) {
      const id = teamLike.id
      this.targetTeam = { id, name: teamLike.name }
      this.applyMessage = ''
      this.applyVisible = true
      if (!teamLike.name && id) {
        api.teamDetail(id).then(res => {
          if (res && res.data && res.data.team) this.targetTeam.name = res.data.team.name
        }).catch(() => {})
      }
    },
    submitApply() {
      if (!this.targetTeam.id || this.actionBusy) return
      this.actionBusy = true
      api.apply(this.targetTeam.id, this.applyMessage).then(res => {
        this.$message.success((res && res.msg) || '已提交申请')
        this.applyVisible = false
        this.detailVisible = false
        return Promise.all([this.loadOverview(true), this.loadTeams(true)])
      }).catch(() => {}).finally(() => {
        this.actionBusy = false
      })
    },
    joinTeam(teamLike) {
      if (!teamLike || !teamLike.id || this.actionBusy) return
      this.actionBusy = true
      api.join(teamLike.id, '').then(res => {
        this.$message.success((res && res.msg) || '已加入队伍')
        this.detailVisible = false
        return Promise.all([this.loadOverview(true), this.loadTeams(true)])
      }).then(() => {
        this.switchTab('mine')
      }).catch(() => {}).finally(() => {
        this.actionBusy = false
      })
    },
    openPasswordDialog(teamLike) {
      this.targetTeam = { id: teamLike.id, name: teamLike.name || '' }
      this.joinPassword = ''
      this.passwordVisible = true
    },
    submitPasswordJoin() {
      if (!this.targetTeam.id || this.actionBusy) return
      const pwd = (this.joinPassword || '').trim()
      if (!pwd) {
        this.$message.warning('请输入加入口令')
        return
      }
      this.actionBusy = true
      api.join(this.targetTeam.id, pwd).then(res => {
        this.$message.success((res && res.msg) || '已加入队伍')
        this.passwordVisible = false
        this.detailVisible = false
        return Promise.all([this.loadOverview(true), this.loadTeams(true)])
      }).then(() => {
        this.switchTab('mine')
      }).catch(() => {}).finally(() => {
        this.actionBusy = false
      })
    },
    cancelApply(teamId) {
      if (!teamId || this.actionBusy) return
      this.actionBusy = true
      api.cancelApplication(teamId).then(res => {
        this.$message.success((res && res.msg) || '已撤回申请')
        this.detailVisible = false
        return Promise.all([this.loadOverview(true), this.loadTeams(true)])
      }).catch(() => {}).finally(() => {
        this.actionBusy = false
      })
    },

    /* ---------------- 审批与退队 ---------------- */
    approveOne(a) {
      if (this.actionBusy) return
      this.actionBusy = true
      api.approve(a.applicant).then(res => {
        this.$message.success((res && res.msg) || '已批准')
        return this.delayRefresh()
      }).catch(() => {}).finally(() => {
        this.actionBusy = false
      })
    },
    rejectOne(a) {
      this.$prompt('可填写拒绝原因（可选）', '拒绝 ' + a.applicantName + ' 的申请', {
        confirmButtonText: '确定拒绝',
        cancelButtonText: '取消',
        inputValue: '',
        inputPlaceholder: '未填写'
      }).then(({ value }) => {
        this.actionBusy = true
        return api.reject(a.applicant, value || '')
      }).then(res => {
        if (res) {
          this.$message.success(res.msg || '已拒绝')
          return this.delayRefresh()
        }
      }).catch(() => {}).finally(() => {
        this.actionBusy = false
      })
    },
    confirmLeave() {
      if (this.actionBusy) return
      const tName = (this.overview.team && this.overview.team.name) || ''
      this.$confirm('确定退出队伍「' + tName + '」吗？队长退出时按服务器规则处理转让或解散。', '退出确认', {
        confirmButtonText: '确定退出',
        cancelButtonText: '再想想',
        type: 'warning'
      }).then(() => {
        this.actionBusy = true
        return api.leave()
      }).then(res => {
        if (res) {
          this.$message.success(res.msg || '已退出队伍')
          return Promise.all([this.loadOverview(true), this.loadTeams(true)])
        }
      }).catch(() => {}).finally(() => {
        this.actionBusy = false
      })
    },
    delayRefresh() {
      // 后端 approve 内部在下一 tick 主线程完成成员落队，稍作延迟拉取最新成员列表
      return new Promise(resolve => setTimeout(resolve, 500)).then(() => Promise.all([
        this.loadOverview(true, true),
        this.loadTeams(true)
      ]))
    },

    /* ---------------- 用户菜单与工具 ---------------- */
    onUserCommand(cmd) {
      if (cmd === 'refresh') {
        this.loadOverview(true)
        this.loadTeams(true)
        this.$message.success('已刷新')
      }
      if (cmd === 'copyLink') this.copyPortalLink()
      if (cmd === 'login') openPlayerLogin()
    },
    portalShareUrl() {
      const path = window.location.pathname || ''
      const m = path.match(/\/web\/plugins\/[^/]+/)
      if (m) return window.location.origin + m[0] + '/portal'
      return window.location.origin + path.split('?')[0].split('#')[0]
    },
    copyPortalLink() {
      const url = this.portalShareUrl()
      const done = () => this.$message.success('已复制玩家门户链接')
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(url).then(done).catch(() => this.fallbackCopy(url, done))
      } else {
        this.fallbackCopy(url, done)
      }
    },
    fallbackCopy(text, done) {
      const ta = document.createElement('textarea')
      ta.value = text
      ta.style.position = 'fixed'
      ta.style.opacity = '0'
      document.body.appendChild(ta)
      ta.select()
      try { document.execCommand('copy'); done() } catch (e) { this.$message.info('门户链接：' + text) }
      document.body.removeChild(ta)
    },
    formatRemain(sec) {
      const s = Number(sec) || 0
      if (s <= 0) return '即将过期'
      if (s >= 3600) return Math.floor(s / 3600) + ' 小时 ' + Math.floor((s % 3600) / 60) + ' 分'
      if (s >= 60) return Math.floor(s / 60) + ' 分钟'
      return s + ' 秒'
    },
    nowText() {
      const d = new Date()
      const p = n => (n < 10 ? '0' + n : '' + n)
      return p(d.getHours()) + ':' + p(d.getMinutes()) + ':' + p(d.getSeconds())
    },
    isLeader(m) {
      return (m.role || '').toUpperCase() === 'LEADER' || (m.roleDisplay || '').indexOf('队长') >= 0
    },
    initial(name) {
      return (name || '?').trim().charAt(0).toUpperCase()
    },
    headUrl(uuid) {
      if (!uuid || uuid.length < 8) return ''
      return 'https://crafatar.com/avatars/' + uuid + '?size=96&overlay'
    },
    onImgError(e) {
      if (e && e.target) e.target.style.display = 'none'
    },
    avatarStyle(name) {
      const palette = [
        ['#bfe3f5', '#7fb6e6'], ['#c9f0e4', '#4fc3a8'],
        ['#d9d6f7', '#8b83d8'], ['#f7d6e4', '#e07aa8'],
        ['#fbe7c6', '#e2a95b'], ['#cfe9f2', '#5aa9c4']
      ]
      let h = 0
      const s = name || '?'
      for (let i = 0; i < s.length; i++) h = (h * 31 + s.charCodeAt(i)) >>> 0
      const c = palette[h % palette.length]
      return { background: 'linear-gradient(135deg,' + c[0] + ',' + c[1] + ')', color: '#fff' }
    }
  }
}
</script>

<style lang="scss" scoped>
$ink: #1c3550;
$sub: #64788f;
$faint: #93a4b8;
$teal: #20bdad;
$teal-deep: #0e9c8b;
$line: rgba(110, 145, 175, .16);
$font-cn: "Noto Sans SC", "Source Han Sans SC", "Alibaba PuHuiTi 3.0", "Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC", "Segoe UI", sans-serif;
$font-num: "Bahnschrift", "DIN Alternate", "Noto Sans SC", "Microsoft YaHei UI", sans-serif;
$glass-noise: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='180' height='180'%3E%3Cfilter id='ptNoise'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='.82' numOctaves='2' seed='11' stitchTiles='stitch'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23ptNoise)' opacity='.055'/%3E%3C/svg%3E");

.pt-page {
  position: relative;
  min-height: 100vh;
  box-sizing: border-box;
  padding: 0 0 26px;
  color: $ink;
  font-family: $font-cn;
  -webkit-font-smoothing: antialiased;
  text-rendering: optimizeLegibility;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  background:
    radial-gradient(ellipse 1200px 700px at 82% -10%, rgba(190, 214, 242, .55), transparent 66%),
    linear-gradient(158deg, #edf3fa 0%, #f7fbfd 40%, #edf9f4 100%);
}

/* ---------- 背景 ---------- */
.pt-bg { position: absolute; inset: 0; z-index: 0; overflow: hidden; pointer-events: none; }
.pt-bg-img { position: absolute; inset: 0; z-index: 0; width: 100%; height: 100%; object-fit: cover; }
.pt-bg-edge {
  position: absolute; top: 112px; bottom: 0; z-index: 1; width: 158px;
  object-fit: fill; pointer-events: none; opacity: .96;
}
.pt-bg-edge--left {
  left: 0;
  -webkit-mask-image: linear-gradient(90deg, #000 68%, rgba(0,0,0,.72) 82%, transparent 100%);
  mask-image: linear-gradient(90deg, #000 68%, rgba(0,0,0,.72) 82%, transparent 100%);
}
.pt-bg-edge--right {
  right: 0;
  -webkit-mask-image: linear-gradient(270deg, #000 68%, rgba(0,0,0,.72) 82%, transparent 100%);
  mask-image: linear-gradient(270deg, #000 68%, rgba(0,0,0,.72) 82%, transparent 100%);
}
.pt-bg::after {
  content: ''; position: absolute; inset: 0; z-index: 1;
  background:
    radial-gradient(ellipse 980px 680px at 96% -8%, rgba(194, 181, 235, .10), transparent 64%),
    radial-gradient(ellipse 980px 760px at -4% 30%, rgba(116, 178, 230, .14), transparent 66%),
    radial-gradient(ellipse 900px 520px at 82% 108%, rgba(104, 226, 202, .14), transparent 68%),
    linear-gradient(180deg, rgba(244,247,251,.34), rgba(255,255,255,0) 32%),
    radial-gradient(ellipse at 50% 46%, rgba(255,255,255,.08), rgba(255,255,255,0) 62%);
}
/* 背景图已包含云层/点阵/弧线/波纹，隐藏早期 CSS 近似层避免叠加发脏 */
.pt-bg .pt-blob,
.pt-bg .pt-clouds,
.pt-bg .pt-dots,
.pt-bg .pt-arcs,
.pt-bg .pt-waves,
.pt-bg .pt-gridlines { display: none; }
.pt-particles { z-index: 2; }
.pt-blob { position: absolute; border-radius: 50%; filter: blur(70px); opacity: .55; }
.pt-blob--blue { width: 900px; height: 640px; right: -210px; top: -230px; opacity: .78; background: radial-gradient(circle, #a9c8ef, transparent 68%); }
.pt-blob--mint { width: 820px; height: 600px; left: -240px; bottom: -260px; opacity: .62; background: radial-gradient(circle, #9fe9d6, transparent 68%); }
.pt-blob--white { width: 520px; height: 380px; left: 32%; bottom: -180px; background: radial-gradient(circle, rgba(255,255,255,.9), transparent 70%); }

/* 层叠云团：左侧蓝白云海 + 右下薄荷云絮 */
.pt-clouds { position: absolute; pointer-events: none; }
.pt-clouds--left {
  left: -150px; top: 27%; width: 760px; height: 740px; filter: blur(5px);
  background:
    radial-gradient(circle 52px at 24% 86%, rgba(255,255,255,.9), transparent 70%),
    radial-gradient(circle 30px at 33% 60%, rgba(255,255,255,.75), transparent 70%),
    radial-gradient(ellipse 260px 112px at 60% 20%, rgba(255,255,255,.97), rgba(220,232,247,.78) 58%, transparent 74%),
    radial-gradient(ellipse 350px 148px at 43% 36%, rgba(224,235,249,.92), rgba(182,206,237,.62) 58%, transparent 74%),
    radial-gradient(ellipse 308px 134px at 67% 52%, rgba(255,255,255,.94), rgba(208,224,244,.66) 60%, transparent 76%),
    radial-gradient(ellipse 432px 186px at 34% 68%, rgba(188,210,239,.78), rgba(220,233,248,.44) 55%, transparent 72%),
    radial-gradient(ellipse 272px 124px at 60% 85%, rgba(255,255,255,.9), transparent 72%),
    radial-gradient(ellipse 390px 154px at 20% 96%, rgba(198,219,242,.68), transparent 72%);
}
.pt-clouds--right {
  right: -230px; bottom: -130px; width: 820px; height: 480px; filter: blur(14px);
  background:
    radial-gradient(ellipse 400px 158px at 62% 58%, rgba(140,230,212,.46), transparent 70%),
    radial-gradient(ellipse 320px 136px at 82% 78%, rgba(160,206,238,.40), transparent 72%);
}

/* 右上点阵 */
.pt-dots {
  position: absolute; top: -60px; right: -50px; width: 880px; height: 500px;
  background-image: radial-gradient(rgba(104, 140, 182, .24) 1.3px, transparent 1.6px);
  background-size: 22px 22px;
  -webkit-mask-image: radial-gradient(ellipse at 72% 16%, #000 0%, rgba(0,0,0,.55) 46%, transparent 72%);
  mask-image: radial-gradient(ellipse at 72% 16%, #000 0%, rgba(0,0,0,.55) 46%, transparent 72%);
}

/* 轨道弧线 */
.pt-arcs { position: absolute; inset: 0; width: 100%; height: 100%; }

/* 星点 / 星芒 */
.pt-particles { position: absolute; inset: 0; }
.pt-particle { position: absolute; display: block; pointer-events: none; }
.pt-particle.is-dot {
  border-radius: 50%;
  background: radial-gradient(circle, #ffffff 0%, rgba(255,255,255,.85) 45%, rgba(190,220,245,.25) 100%);
  box-shadow: 0 0 8px rgba(255,255,255,.9), 0 0 14px rgba(150,210,240,.45);
}
.pt-particle.is-spark {
  background: linear-gradient(135deg, #ffffff 0%, #bfe6f4 55%, #7fcfe0 100%);
  clip-path: polygon(50% 0, 62% 38%, 100% 50%, 62% 62%, 50% 100%, 38% 62%, 0 50%, 38% 38%);
  filter: drop-shadow(0 0 6px rgba(170,225,245,.8));
}

/* 底部流动波纹 */
.pt-waves { position: absolute; left: 0; right: 0; bottom: 0; width: 100%; height: 260px; }

.pt-gridlines {
  position: absolute; inset: 0; opacity: .5;
  background-image:
    linear-gradient(rgba(120, 155, 190, .07) 1px, transparent 1px),
    linear-gradient(90deg, rgba(120, 155, 190, .07) 1px, transparent 1px);
  background-size: 44px 44px;
  mask-image: radial-gradient(ellipse at 50% 26%, #000 26%, transparent 72%);
  -webkit-mask-image: radial-gradient(ellipse at 50% 26%, #000 26%, transparent 72%);
}

.pt-header, .pt-grid, .pt-foot, .pt-state { position: relative; z-index: 1; }

/* ---------- 玻璃卡通用 ---------- */
.pt-card {
  position: relative;
  border: 1.5px solid transparent;
  border-radius: 24px;
  background:
    linear-gradient(180deg, rgba(255,255,255,.58) 0%, rgba(255,255,255,.08) 27%, rgba(241,249,252,.30) 100%) padding-box,
    $glass-noise padding-box,
    linear-gradient(155deg, rgba(246,251,255,.62), rgba(232,245,249,.34)) padding-box,
    linear-gradient(132deg,
      rgba(104,160,210,.52) 0%,
      rgba(255,255,255,.96) 15%,
      rgba(151,211,235,.40) 42%,
      rgba(91,224,196,.34) 68%,
      rgba(255,255,255,.92) 86%,
      rgba(116,174,218,.48) 100%) border-box;
  box-shadow:
    0 24px 54px -26px rgba(64, 104, 148, .42),
    inset 0 1.5px 0 rgba(255,255,255,.94),
    inset 0 0 0 1px rgba(126, 170, 210, .10),
    inset 0 -2px 0 rgba(116, 205, 210, .16);
  backdrop-filter: blur(18px) saturate(1.10);
  -webkit-backdrop-filter: blur(18px) saturate(1.10);
  box-sizing: border-box;
}
.pt-card > *:not(.pt-edge-skew):not(.pt-constellation):not(.pt-buff-crystal) { position: relative; z-index: 1; }
/* 斜切玻璃反光：外层跟随圆角，内部高光带使用 skewX 形成倾斜边框扫光 */
.pt-edge-skew {
  position: absolute; inset: 0; z-index: 2; border-radius: inherit; overflow: hidden;
  pointer-events: none;
}
.pt-edge-skew::before {
  content: ''; position: absolute; top: -32%; bottom: -32%; left: 0; width: 34%;
  background: linear-gradient(102deg, transparent 0%, rgba(255,255,255,.08) 34%, rgba(255,255,255,.34) 50%, rgba(255,255,255,.08) 66%, transparent 100%);
  transform: translateX(-190%) skewX(-18deg);
  animation: ptEdgeSweep 8.5s cubic-bezier(.35,.05,.25,1) infinite;
}
.pt-edge-skew::after {
  content: ''; position: absolute; top: 0; left: 7%; width: 132px; height: 2px; border-radius: 2px;
  background: linear-gradient(90deg, transparent, rgba(255,255,255,.96), transparent);
  transform: skewX(-28deg);
  filter: drop-shadow(0 0 5px rgba(255,255,255,.9));
}
.pt-card-head { display: flex; align-items: center; gap: 10px; }
.pt-card-head h3 { margin: 0; font-size: 20px; font-weight: 800; color: $ink; letter-spacing: 1px; }
.pt-info-dot {
  width: 19px; height: 19px; line-height: 18px; text-align: center; border-radius: 50%;
  border: 1.5px solid #9db2c8; color: #8aa0b8; font-size: 12px; font-style: italic; font-weight: 700;
}

/* ---------- 顶部导航 ---------- */
.pt-header {
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  gap: 18px;
  padding: 22px 40px 0;
}
/* 主内容与底条使用居中定宽容器（原稿 2047 宽下内容宽 1684、左右各约 181） */
.pt-grid,
.pt-foot,
.pt-state {
  width: calc(100% - 48px);
  max-width: 1684px;
  margin-left: auto;
  margin-right: auto;
}
.pt-grid { margin-top: 40px; }
.pt-state { margin-top: 40px; }
.pt-brand { display: flex; align-items: center; gap: 12px; min-width: 0; }
.pt-brand-logo { width: 70px; height: 50px; object-fit: contain; mix-blend-mode: multiply; }
.pt-brand-logo.is-full-lockup { width: 286px; height: auto; mix-blend-mode: multiply; }
.pt-brand.is-full-lockup .pt-brand-text { display: none; }
.pt-brand-name { font-size: 29px; font-weight: 900; letter-spacing: 3px; color: #16324c; line-height: 1.1; }
.pt-brand-slogan { font-size: 12px; letter-spacing: 4px; color: #8aa0b8; margin-top: 3px; }

.pt-nav {
  display: flex; align-items: center; gap: 4px;
  padding: 6px; border-radius: 999px;
  background: rgba(255,255,255,.62);
  border: 1px solid rgba(255,255,255,.9);
  box-shadow: 0 10px 26px -16px rgba(70, 110, 150, .35);
  backdrop-filter: blur(14px);
}
.pt-nav-item {
  position: relative; overflow: hidden;
  padding: 10px 30px; border-radius: 999px;
  font-size: 17px; font-weight: 700; color: #43586f; letter-spacing: 1px;
  text-decoration: none; white-space: nowrap; transition: color .2s, transform .15s;
}
.pt-nav-item:hover { color: $teal-deep; }
.pt-nav-item:active { transform: scale(.95); }
.pt-nav-item.is-active {
  color: #fff;
  background: linear-gradient(100deg, #2fd6c2 0%, #20c3ac 48%, #5fe2ac 100%);
  border: 1.5px solid rgba(255,255,255,.7);
  box-shadow: 0 12px 24px -10px rgba(24, 180, 160, .7), inset 0 1.5px 0 rgba(255,255,255,.55), inset 0 -2px 6px rgba(10,140,120,.22);
  text-shadow: 0 1px 3px rgba(10, 120, 105, .35);
}
.pt-nav-item.is-active::after {
  content: ''; position: absolute; top: 0; bottom: 0; width: 46%; left: -60%;
  background: linear-gradient(105deg, transparent, rgba(255,255,255,.42), transparent);
  transform: skewX(-18deg); animation: ptShine 3.6s ease-in-out infinite;
}

.pt-header-right { display: flex; align-items: center; justify-content: flex-end; gap: 18px; }
.pt-search {
  display: flex; align-items: center; gap: 8px;
  height: 42px; width: 250px; padding: 0 16px; border-radius: 999px;
  background: rgba(255,255,255,.66);
  border: 1px solid rgba(255,255,255,.95);
  box-shadow: inset 0 2px 6px rgba(120,150,180,.08);
  color: #9db0c4;
}
.pt-search input { border: 0; outline: 0; background: transparent; flex: 1; font-size: 14px; color: $ink; min-width: 0; }
.pt-search input::placeholder { color: #9db0c4; }

.pt-user { display: flex; align-items: center; gap: 10px; cursor: pointer; outline: none; }
.pt-user-avatar { position: relative; width: 44px; height: 44px; border-radius: 50%; overflow: visible; flex: none; }
.pt-user-avatar img, .pt-user-avatar > span {
  width: 44px; height: 44px; border-radius: 50%; object-fit: cover; display: flex;
  align-items: center; justify-content: center; font-weight: 800; color: #fff; font-size: 17px;
  border: 2px solid rgba(255,255,255,.95); box-shadow: 0 6px 14px -6px rgba(60,100,140,.5);
}
.pt-user-dot {
  position: absolute; right: -1px; bottom: -1px; width: 12px; height: 12px; border-radius: 50%;
  background: #36d17c; border: 2px solid #f2f7fb;
}
.pt-user-meta { display: flex; flex-direction: column; line-height: 1.25; }
.pt-user-name { font-size: 15px; font-weight: 800; color: #1d3550; }
.pt-user-sub { display: flex; align-items: center; gap: 6px; font-size: 12px; color: $faint; }
.pt-user-caret { color: #5a6d84; font-size: 13px; }

/* ---------- 主网格 ---------- */
.pt-grid {
  display: grid;
  grid-template-columns: minmax(440px, .94fr) 1.06fr;
  grid-template-rows: auto 1fr;
  gap: 22px;
}
.pt-hero {
  grid-row: 1 / 3; padding: 34px 38px 30px; display: flex; flex-direction: column; overflow: hidden;
  border-radius: 30px;
  background:
    linear-gradient(180deg, rgba(244,248,253,.46) 0%, rgba(235,243,249,.22) 34%, rgba(232,246,244,.28) 100%) padding-box,
    $glass-noise padding-box,
    linear-gradient(155deg, rgba(238,244,250,.38), rgba(226,242,244,.20)) padding-box,
    linear-gradient(132deg,
      rgba(91,151,205,.58) 0%,
      rgba(255,255,255,.90) 14%,
      rgba(143,205,232,.38) 43%,
      rgba(83,221,190,.34) 72%,
      rgba(255,255,255,.88) 88%,
      rgba(105,166,214,.52) 100%) border-box;
  backdrop-filter: blur(13px) saturate(1.06);
  box-shadow:
    0 26px 60px -28px rgba(64, 104, 148, .34),
    0 0 46px -20px rgba(80, 200, 220, .42),
    inset 0 1.5px 0 rgba(255,255,255,.78),
    inset 0 0 0 1px rgba(126, 170, 210, .13),
    inset 0 -1px 0 rgba(116, 205, 210, .20);
}
/* 左卡顶部细点阵 + 右上柔光 */
.pt-hero::before {
  content: ''; position: absolute; inset: 0; border-radius: inherit; pointer-events: none;
  background:
    linear-gradient(112deg, transparent 0%, transparent 37%, rgba(255,255,255,.22) 46%, rgba(255,255,255,.05) 52%, transparent 61%),
    radial-gradient(ellipse 430px 250px at 98% 110%, rgba(94, 224, 205, .20), transparent 70%),
    radial-gradient(ellipse 460px 220px at 88% -8%, rgba(255,255,255,.62), transparent 70%);
}
.pt-hero::after {
  content: ''; position: absolute; right: 0; top: 0; width: 440px; height: 250px; pointer-events: none;
  background-image: radial-gradient(rgba(105, 140, 182, .18) 1.2px, transparent 1.5px);
  background-size: 18px 18px;
  -webkit-mask-image: radial-gradient(ellipse at 82% 0%, #000 0%, transparent 70%);
  mask-image: radial-gradient(ellipse at 82% 0%, #000 0%, transparent 70%);
}
.pt-hero-head, .pt-hero-body, .pt-hero-actions { position: relative; z-index: 1; }

.pt-constellation { position: absolute; right: 18px; top: 26px; width: 300px; opacity: .8; pointer-events: none; z-index: 0; }
.pt-hero-head { display: flex; align-items: center; gap: 26px; position: relative; }
.pt-emblem {
  width: 150px; height: 150px; flex: none; border-radius: 50%;
  padding: 0; background: transparent;
  filter: drop-shadow(0 16px 26px rgba(50, 90, 140, .28));
}
.pt-emblem img {
  width: 100%; height: 100%; border-radius: 50%; object-fit: cover;
  mix-blend-mode: multiply;
}
.pt-hero-title { min-width: 0; }
.pt-hero-title h1 { margin: 0 0 10px; font-size: 44px; font-weight: 900; letter-spacing: 4px; color: #122f4b; line-height: 1.05; text-shadow: 0 2px 12px rgba(90, 130, 175, .22); }
.pt-created-pill {
  display: inline-block; padding: 4px 16px; border-radius: 999px; font-size: 14px; color: #5a7390;
  border: 1px solid rgba(96, 150, 195, .38); background: rgba(255,255,255,.45);
}
.pt-hero-slogan { margin: 12px 0 0; font-size: 16px; color: #5f748c; letter-spacing: 1px; }
.pt-handwrite {
  position: absolute; right: 6px; bottom: -6px; text-align: right;
  font-size: 15px; line-height: 1.7; letter-spacing: 3px; color: rgba(64, 116, 160, .42);
  transform: rotate(-7deg); font-weight: 600;
}

.pt-hero-body { flex: 1; display: flex; align-items: center; gap: 54px; padding: 24px 6px 20px; }
.pt-ring { position: relative; width: 204px; height: 204px; flex: none; }
.pt-ring svg { width: 100%; height: 100%; overflow: visible; }
.pt-ring-track { fill: none; stroke: rgba(214, 226, 239, .72); stroke-width: 15; }
.pt-ring-seg {
  fill: none; stroke-width: 15; stroke-linecap: round;
  filter: drop-shadow(0 3px 7px rgba(70, 190, 200, .28));
  transition: stroke-dasharray .6s ease;
}
.pt-ring-arc {
  fill: none; stroke: url(#ptRingGrad); stroke-width: 13; stroke-linecap: round;
  transition: stroke-dasharray .6s ease;
  filter: drop-shadow(0 4px 8px rgba(53, 211, 190, .35));
}
.pt-ring-orbit { fill: none; stroke: rgba(110, 150, 190, .22); stroke-width: 1; stroke-dasharray: 2 7; }
.pt-ring-center {
  position: absolute; inset: 30px; z-index: 2; border-radius: 50%;
  display: flex; flex-direction: column; align-items: center; justify-content: center;
  background: radial-gradient(circle at 38% 28%, rgba(255,255,255,.86) 0%, rgba(245,249,253,.58) 62%, rgba(231,240,248,.30) 100%);
  border: 1px solid rgba(255,255,255,.72);
  box-shadow: inset 0 2px 12px rgba(110,145,180,.10), 0 12px 24px -18px rgba(70,110,150,.42);
}
.pt-ring-num { font-size: 42px; font-weight: 900; color: #17324d; line-height: 1; }
.pt-ring-num i { font-style: normal; font-size: 22px; font-weight: 700; color: #7d90a7; margin-left: 2px; }
.pt-ring-label { margin-top: 8px; font-size: 15px; color: $sub; letter-spacing: 2px; }

/* 环周立体小行星 */
.pt-planet {
  position: absolute; border-radius: 50%; pointer-events: none; z-index: 0;
  background: radial-gradient(circle at 32% 28%, #ffffff 0%, #e4ecf6 30%, #b7c8dc 62%, #849bb7 100%);
  box-shadow: inset -4px -5px 10px rgba(74, 96, 128, .35), 0 8px 16px -8px rgba(70, 100, 140, .55);
}
.pt-planet--p1 { width: 20px; height: 20px; left: -28px; top: 92px; }
.pt-planet--p2 { width: 38px; height: 38px; left: -22px; bottom: -12px; }
.pt-planet--p3 { width: 19px; height: 19px; right: -12px; top: 124px; }
.pt-planet--p4 { width: 28px; height: 28px; right: 4px; bottom: -22px; }

.pt-metrics { list-style: none; margin: 0; padding: 0; flex: 1; display: grid; gap: 18px; }
.pt-metrics li { display: flex; align-items: center; gap: 14px; }
.pt-m-icon {
  width: 40px; height: 40px; flex: none; border-radius: 50%;
  display: inline-flex; align-items: center; justify-content: center;
  background: rgba(74, 158, 196, .13); color: #3d86b8; font-size: 19px;
}
.pt-m-icon-img {
  width: 44px; height: 44px; flex: none; border-radius: 50%; object-fit: contain;
  mix-blend-mode: multiply; filter: drop-shadow(0 5px 9px rgba(80, 130, 170, .12));
}
.pt-m-icon--flame { color: #20b3a4; background: rgba(32, 189, 173, .13); }
.pt-m-label { font-size: 16px; color: #586c84; flex: 1; }
.pt-m-value { font-size: 23px; font-weight: 900; color: $teal-deep; letter-spacing: .5px; }

.pt-hero-actions { display: grid; grid-template-columns: .82fr 1fr; gap: 24px; }
.pt-btn {
  position: relative; overflow: hidden;
  display: inline-flex; align-items: center; justify-content: center; gap: 10px;
  border-radius: 999px; font-size: 17px; font-weight: 800; letter-spacing: 2px; cursor: pointer;
  padding: 13px 22px; text-decoration: none;
  transition: transform .14s ease, box-shadow .22s ease, background .22s ease;
  border: 1.5px solid transparent; outline: none;
}
.pt-btn:focus-visible { box-shadow: 0 0 0 3px rgba(64, 200, 185, .35); }
.pt-btn:active { transform: scale(.965); }
.pt-btn--lg { height: 60px; font-size: 20px; border-radius: 999px; }
.pt-btn--primary {
  color: #fff;
  border-color: transparent;
  background:
    linear-gradient(100deg, #13bdac 0%, #2bd2b4 46%, #79e7a6 100%) padding-box,
    linear-gradient(132deg, rgba(255,255,255,.96) 0%, rgba(126,244,220,.58) 46%, rgba(255,255,255,.86) 100%) border-box;
  text-shadow: 0 2px 4px rgba(8, 122, 106, .35);
  box-shadow:
    0 16px 30px -12px rgba(20, 178, 158, .75),
    0 4px 10px -4px rgba(20, 178, 158, .45),
    inset 0 2px 0 rgba(255,255,255,.55),
    inset 0 -3px 8px rgba(8, 130, 112, .22);
}
/* 顶部玻璃高光 */
.pt-btn--primary::after {
  content: ''; position: absolute; left: 2px; right: 2px; top: 2px; height: 46%;
  border-radius: 999px 999px 40% 40% / 999px 999px 100% 100%; pointer-events: none;
  background: linear-gradient(180deg, rgba(255,255,255,.42), rgba(255,255,255,0));
}
/* 倾斜扫光 */
.pt-btn--primary::before {
  content: ''; position: absolute; top: -20%; bottom: -20%; width: 38%; left: -55%;
  background: linear-gradient(105deg, transparent, rgba(255,255,255,.5), transparent);
  transform: skewX(-18deg); pointer-events: none;
}
.pt-btn--primary:hover { transform: translateY(-1px); box-shadow: 0 20px 36px -12px rgba(20, 178, 158, .82), inset 0 2px 0 rgba(255,255,255,.6); }
.pt-btn--primary:hover::before { animation: ptSweep .85s ease; }
.pt-btn--primary:active { transform: translateY(0) scale(.97); }
.pt-btn--ghost {
  color: #465c75;
  border-color: transparent;
  background:
    linear-gradient(180deg, rgba(255,255,255,.92), rgba(238,244,250,.72)) padding-box,
    linear-gradient(132deg, rgba(126,164,200,.42) 0%, rgba(255,255,255,.96) 28%, rgba(116,214,205,.34) 72%, rgba(126,164,200,.42) 100%) border-box;
  text-shadow: 0 1px 0 rgba(255,255,255,.8);
  box-shadow: 0 12px 24px -16px rgba(70,110,150,.5), inset 0 2px 0 rgba(255,255,255,.95), inset 0 -2px 6px rgba(150,175,205,.14);
}
.pt-btn--ghost:hover { background: linear-gradient(180deg, #fff, #eaf2f8); border-color: rgba(110, 160, 190, .55); }
.pt-btn--ghost:active { transform: scale(.97); }
.pt-btn-gear {
  width: 27px; height: 27px; object-fit: contain; flex: none;
  mix-blend-mode: multiply; filter: drop-shadow(0 2px 3px rgba(90,110,140,.18));
}

/* ---------- 右上两张卡 ---------- */
.pt-toprow { display: grid; grid-template-columns: .92fr 1.08fr; gap: 22px; }
.pt-buff, .pt-apply { padding: 22px 24px; min-width: 0; }
.pt-buff { position: relative; overflow: hidden; }
.pt-buff::before {
  content: ''; position: absolute; inset: 0; border-radius: inherit; pointer-events: none;
  background:
    linear-gradient(112deg, transparent 0%, transparent 42%, rgba(255,255,255,.20) 50%, transparent 59%),
    radial-gradient(ellipse 158px 40px at calc(100% - 105px) 138px, rgba(90, 225, 205, .30), transparent 70%);
}
.pt-buff-crystal { z-index: 1; }
.pt-buff > header, .pt-buff-num, .pt-gain-list { position: relative; z-index: 1; }
.pt-buff-crystal {
  position: absolute; right: 14px; top: 44px; width: 108px; object-fit: contain;
  mix-blend-mode: multiply; opacity: .96; pointer-events: none;
  -webkit-mask-image: radial-gradient(ellipse 78% 82% at 50% 48%, #000 42%, rgba(0,0,0,.76) 62%, rgba(0,0,0,.18) 74%, transparent 82%);
  mask-image: radial-gradient(ellipse 78% 82% at 50% 48%, #000 42%, rgba(0,0,0,.76) 62%, rgba(0,0,0,.18) 74%, transparent 82%);
}
.pt-buff-num { font-size: 58px; line-height: 1.1; font-weight: 900; color: $teal-deep; margin: 8px 0 6px; }
.pt-gain-list { list-style: none; margin: 0; padding: 0; }
.pt-gain-list li {
  display: flex; align-items: center; justify-content: space-between;
  padding: 9px 0; border-top: 1px solid $line; font-size: 15px; color: #4d6178;
}
.pt-gain-value { color: $teal-deep; font-size: 19px; font-weight: 900; }
.pt-gain-empty { justify-content: center !important; color: $faint; font-size: 13px; }

.pt-apply-right { margin-left: auto; display: flex; align-items: center; gap: 12px; }
.pt-apply-right > b { font-size: 34px; font-weight: 900; color: $teal-deep; line-height: 1; }
.pt-mail {
  width: 42px; height: 42px; border-radius: 13px; display: inline-flex; align-items: center; justify-content: center;
  background: rgba(52, 196, 178, .14); color: $teal-deep; font-size: 21px; font-style: normal;
}
.pt-apply-list { margin-top: 14px; display: grid; gap: 10px; }
.pt-apply-item {
  display: flex; align-items: center; gap: 12px; padding: 11px 14px;
  background: linear-gradient(180deg, rgba(255,255,255,.88), rgba(255,255,255,.62));
  border: 1px solid rgba(255,255,255,.92);
  border-radius: 16px;
  box-shadow: 0 8px 18px -14px rgba(70,110,150,.4), inset 0 1px 0 rgba(255,255,255,.95);
}
.pt-apply-info { flex: 1; min-width: 0; }
.pt-apply-name { font-size: 16px; font-weight: 800; color: #223a55; }
.pt-apply-lv { font-size: 12.5px; color: #8a9bb0; margin-top: 1px; }
.pt-apply-sub { font-size: 12.5px; color: $faint; margin-top: 2px; line-height: 1.35; }
.pt-apply-ops { display: flex; gap: 8px; flex: none; }
.pt-mini-btn {
  border: 1.5px solid transparent; cursor: pointer; border-radius: 999px; padding: 8px 20px;
  font-size: 14.5px; font-weight: 800; letter-spacing: 1px;
  transition: transform .14s, box-shadow .2s, filter .2s;
}
.pt-mini-btn:active { transform: scale(.93); }
.pt-mini-btn:disabled { opacity: .55; cursor: default; transform: none; }
.pt-mini-btn--ok {
  color: #fff; text-shadow: 0 1px 3px rgba(8,120,105,.35);
  background: linear-gradient(100deg, #2fd3bf, #19b3a2 55%, #4fdcae);
  border-color: rgba(255,255,255,.6);
  box-shadow: 0 10px 18px -9px rgba(24,177,162,.75), inset 0 1.5px 0 rgba(255,255,255,.5);
}
.pt-mini-btn--ok:hover:not(:disabled) { filter: brightness(1.05); transform: translateY(-1px); }
.pt-mini-btn--no {
  color: #5a6f88;
  background: linear-gradient(180deg, #eef3f9, #d7e1ec);
  border-color: rgba(150,172,198,.35);
  box-shadow: inset 0 1.5px 0 rgba(255,255,255,.9), 0 6px 12px -10px rgba(80,110,150,.6);
}
.pt-mini-btn--no:hover:not(:disabled) { background: linear-gradient(180deg, #f4f8fc, #dfe8f2); transform: translateY(-1px); }
.pt-mini-empty {
  display: flex; align-items: center; justify-content: center; gap: 8px;
  padding: 26px 0; color: $faint; font-size: 14px;
}

/* ---------- 成员列表 ---------- */
.pt-members { padding: 20px 26px 16px; display: flex; flex-direction: column; min-height: 0; }
.pt-members-head { margin-bottom: 6px; }
.pt-head-ico { color: #5a86b4; font-size: 21px; }
.pt-head-count { font-size: 18px; font-weight: 800; color: $teal-deep; }
.pt-live-dot {
  display: inline-block; width: 9px; height: 9px; border-radius: 50%;
  background: #34d17b; box-shadow: 0 0 0 3px rgba(52,209,123,.16); margin: 0 2px;
}
.pt-live-dot.is-off { background: #b6c2d0; box-shadow: none; }
.pt-view-all {
  margin-left: auto; color: $teal-deep; font-size: 15px; font-weight: 700; cursor: pointer;
  display: inline-flex; align-items: center; gap: 4px; text-decoration: none;
}
.pt-view-all:hover { text-decoration: underline; }

.pt-member-list { flex: 1; }
.pt-member-row {
  display: grid;
  grid-template-columns: 54px 1.55fr .72fr .95fr 42px 34px;
  align-items: center; gap: 12px;
  padding: 11px 6px; border-top: 1px solid rgba(143, 168, 196, .20);
}
.pt-member-row:first-child { border-top-color: rgba(143, 168, 196, .26); }
.pt-avatar { position: relative; border-radius: 50%; overflow: hidden; flex: none; display: inline-flex; align-items: center; justify-content: center; font-weight: 800; }
.pt-avatar img { width: 100%; height: 100%; object-fit: cover; }
.pt-avatar--lg { width: 50px; height: 50px; font-size: 18px; border: 2px solid rgba(255,255,255,.95); box-shadow: 0 6px 14px -8px rgba(60,100,140,.55); }
.pt-avatar--md { width: 44px; height: 44px; font-size: 16px; border: 2px solid rgba(255,255,255,.95); }
.pt-member-id { min-width: 0; }
.pt-member-name { font-size: 17px; font-weight: 800; color: #223a55; }
.pt-member-tags { margin-top: 4px; display: flex; align-items: center; gap: 8px; }
.pt-member-lv { font-size: 13.5px; color: #8a9bb0; font-weight: 600; }
.pt-role-tag {
  display: inline-block; padding: 1px 10px; border-radius: 7px; font-size: 12px; font-style: normal;
  color: #7488a0; background: rgba(130, 155, 185, .14); border: 1px solid rgba(130,155,185,.22);
}
.pt-role-tag.is-leader { color: $teal-deep; background: rgba(32,189,173,.12); border-color: rgba(32,189,173,.28); }
.pt-member-status { display: flex; align-items: center; gap: 8px; font-size: 15px; color: #58708a; }
.pt-chat-btn {
  justify-self: start; cursor: pointer; border-radius: 999px; padding: 8px 26px; font-size: 14.5px; font-weight: 800; letter-spacing: 1px;
  color: $teal-deep;
  background: linear-gradient(180deg, rgba(255,255,255,.85), rgba(232,248,245,.55));
  border: 1.5px solid rgba(32,189,173,.55);
  box-shadow: inset 0 1.5px 0 rgba(255,255,255,.9), 0 8px 16px -12px rgba(24,170,155,.55);
  transition: all .16s;
}
.pt-chat-btn:hover { background: linear-gradient(180deg, rgba(255,255,255,.95), rgba(214,245,239,.8)); border-color: rgba(20,170,155,.8); transform: translateY(-1px); box-shadow: 0 10px 18px -12px rgba(24,170,155,.7); }
.pt-chat-btn:active { transform: scale(.94); }
.pt-icon-btn {
  width: 34px; height: 34px; border: 0; border-radius: 10px; cursor: pointer;
  background: transparent; color: #7186a0; font-size: 18px; display: inline-flex; align-items: center; justify-content: center;
}
.pt-icon-btn:hover { background: rgba(110,145,175,.12); color: $teal-deep; }
.pt-members-empty { padding: 40px 0; }

/* ---------- 底部条 ---------- */
.pt-foot {
  margin-top: 22px; padding: 18px 30px;
  display: grid; grid-template-columns: 330px 1fr 210px 250px; align-items: center; gap: 28px;
  background:
    linear-gradient(180deg, rgba(255,255,255,.62) 0%, rgba(255,255,255,0) 42%),
    linear-gradient(155deg, rgba(250,253,255,.80), rgba(238,248,250,.52));
  box-shadow:
    0 20px 48px -26px rgba(64, 104, 148, .34),
    inset 0 1.5px 0 rgba(255,255,255,.98),
    inset 0 -1px 0 rgba(150,180,210,.12);
}
.pt-foot-slogan {
  display: flex; align-items: center; gap: 10px; font-size: 21px; font-weight: 900; letter-spacing: 2px;
  background: linear-gradient(90deg, #176b86, #13a98f); -webkit-background-clip: text; background-clip: text; color: transparent;
}
.pt-foot-moon {
  width: 44px; height: 42px; flex: none;
  filter: drop-shadow(0 4px 8px rgba(32, 189, 173, .22));
}
.pt-spark { flex: none; }
.pt-foot-label { font-size: 14px; color: $sub; margin-bottom: 8px; }
.pt-foot-strong { font-size: 18px; font-weight: 800; color: #223a55; }
.pt-foot-strong--teal { font-size: 28px; color: $teal-deep; line-height: 1; }
.pt-foot-exp { display: grid; grid-template-columns: auto 1fr auto; align-items: center; gap: 16px; }
.pt-foot-exp .pt-foot-label { margin: 0; font-size: 16px; font-weight: 700; color: #4d6178; }
.pt-exp-track { position: relative; height: 14px; border-radius: 999px; background: linear-gradient(180deg, #d7e0ec, #e6edf5); overflow: visible; box-shadow: inset 0 2px 4px rgba(110,140,170,.22), inset 0 -1px 0 rgba(255,255,255,.7); }
.pt-exp-fill {
  position: relative; height: 100%; border-radius: 999px; overflow: hidden;
  background: linear-gradient(90deg, #6fb6f2, #35d3be 58%, #8be88f);
  box-shadow: 0 0 12px rgba(53,211,190,.55), inset 0 1.5px 0 rgba(255,255,255,.5);
  transition: width .8s cubic-bezier(.22,.9,.32,1);
}
.pt-exp-fill::before {
  content: ''; position: absolute; inset: 0;
  background: linear-gradient(100deg, transparent 20%, rgba(255,255,255,.5) 50%, transparent 80%);
  transform: translateX(-100%); animation: ptShimmer 2.8s ease-in-out infinite;
}
.pt-exp-knob {
  position: absolute; top: 50%; width: 18px; height: 18px; z-index: 2;
  transform: translateY(-50%); border-radius: 50%; pointer-events: none;
  background: radial-gradient(circle at 34% 28%, #ffffff 0%, #f2fbf8 55%, #cdeee7 100%);
  box-shadow: 0 2px 7px rgba(30,170,155,.5), 0 0 0 3px rgba(255,255,255,.55);
}
.pt-exp-pct { font-size: 22px; font-weight: 900; color: #223a55; }
.pt-foot-reward { display: flex; align-items: center; gap: 12px; border-left: 1px solid $line; padding-left: 24px; }
.pt-reward-img {
  width: 44px; height: 40px; object-fit: contain; flex: none; mix-blend-mode: multiply;
  -webkit-mask-image: radial-gradient(ellipse 94% 92% at 50% 50%, #000 72%, rgba(0,0,0,.82) 88%, transparent 100%);
  mask-image: radial-gradient(ellipse 94% 92% at 50% 50%, #000 72%, rgba(0,0,0,.82) 88%, transparent 100%);
}
.pt-foot-activity { display: flex; align-items: center; justify-content: space-between; gap: 10px; border-left: 1px solid $line; padding-left: 24px; }
.pt-foot-chart { width: 96px; height: auto; flex: none; }

/* ---------- 状态页 ---------- */
.pt-state { padding: 70px 40px; text-align: center; }
.pt-state-icon { font-size: 52px; color: #8fb4d4; margin-bottom: 16px; }
.pt-state-title { font-size: 22px; font-weight: 800; margin-bottom: 10px; }
.pt-state-desc { color: $sub; font-size: 14.5px; line-height: 1.8; max-width: 560px; margin: 0 auto 24px; }
.pt-state-actions { display: flex; gap: 14px; justify-content: center; }
.pt-state-actions .pt-btn { text-decoration: none; }

/* ---------- 响应式 ---------- */
@media (max-width: 1440px) {
  .pt-nav-item { padding: 9px 22px; font-size: 16px; }
  .pt-search { width: 210px; }
  .pt-hero-title h1 { font-size: 38px; }
  .pt-hero { padding: 28px; }
  .pt-hero-body { gap: 24px; }
  .pt-ring { width: 172px; height: 172px; }
}
@media (max-width: 1200px) {
  .pt-header { grid-template-columns: 1fr; justify-items: center; padding: 18px 20px 0; }
  .pt-header-right { justify-self: stretch; justify-content: space-between; }
  .pt-grid { grid-template-columns: 1fr; }
  .pt-hero { grid-row: auto; }
  .pt-foot { grid-template-columns: 1fr 1fr; }
  .pt-foot-reward, .pt-foot-activity { border-left: 0; padding-left: 0; }
}

/* ---------- 大屏高保真档：按 2047×1152 原稿比例（约 0.94）校准 ---------- */
@media (min-width: 1600px) {
  .pt-header { padding: 18px 44px 0; }
  .pt-brand-logo { width: 84px; height: 60px; }
  .pt-brand-logo.is-full-lockup { width: 302px; height: auto; }
  .pt-bg-edge { top: 112px; width: 162px; }
  .pt-brand-name { font-size: 40px; letter-spacing: 4px; }
  .pt-brand-slogan { font-size: 14px; letter-spacing: 5px; }
  .pt-nav { padding: 7px; }
  .pt-nav-item { padding: 13px 40px; font-size: 20px; }
  .pt-search { width: 322px; height: 48px; }
  .pt-search input { font-size: 16px; }
  .pt-user-avatar,
  .pt-user-avatar img,
  .pt-user-avatar > span { width: 52px; height: 52px; }
  .pt-user-name { font-size: 18px; }
  .pt-user-sub { font-size: 14px; }

  .pt-grid,
  .pt-foot,
  .pt-state { width: min(1684px, 82.6vw); }
  .pt-grid {
    margin-top: 31px; gap: 20px;
    grid-template-columns: 0.9fr 1fr;
  }
  .pt-hero { padding: 38px 48px 34px; }
  .pt-emblem { width: 182px; height: 182px; }
  .pt-hero-head { gap: 32px; }
  .pt-hero-title h1 { font-size: 60px; letter-spacing: 5px; margin-bottom: 14px; }
  .pt-created-pill { font-size: 16px; padding: 5px 20px; }
  .pt-hero-slogan { font-size: 18px; margin-top: 14px; }
  .pt-handwrite { font-size: 17px; }
  .pt-constellation { width: 340px; }
  .pt-hero-body { gap: 112px; padding: 18px 8px 14px; }
  .pt-ring { width: 232px; height: 232px; }
  .pt-planet--p1 { width: 24px; height: 24px; left: -34px; top: 106px; }
  .pt-planet--p2 { width: 44px; height: 44px; left: -28px; bottom: -14px; }
  .pt-planet--p3 { width: 22px; height: 22px; right: -14px; top: 140px; }
  .pt-planet--p4 { width: 32px; height: 32px; right: 6px; bottom: -26px; }
  .pt-ring-num { font-size: 50px; }
  .pt-ring-num i { font-size: 26px; }
  .pt-ring-label { font-size: 17px; }
  .pt-metrics { gap: 25px; }
  .pt-m-icon { width: 46px; height: 46px; font-size: 22px; }
  .pt-m-icon-img { width: 48px; height: 48px; }
  .pt-m-label { font-size: 19px; }
  .pt-m-value { font-size: 28px; }
  .pt-hero-actions { gap: 26px; grid-template-columns: .82fr 1fr; }
  .pt-btn--lg { height: 66px; font-size: 21px; border-radius: 20px; }
  .pt-btn-gear { width: 31px; height: 31px; }

  .pt-toprow { gap: 26px; grid-template-columns: 0.91fr 1fr; }
  .pt-buff, .pt-apply { padding: 18px 22px; }
  .pt-card-head h3 { font-size: 23px; }
  .pt-info-dot { width: 21px; height: 21px; line-height: 20px; font-size: 13px; }
  .pt-buff-num { font-size: 58px; margin: 4px 0 2px; }
  .pt-buff-crystal { width: 132px; top: 42px; right: 14px; }
  .pt-gain-list li { padding: 8px 0; font-size: 17px; }
  .pt-gain-value { font-size: 22px; }
  .pt-apply-right > b { font-size: 38px; }
  .pt-mail { width: 46px; height: 46px; font-size: 23px; }
  .pt-apply-list { gap: 12px; margin-top: 14px; }
  .pt-apply-item { padding: 10px 14px; gap: 12px; }
  .pt-avatar--md { width: 52px; height: 52px; }
  .pt-apply-name { font-size: 18px; }
  .pt-apply-lv { font-size: 14px; }
  .pt-apply-sub { font-size: 13.5px; white-space: nowrap; }
  .pt-mini-btn { padding: 9px 18px; font-size: 15px; }

  .pt-members { padding: 22px 30px 20px; }
  .pt-members-head { margin-bottom: 8px; }
  .pt-head-count { font-size: 20px; }
  .pt-view-all { font-size: 17px; }
  .pt-member-list { display: flex; flex-direction: column; }
  .pt-member-row {
    flex: 1 1 0; min-height: 83px;
    grid-template-columns: 64px 1.55fr .72fr .95fr 46px 40px;
    gap: 14px; padding: 6px 8px;
  }
  .pt-avatar--lg { width: 62px; height: 62px; font-size: 22px; }
  .pt-member-name { font-size: 20px; }
  .pt-member-lv { font-size: 15px; }
  .pt-role-tag { font-size: 13px; padding: 2px 12px; }
  .pt-member-status { font-size: 17px; }
  .pt-chat-btn { padding: 9px 28px; font-size: 16px; }
  .pt-icon-btn { width: 38px; height: 38px; font-size: 20px; }

  .pt-foot {
    margin-top: 10px; height: 84px; padding: 0 38px;
    grid-template-columns: 360px 1fr 210px 250px; gap: 34px;
  }
  .pt-foot-slogan { font-size: 25px; }
  .pt-foot-moon { width: 46px; height: 44px; }
  .pt-foot-label { font-size: 15px; }
  .pt-foot-exp .pt-foot-label { font-size: 17px; }
  .pt-exp-track { height: 15px; }
  .pt-exp-pct { font-size: 25px; }
  .pt-foot-strong { font-size: 20px; }
  .pt-foot-strong--teal { font-size: 32px; }
  .pt-reward-img { width: 48px; height: 44px; }
  .pt-foot-chart { width: 104px; }
}

/* ---------- 动效：入场 / 浮动 / 闪烁 / 扫光 ---------- */
.pt-m-value, .pt-buff-num, .pt-exp-pct, .pt-ring-num, .pt-head-count,
.pt-apply-right > b, .pt-foot-strong--teal {
  font-variant-numeric: tabular-nums;
  font-family: $font-num;
  letter-spacing: .5px;
}
.pt-search:focus-within {
  border-color: rgba(32, 189, 173, .55);
  box-shadow: 0 0 0 3px rgba(32, 189, 173, .12), inset 0 2px 6px rgba(120,150,180,.08);
}
.pt-user-avatar img, .pt-user-avatar > span { transition: transform .2s, box-shadow .2s; }
.pt-user:hover .pt-user-avatar img, .pt-user:hover .pt-user-avatar > span {
  transform: translateY(-1px) scale(1.03);
  box-shadow: 0 10px 20px -8px rgba(60,100,140,.6);
}

@keyframes ptRise {
  from { opacity: 0; transform: translateY(20px) scale(.996); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}
@keyframes ptRowIn {
  from { opacity: 0; transform: translateX(14px); }
  to { opacity: 1; transform: translateX(0); }
}
@keyframes ptFloat {
  0%, 100% { transform: translateY(0); }
  50% { transform: translateY(-7px); }
}
@keyframes ptTwinkle {
  0%, 100% { opacity: .25; transform: scale(.72) rotate(0deg); }
  50% { opacity: 1; transform: scale(1.1) rotate(18deg); }
}
@keyframes ptShine {
  0% { left: -60%; }
  55%, 100% { left: 130%; }
}
@keyframes ptSweep {
  from { transform: translateX(0) skewX(-18deg); }
  to { transform: translateX(560%) skewX(-18deg); }
}
@keyframes ptEdgeSweep {
  0% { transform: translateX(-210%) skewX(-18deg); opacity: 0; }
  12% { opacity: 1; }
  48% { opacity: .85; }
  72%, 100% { transform: translateX(430%) skewX(-18deg); opacity: 0; }
}
@keyframes ptShimmer {
  0% { transform: translateX(-110%); }
  55%, 100% { transform: translateX(230%); }
}

.pt-header { animation: ptRise .65s cubic-bezier(.22,.9,.32,1) both; }
.pt-hero { animation: ptRise .7s .08s cubic-bezier(.22,.9,.32,1) both; }
.pt-buff { animation: ptRise .7s .16s cubic-bezier(.22,.9,.32,1) both; }
.pt-apply { animation: ptRise .7s .22s cubic-bezier(.22,.9,.32,1) both; }
.pt-members { animation: ptRise .7s .28s cubic-bezier(.22,.9,.32,1) both; }
.pt-foot { animation: ptRise .7s .34s cubic-bezier(.22,.9,.32,1) both; }

.pt-member-row { animation: ptRowIn .5s cubic-bezier(.22,.9,.32,1) both; }
.pt-member-row:nth-child(1) { animation-delay: .30s; }
.pt-member-row:nth-child(2) { animation-delay: .36s; }
.pt-member-row:nth-child(3) { animation-delay: .42s; }
.pt-member-row:nth-child(4) { animation-delay: .48s; }
.pt-member-row:nth-child(5) { animation-delay: .54s; }

.pt-planet { animation: ptFloat 6.5s ease-in-out infinite; }
.pt-planet--p2 { animation-duration: 7.5s; animation-delay: -1.4s; }
.pt-planet--p3 { animation-duration: 5.8s; animation-delay: -.8s; }
.pt-planet--p4 { animation-duration: 7s; animation-delay: -2.1s; }
.pt-buff-crystal { animation: ptFloat 5.6s ease-in-out infinite; }

.pt-particle.is-spark { animation: ptTwinkle 3.6s ease-in-out infinite; }
.pt-particle:nth-child(3n).is-spark { animation-delay: .9s; }
.pt-particle:nth-child(4n).is-spark { animation-delay: 1.7s; }
.pt-particle.is-dot { animation: ptTwinkle 4.6s ease-in-out infinite; }
.pt-particle:nth-child(3n).is-dot { animation-delay: 1.2s; }

@media (prefers-reduced-motion: reduce) {
  .pt-header, .pt-hero, .pt-buff, .pt-apply, .pt-members, .pt-foot,
  .pt-member-row, .pt-planet, .pt-buff-crystal, .pt-particle,
  .pt-nav-item.is-active::after, .pt-exp-fill::before, .pt-edge-skew::before {
    animation: none !important;
  }
  .pt-btn, .pt-mini-btn, .pt-chat-btn, .pt-nav-item { transition: none; }
}
</style>

<style lang="scss" scoped>
$ink: #1c3550;
$sub: #64788f;
$teal-deep: #0e9c8b;
/* ---------- 玩家门户独立单页面板扩展（复用上方玻璃设计变量与卡片语言） ---------- */
.pt-page { min-height: 100vh; }
.pt-btn:disabled { opacity: .55; cursor: not-allowed; transform: none !important; }
.pt-avatar-fallback { display: inline-flex; align-items: center; justify-content: center; width: 100%; height: 100%; font-size: 16px; }
.pt-avatar-img { position: absolute; inset: 0; width: 100%; height: 100%; border-radius: 50%; object-fit: cover; background: rgba(255,255,255,.85); }

.pt-header-right { display: flex; align-items: center; justify-self: end; gap: 14px; min-width: 0; }
.pt-login-top-btn { padding: 10px 22px; font-size: 15px; letter-spacing: 1px; white-space: nowrap; }
.pt-live-dot.is-off { background: #9db0c4; box-shadow: none; }
.pt-tab-badge {
  display: inline-flex; align-items: center; justify-content: center;
  min-width: 20px; height: 20px; padding: 0 6px; margin-left: 6px;
  border-radius: 999px; font-size: 12px; font-weight: 800; line-height: 1;
  background: #ff7d66; color: #fff; vertical-align: middle; letter-spacing: 0;
  box-shadow: 0 3px 8px rgba(255, 110, 90, .32);
}
.pt-nav-item.is-active .pt-tab-badge { background: #ffffff; color: #10a895; box-shadow: none; }

.pt-portal-body {
  position: relative; z-index: 1;
  width: calc(100% - 48px); max-width: 1684px;
  margin: 30px auto 0;
}
.pt-mine-grid { display: grid; grid-template-columns: minmax(0, 1.85fr) minmax(310px, 1fr); gap: 24px; align-items: start; }
.pt-left-col, .pt-right-col { display: flex; flex-direction: column; gap: 22px; min-width: 0; }
.pt-hero { padding: 26px 30px; }
.pt-hero-head { display: flex; align-items: center; gap: 16px; }
.pt-hero-title { font-size: 28px; font-weight: 900; color: $ink; letter-spacing: 1px; }
.pt-hero-slogan { display: flex; align-items: center; gap: 8px; margin-top: 8px; flex-wrap: wrap; font-size: 13px; color: $sub; }
.pt-hero-body { display: flex; align-items: center; justify-content: space-between; gap: 20px; margin-top: 22px; flex-wrap: wrap; }
.pt-hero-metrics { flex: 1; min-width: 260px; }
.pt-m-value--sm { font-size: 18px !important; }
.pt-leader-pill { display: inline-block; margin-top: 14px; padding: 5px 14px; border-radius: 999px; font-size: 12px; font-weight: 800; color: #0e9c8b; background: rgba(48, 211, 190, .12); border: 1px solid rgba(32, 189, 173, .3); }
.pt-hero .pt-ring { width: 168px; height: 168px; margin-right: 8px; }

.pt-notice-box { margin-top: 20px; padding: 16px 20px; border-radius: 18px; background: rgba(255,255,255,.55); border: 1px solid rgba(255,255,255,.9); box-shadow: inset 0 1px 3px rgba(110,145,175,.06); }
.pt-sub-title { font-size: 14px; font-weight: 800; color: #3b556f; letter-spacing: 1px; margin-bottom: 6px; }
.pt-notice-text { margin: 0; font-size: 14px; color: #4c637c; line-height: 1.7; white-space: pre-wrap; word-break: break-word; }
.pt-hero-actions { display: flex; align-items: center; gap: 12px; margin-top: 20px; flex-wrap: wrap; }

.pt-btn--sm { padding: 8px 16px; font-size: 13px; letter-spacing: 1px; border-radius: 12px; gap: 4px; }
.pt-btn--full { width: 100%; margin-top: 12px; }
.pt-btn--danger-ghost {
  color: #d95c5c;
  background: linear-gradient(180deg, rgba(255,248,248,.95), rgba(255,235,235,.75)) padding-box,
              linear-gradient(132deg, rgba(235,130,130,.45), rgba(255,255,255,.95)) border-box;
  box-shadow: 0 8px 18px -12px rgba(210, 90, 90, .4);
}
.pt-btn--danger-ghost:hover { background: #fff0f0; }

.pt-section-card { padding: 22px 26px; }
.pt-card-head.pt-between, .pt-between { justify-content: space-between; width: 100%; }
.pt-card-head-left { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.pt-card-head-left h3 { margin: 0; font-size: 19px; font-weight: 800; color: $ink; letter-spacing: 1px; }
.pt-count-pill { display: inline-flex; align-items: center; padding: 3px 11px; border-radius: 999px; font-size: 12px; font-weight: 700; color: #4e789c; background: rgba(130, 185, 228, .16); }
.pt-tag-chip { display: inline-block; padding: 3px 10px; border-radius: 999px; font-size: 12px; font-weight: 700; color: #557089; background: rgba(215, 231, 244, .62); border: 1px solid rgba(255,255,255,.85); }
.pt-role-tag.is-leader { color: #0b9e8a; font-weight: 800; }

.pt-member-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); gap: 12px; margin-top: 18px; }
.pt-member-card { display: flex; align-items: center; gap: 12px; padding: 12px 14px; border-radius: 18px; background: rgba(255,255,255,.56); border: 1px solid rgba(255,255,255,.9); transition: transform .16s, box-shadow .16s; }
.pt-member-card:hover { transform: translateY(-2px); box-shadow: 0 10px 22px -14px rgba(70, 110, 150, .35); }
.pt-member-info { min-width: 0; flex: 1; }
.pt-member-name { font-size: 15px; font-weight: 800; color: $ink; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.pt-member-tags { display: flex; align-items: center; gap: 8px; margin-top: 5px; flex-wrap: wrap; }
.pt-role-tag { font-size: 12px; color: #66809a; }
.pt-member-status { font-size: 12px; color: #9aaabd; }
.pt-member-status.is-online { color: #16ab8f; }

.pt-section-tip { margin: 8px 0 14px; font-size: 13px; color: $sub; }
.pt-buff-list { display: flex; flex-direction: column; gap: 12px; }
.pt-buff-item { display: flex; align-items: center; gap: 12px; padding: 13px 14px; border-radius: 16px; background: rgba(255,255,255,.56); border: 1px solid rgba(255,255,255,.9); }
.pt-buff-dot { width: 10px; height: 10px; border-radius: 50%; background: linear-gradient(135deg, #2fd6c2, #5fe2ac); box-shadow: 0 0 8px rgba(47,214,194,.6); flex: none; }
.pt-buff-info { flex: 1; min-width: 0; }
.pt-buff-name { font-size: 14px; font-weight: 800; color: $ink; }
.pt-buff-sub { font-size: 12px; color: $sub; margin-top: 2px; }
.pt-buff-time { font-size: 12px; font-weight: 700; color: #0e9c8b; white-space: nowrap; }
.pt-tip-card .pt-tip-line { font-size: 13px; color: #536c86; line-height: 1.8; margin: 0 0 8px; }
.pt-tip-card code { padding: 2px 7px; border-radius: 6px; background: rgba(255,255,255,.9); color: #0e9c8b; font-weight: 700; }

.pt-browse-toolbar-card { padding: 18px 24px; margin-bottom: 20px; }
.pt-browse-toolbar { display: flex; align-items: center; justify-content: space-between; gap: 16px; flex-wrap: wrap; }
.pt-toolbar-right { display: flex; align-items: center; gap: 10px; }
.pt-toolbar-input { width: 290px; }
.pt-browse-area { position: relative; min-height: 220px; }

.pt-team-cards { display: grid; grid-template-columns: repeat(auto-fill, minmax(335px, 1fr)); gap: 20px; }
.pt-team-card { padding: 20px 22px; display: flex; flex-direction: column; gap: 10px; transition: transform .2s ease, box-shadow .2s ease; }
.pt-team-card:hover { transform: translateY(-3px); box-shadow: 0 28px 56px -26px rgba(64, 104, 148, .48), inset 0 1.5px 0 rgba(255,255,255,.94); }
.pt-tc-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.pt-tc-name { font-size: 20px; font-weight: 900; color: $ink; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.pt-status-chip { flex: none; display: inline-block; padding: 4px 11px; border-radius: 999px; font-size: 12px; font-weight: 800; }
.pt-status-chip.is-open { color: #0c9b86; background: rgba(47, 214, 194, .14); border: 1px solid rgba(47, 214, 194, .3); }
.pt-status-chip.is-apply { color: #c4842a; background: rgba(246, 196, 105, .2); border: 1px solid rgba(235, 180, 90, .32); }
.pt-tc-tags { display: flex; gap: 6px; flex-wrap: wrap; min-height: 20px; }
.pt-tc-stats { display: grid; grid-template-columns: 1.3fr 1fr 1fr; gap: 8px; margin-top: 4px; padding: 11px 12px; border-radius: 14px; background: rgba(255,255,255,.5); }
.pt-tc-k { display: block; font-size: 11px; color: #8aa0b8; margin-bottom: 3px; }
.pt-tc-v { font-size: 14px; font-weight: 800; color: #243f5a; }
.pt-tc-v.is-full { color: #e06666; }
.pt-tc-notice { margin: 0; font-size: 13px; color: #5d748d; line-height: 1.6; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; min-height: 41px; }
.pt-tc-foot { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-top: auto; padding-top: 8px; flex-wrap: wrap; }
.pt-tc-actions { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.pt-muted-sm { font-size: 12px; color: #93a4b8; }
.pt-pagination-wrap { display: flex; justify-content: center; margin-top: 28px; }

.pt-create-body { display: flex; justify-content: center; }
.pt-create-card { width: min(640px, 100%); padding: 32px 36px; }
.pt-create-warn { margin: 16px 0; padding: 12px 16px; border-radius: 14px; font-size: 13.5px; color: #a86f1c; background: rgba(250, 219, 152, .28); border: 1px solid rgba(240, 195, 105, .4); line-height: 1.6; }
.pt-form-item { margin: 22px 0; }
.pt-form-label { display: block; font-size: 14px; font-weight: 800; color: $ink; margin-bottom: 10px; }
.pt-create-actions { display: flex; justify-content: flex-end; margin-top: 8px; }

.pt-my-apps { display: flex; flex-direction: column; gap: 14px; margin-top: 18px; }
.pt-my-app-item { display: flex; align-items: center; justify-content: space-between; gap: 14px; flex-wrap: wrap; padding: 16px 20px; border-radius: 18px; background: rgba(255,255,255,.58); border: 1px solid rgba(255,255,255,.92); }
.pt-my-app-main { min-width: 0; flex: 1; }
.pt-my-app-title { font-size: 17px; font-weight: 800; color: $ink; display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.pt-apply-bottom { margin-top: 24px; display: flex; justify-content: center; }
.pt-apply-item--row { display: flex; align-items: center; gap: 14px; padding: 14px 16px; border-radius: 16px; background: rgba(255,255,255,.58); border: 1px solid rgba(255,255,255,.92); margin-bottom: 10px; flex-wrap: wrap; }
.pt-online-mini { font-size: 12px; color: #16ab8f; margin-left: 8px; font-weight: 600; }
.pt-online-mini.is-off { color: #a0b0c0; }

.pt-portal-foot { position: relative; z-index: 1; margin: 36px auto 0; padding-bottom: 26px; display: flex; justify-content: center; align-items: center; gap: 10px; flex-wrap: wrap; font-size: 12.5px; color: #8095ac; letter-spacing: .5px; }
.pt-foot-sep { color: #b5c5d6; }

@media (max-width: 1320px) {
  .pt-header { grid-template-columns: 1fr; justify-items: center; row-gap: 14px; padding: 20px 24px 0; }
  .pt-header-right { justify-self: center; }
  .pt-nav { flex-wrap: wrap; justify-content: center; border-radius: 26px; }
  .pt-nav-item { padding: 9px 22px; font-size: 15px; }
}
@media (max-width: 960px) {
  .pt-mine-grid { grid-template-columns: 1fr; }
  .pt-team-cards { grid-template-columns: 1fr; }
  .pt-toolbar-input { width: 100%; }
  .pt-toolbar-right { width: 100%; }
}
</style>

<style lang="scss">
/* 弹窗专用样式：用 .pt-portal-dialog 作用域隔离，append-to-body 下也能生效且绝不污染 ERP 弹窗 */
.pt-portal-dialog { border-radius: 20px; overflow: hidden; }
.pt-portal-dialog .el-dialog__title { font-weight: 800; color: #1c3550; }
.pt-portal-dialog .pt-detail-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 16px; }
.pt-portal-dialog .pt-detail-title { font-size: 21px; font-weight: 900; color: #1c3550; margin-bottom: 4px; }
.pt-portal-dialog .pt-detail-block { margin-top: 14px; padding: 12px 14px; border-radius: 12px; background: #f5f9fc; }
.pt-portal-dialog .pt-sub-title { font-size: 13px; font-weight: 800; color: #3b556f; margin-bottom: 6px; }
.pt-portal-dialog .pt-notice-text { margin: 0; font-size: 13px; color: #4c637c; line-height: 1.7; white-space: pre-wrap; }
.pt-portal-dialog .pt-apply-sub { font-size: 12.5px; color: #7d92a8; margin-top: 3px; }
.pt-portal-dialog .pt-detail-members { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 6px; }
.pt-portal-dialog .pt-member-chip { display: inline-flex; align-items: center; padding: 4px 10px; border-radius: 8px; background: #fff; font-size: 12.5px; color: #38526d; border: 1px solid #e5eef6; }
.pt-portal-dialog .pt-member-chip em { font-style: normal; color: #0e9c8b; }
.pt-portal-dialog .pt-muted-sm { font-size: 12px; color: #93a4b8; }
.pt-portal-dialog .pt-status-chip { display: inline-block; padding: 4px 11px; border-radius: 999px; font-size: 12px; font-weight: 800; }
.pt-portal-dialog .pt-status-chip.is-open { color: #0c9b86; background: rgba(47, 214, 194, .14); }
.pt-portal-dialog .pt-status-chip.is-apply { color: #c4842a; background: rgba(246, 196, 105, .2); }
</style>
