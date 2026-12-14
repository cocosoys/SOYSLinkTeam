<template>
  <div class="pt-page" v-loading="loading">
    <!-- ============ 背景氛围：AI 精修纯背景 + 星点粒子 ============ -->
    <div class="pt-bg" aria-hidden="true">
      <img class="pt-bg-img" :src="bgImage" alt="">
      <img class="pt-bg-edge pt-bg-edge--left" :src="bgEdgeLeft" alt="">
      <img class="pt-bg-edge pt-bg-edge--right" :src="bgEdgeRight" alt="">
      <span class="pt-blob pt-blob--blue"></span>
      <span class="pt-blob pt-blob--mint"></span>
      <span class="pt-blob pt-blob--white"></span>
      <div class="pt-clouds pt-clouds--left"></div>
      <div class="pt-clouds pt-clouds--right"></div>
      <div class="pt-dots"></div>
      <svg class="pt-arcs" viewBox="0 0 2047 1152" preserveAspectRatio="xMidYMid slice" fill="none">
        <path d="M-140 252 C 200 118, 470 214, 706 122 C 940 32, 1130 44, 1338 150" stroke="rgba(255,255,255,.8)" stroke-width="1.6"/>
        <path d="M-90 308 C 236 190, 470 268, 694 192" stroke="rgba(110,155,205,.22)" stroke-width="1.2"/>
        <path d="M118 178 C 250 150, 360 158, 470 206" stroke="rgba(255,255,255,.55)" stroke-width="1.2"/>
        <path d="M1462 1188 C 1640 1036, 1858 1006, 2150 1062" stroke="rgba(74,196,180,.30)" stroke-width="1.8"/>
        <path d="M1388 1158 C 1608 1006, 1846 976, 2130 1012" stroke="rgba(255,255,255,.75)" stroke-width="1.4"/>
        <path d="M1560 1120 C 1720 1052, 1880 1042, 2047 1072" stroke="rgba(120,170,220,.20)" stroke-width="1.2"/>
      </svg>
      <div class="pt-particles">
        <span
          v-for="(p, i) in particles"
          :key="i"
          :class="['pt-particle', p.kind === 'spark' ? 'is-spark' : 'is-dot']"
          :style="{ left: p.x, top: p.y, width: p.s + 'px', height: p.s + 'px', opacity: p.o }"
        ></span>
      </div>
      <svg class="pt-waves" viewBox="0 0 2047 230" preserveAspectRatio="xMidYMax slice" fill="none">
        <defs>
          <linearGradient id="ptWaveMint" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0%" stop-color="#7fe0cd" stop-opacity="0"/>
            <stop offset="55%" stop-color="#5fdcc2" stop-opacity=".36"/>
            <stop offset="100%" stop-color="#4fd4be" stop-opacity=".22"/>
          </linearGradient>
          <linearGradient id="ptWaveBlue" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0%" stop-color="#8fbcec" stop-opacity=".28"/>
            <stop offset="100%" stop-color="#9fc4ec" stop-opacity="0"/>
          </linearGradient>
        </defs>
        <path d="M0 150 C 260 92 420 182 700 142 C 980 102 1120 42 1420 72 C 1680 98 1840 152 2047 112 L2047 230 L0 230 Z" fill="url(#ptWaveMint)"/>
        <path d="M0 184 C 300 132 520 202 820 170 C 1120 138 1320 98 1600 124 C 1800 142 1930 178 2047 160 L2047 230 L0 230 Z" fill="url(#ptWaveBlue)"/>
        <path d="M980 230 C 1240 152 1500 152 1740 178 C 1880 193 1980 192 2047 182 L2047 230 Z" fill="rgba(84, 220, 200, .28)"/>
      </svg>
      <div class="pt-gridlines"></div>
    </div>

    <!-- ============ 顶部导航 ============ -->
    <header class="pt-header">
      <div class="pt-brand" :class="{ 'is-full-lockup': demo }">
        <img
          class="pt-brand-logo"
          :class="{ 'is-full-lockup': demo }"
          :src="demo ? brandFullImage : brandLogoImage"
          alt="SOYSLinkTeam"
        >
        <div class="pt-brand-text">
          <div class="pt-brand-name">{{ team.name || 'SOYSLinkTeam' }}</div>
          <div class="pt-brand-slogan">星海无垠 · 同行更远</div>
        </div>
      </div>

      <nav class="pt-nav">
        <router-link
          v-for="t in tabs"
          :key="t.key"
          :to="t.to"
          class="pt-nav-item"
          :class="{ 'is-active': t.key === 'my' }"
        >{{ t.label }}</router-link>
      </nav>

      <div class="pt-header-right">
        <div class="pt-search">
          <i class="el-icon-search"></i>
          <input v-model="keyword" type="text" placeholder="搜索成员或队伍...">
        </div>
        <el-dropdown trigger="click" placement="bottom-end" @command="onUserCommand">
          <div class="pt-user">
            <span class="pt-user-avatar">
              <img v-if="userAvatar" :src="userAvatar" alt="">
              <span v-else>{{ userInitial }}</span>
              <i class="pt-user-dot"></i>
            </span>
            <span class="pt-user-meta">
              <span class="pt-user-name">{{ displayUserName }}</span>
              <span class="pt-user-sub">
                <template v-if="userLevel">Lv.{{ userLevel }}</template>
                <template v-else>{{ roleText }}</template>
                <svg class="pt-signal" width="20" height="12" viewBox="0 0 20 12" fill="none">
                  <rect x="0" y="8" width="3" height="4" rx="1" fill="#22bdae"/>
                  <rect x="5" y="5.5" width="3" height="6.5" rx="1" fill="#22bdae"/>
                  <rect x="10" y="3" width="3" height="9" rx="1" fill="#22bdae"/>
                  <rect x="15" y="0.5" width="3" height="11.5" rx="1" fill="#22bdae"/>
                </svg>
              </span>
            </span>
            <i class="el-icon-arrow-down pt-user-caret"></i>
          </div>
          <el-dropdown-menu slot="dropdown">
            <el-dropdown-item command="settings" icon="el-icon-setting">队伍设置</el-dropdown-item>
            <el-dropdown-item command="team" icon="el-icon-user">队伍管理（ERP）</el-dropdown-item>
            <el-dropdown-item divided command="logout" icon="el-icon-switch-button">退出登录</el-dropdown-item>
          </el-dropdown-menu>
        </el-dropdown>
      </div>
    </header>

    <!-- ============ 无队伍 / 无权限 / 错误态 ============ -->
    <section v-if="blockState" class="pt-card pt-state">
      <div class="pt-state-icon">
        <i :class="blockState === 'denied' ? 'el-icon-lock' : 'el-icon-user'"></i>
      </div>
      <div class="pt-state-title">
        {{ blockState === 'denied' ? '当前账号没有队伍管理权限' : (blockState === 'empty' ? '暂无可展示的队伍' : '队伍数据加载失败') }}
      </div>
      <div class="pt-state-desc">
        <template v-if="blockState === 'denied'">
          门户数据接口需要 <b>soyslinkteam.admin</b> 权限；权限粒度拆分（玩家只读接口）尚未落地，可先前往 ERP 队伍管理页验证。
        </template>
        <template v-else-if="blockState === 'empty'">当前服务端还没有任何队伍，或列表接口未返回数据。</template>
        <template v-else>{{ loadError || '请确认 SOYSHTTPOverMC 网关与后端服务正常。' }}</template>
      </div>
      <div class="pt-state-actions">
        <router-link class="pt-btn pt-btn--primary" :to="routeRoot + '/team'">前往队伍管理</router-link>
        <button class="pt-btn pt-btn--ghost" @click="loadAll">重新加载</button>
      </div>
    </section>

    <!-- ============ 主网格 ============ -->
    <main v-else class="pt-grid">
      <!-- ===== 左：队伍主卡 ===== -->
      <section class="pt-card pt-hero">
        <i class="pt-edge-skew" aria-hidden="true"></i>
        <svg class="pt-constellation" viewBox="0 0 360 220" fill="none" aria-hidden="true">
          <polyline points="40,150 120,70 200,110 300,40" stroke="rgba(80,140,190,.28)" stroke-width="1.4"/>
          <circle cx="40" cy="150" r="3.5" fill="#7fb2e0"/>
          <circle cx="120" cy="70" r="3" fill="#57c7b8"/>
          <circle cx="200" cy="110" r="3.5" fill="#7fb2e0"/>
          <circle cx="300" cy="40" r="4" fill="#57c7b8"/>
          <path d="M330 150 l4 10 10 4 -10 4 -4 10 -4-10 -10-4 10-4z" fill="rgba(87,199,184,.5)"/>
        </svg>

        <div class="pt-hero-head">
          <div class="pt-emblem">
            <img src="@/assets/portal/exact-emblem.png" alt="队伍徽记">
          </div>
          <div class="pt-hero-title">
            <h1>{{ team.name || '未命名队伍' }}</h1>
            <span class="pt-created-pill">创建于 {{ createdText }}</span>
            <p class="pt-hero-slogan">{{ team.notice || '跨越星辰，赴向更远的未来' }}</p>
          </div>
          <div class="pt-handwrite">星辰不止<br>相遇不息</div>
        </div>

        <div class="pt-hero-body">
          <!-- 成员环形图 -->
          <div class="pt-ring">
            <svg viewBox="0 0 200 200">
              <defs>
                <linearGradient id="ptRingGrad" x1="0" y1="1" x2="1" y2="0">
                  <stop offset="0%" stop-color="#6fb6f2"/>
                  <stop offset="52%" stop-color="#35d3be"/>
                  <stop offset="100%" stop-color="#5be28c"/>
                </linearGradient>
              </defs>
              <circle class="pt-ring-track" cx="100" cy="100" r="82"/>
              <g class="pt-ring-segs">
                <circle class="pt-ring-seg" cx="100" cy="100" r="82" stroke="#48d8b2"
                        stroke-dasharray="112 403" transform="rotate(-82 100 100)"/>
                <circle class="pt-ring-seg" cx="100" cy="100" r="82" stroke="#6be29f"
                        stroke-dasharray="112 403" transform="rotate(8 100 100)"/>
                <circle class="pt-ring-seg" cx="100" cy="100" r="82" stroke="#58cfe1"
                        stroke-dasharray="112 403" transform="rotate(98 100 100)"/>
                <circle class="pt-ring-seg" cx="100" cy="100" r="82" stroke="#79b9f2"
                        stroke-dasharray="112 403" transform="rotate(188 100 100)"/>
              </g>
              <circle class="pt-ring-orbit" cx="100" cy="100" r="95"/>
              <g transform="translate(31 57)">
                <rect x="-7" y="-7" width="14" height="14" rx="2" transform="rotate(45)" fill="#54d2bf" stroke="#ffffff" stroke-width="2"/>
              </g>
              <circle cx="24" cy="128" r="5" fill="#c3d2e4" stroke="#ffffff" stroke-width="2"/>
              <circle cx="172" cy="150" r="6" fill="#d7e0ec" stroke="#ffffff" stroke-width="2"/>
              <circle cx="148" cy="176" r="4" fill="#c9d6e6" stroke="#ffffff" stroke-width="2"/>
              <path d="M176 30 l2.6 7.4L186 40l-7.4 2.6L176 50l-2.6-7.4L166 40l7.4-2.6z" fill="rgba(255,255,255,.9)"/>
              <path d="M30 168 l2 5.6L38 176l-6 2.4L30 184l-2-5.6L22 176l6-2.4z" fill="rgba(120,214,206,.85)"/>
            </svg>
            <i class="pt-planet pt-planet--p1"></i>
            <i class="pt-planet pt-planet--p2"></i>
            <i class="pt-planet pt-planet--p3"></i>
            <i class="pt-planet pt-planet--p4"></i>
            <div class="pt-ring-center">
              <div class="pt-ring-num">{{ size }}<i>/{{ maxSize }}</i></div>
              <div class="pt-ring-label">队伍成员</div>
            </div>
          </div>

          <!-- 指标列 -->
          <ul class="pt-metrics">
            <li>
              <img class="pt-m-icon-img" src="@/assets/portal/metric-activity.png" alt="">
              <span class="pt-m-label">活跃度</span>
              <b class="pt-m-value">{{ fb.activity }}%</b>
            </li>
            <li>
              <img class="pt-m-icon-img" src="@/assets/portal/metric-coop.png" alt="">
              <span class="pt-m-label">协作度</span>
              <b class="pt-m-value">{{ fb.coop }}%</b>
            </li>
            <li>
              <img class="pt-m-icon-img" src="@/assets/portal/metric-task.png" alt="">
              <span class="pt-m-label">本周任务</span>
              <b class="pt-m-value">{{ fb.weekTasks }}</b>
            </li>
            <li>
              <img class="pt-m-icon-img" src="@/assets/portal/metric-online.png" alt="">
              <span class="pt-m-label">成员在线</span>
              <b class="pt-m-value">{{ onlineCount }} / {{ size }}</b>
            </li>
          </ul>
        </div>

        <div class="pt-hero-actions">
          <button class="pt-btn pt-btn--primary pt-btn--lg" @click="inviteVisible = true">
            邀请成员
            <i class="el-icon-arrow-right"></i>
          </button>
          <button class="pt-btn pt-btn--ghost pt-btn--lg" @click="go(routeRoot + '/settings')">
            <img class="pt-btn-gear" src="@/assets/portal/settings-gear.png" alt="">
            队伍设置
          </button>
        </div>
      </section>

      <!-- ===== 右上：本周增幅 + 申请待审 ===== -->
      <div class="pt-toprow">
        <section class="pt-card pt-buff">
          <i class="pt-edge-skew" aria-hidden="true"></i>
          <img class="pt-buff-crystal" src="@/assets/portal/buff-crystal.png" alt="">
          <header class="pt-card-head">
            <h3>本周增幅</h3>
            <span class="pt-info-dot">i</span>
          </header>
          <div class="pt-buff-num">{{ buffTotal }}</div>
          <ul class="pt-gain-list">
            <li v-for="(g, i) in buffRows" :key="i">
              <span class="pt-gain-label">{{ g.label }}</span>
              <b class="pt-gain-value">{{ g.value }}</b>
            </li>
            <li v-if="!buffRows.length" class="pt-gain-empty">暂无生效中的增幅</li>
          </ul>
        </section>

        <section class="pt-card pt-apply">
          <i class="pt-edge-skew" aria-hidden="true"></i>
          <header class="pt-card-head">
            <h3>申请待审</h3>
            <span class="pt-info-dot">?</span>
            <span class="pt-apply-right">
              <b>{{ applications.length }}</b>
              <i class="pt-mail"><i class="el-icon-message"></i></i>
            </span>
          </header>
          <div class="pt-apply-list">
            <div v-for="a in applications.slice(0, 2)" :key="a.applicant" class="pt-apply-item">
              <span class="pt-avatar pt-avatar--md" :style="avatarStyle(a.applicantName)">
                <img v-if="!a.__imgError && applySrc(a)" :src="applySrc(a)" @error="a.__imgError = true" alt="">
                <span v-else>{{ initial(a.applicantName) }}</span>
              </span>
              <div class="pt-apply-info" :title="a.createdAtText || ''">
                <div class="pt-apply-name">{{ a.applicantName }}</div>
                <div v-if="a.level" class="pt-apply-lv">Lv.{{ a.level }}</div>
                <div class="pt-apply-sub">{{ a.message || a.applyText || '申请加入队伍' }}</div>
              </div>
              <div class="pt-apply-ops">
                <button class="pt-mini-btn pt-mini-btn--ok" :disabled="a.__busy" @click="approve(a)">同意</button>
                <button class="pt-mini-btn pt-mini-btn--no" :disabled="a.__busy" @click="deny(a)">拒绝</button>
              </div>
            </div>
            <div v-if="!applications.length" class="pt-mini-empty">
              <i class="el-icon-circle-check"></i>
              暂无待审申请
            </div>
          </div>
        </section>
      </div>

      <!-- ===== 右下：在线成员 ===== -->
      <section class="pt-card pt-members">
        <i class="pt-edge-skew" aria-hidden="true"></i>
        <header class="pt-card-head pt-members-head">
          <h3>
            <i class="el-icon-user-solid pt-head-ico"></i>
            在线成员
            <i class="pt-live-dot"></i>
            <span class="pt-head-count">{{ onlineCount }} / {{ size }}</span>
          </h3>
          <a class="pt-view-all" @click="go(routeRoot + '/team')">查看全部<i class="el-icon-arrow-right"></i></a>
        </header>

        <div class="pt-member-list">
          <div v-for="m in filteredMembers.slice(0, 5)" :key="m.uuid || m.name" class="pt-member-row">
            <span class="pt-avatar pt-avatar--lg" :style="avatarStyle(m.name)">
              <img v-if="!m.__imgError && memberSrc(m)" :src="memberSrc(m)" @error="m.__imgError = true" alt="">
              <span v-else>{{ initial(m.name) }}</span>
            </span>
            <div class="pt-member-id">
              <div class="pt-member-name">{{ m.name }}</div>
              <div class="pt-member-tags">
                <span v-if="m.level" class="pt-member-lv">Lv.{{ m.level }}</span>
                <span class="pt-role-tag" :class="isLeader(m) ? 'is-leader' : ''">{{ m.roleDisplay || (isLeader(m) ? '队长' : '成员') }}</span>
              </div>
            </div>
            <div class="pt-member-status">
              <i class="pt-live-dot" :class="{ 'is-off': !m.online }"></i>{{ m.online ? '在线' : '离线' }}
            </div>
            <button class="pt-chat-btn" @click="privateChat(m)">私聊</button>
            <button class="pt-icon-btn" title="队伍语音" @click="go(routeRoot + '/voice')">
              <i class="el-icon-microphone"></i>
            </button>
            <el-dropdown trigger="click" placement="bottom-end" @command="c => onMemberCommand(c, m)">
              <button class="pt-icon-btn" title="更多">
                <i class="el-icon-more"></i>
              </button>
              <el-dropdown-menu slot="dropdown">
                <el-dropdown-item command="copyName" icon="el-icon-document-copy">复制玩家名</el-dropdown-item>
                <el-dropdown-item command="teamChat" icon="el-icon-chat-dot-round">复制队伍频道指令</el-dropdown-item>
              </el-dropdown-menu>
            </el-dropdown>
          </div>
          <div v-if="!filteredMembers.length" class="pt-mini-empty pt-members-empty">
            <i class="el-icon-search"></i>
            没有匹配「{{ keyword }}」的成员
          </div>
        </div>
      </section>
    </main>

    <!-- ============ 底部经验条 ============ -->
    <footer v-if="!blockState" class="pt-card pt-foot">
      <i class="pt-edge-skew" aria-hidden="true"></i>
      <div class="pt-foot-slogan">
        <svg class="pt-foot-moon" width="46" height="44" viewBox="0 0 46 44" fill="none" aria-hidden="true">
          <defs>
            <linearGradient id="ptMoonGrad" x1="10" y1="6" x2="34" y2="38" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stop-color="#65e2d1"/>
              <stop offset="100%" stop-color="#16b1a2"/>
            </linearGradient>
          </defs>
          <path d="M31.6 5.4A16.6 16.6 0 1 0 38.7 27.2 13.3 13.3 0 0 1 31.6 5.4z" fill="url(#ptMoonGrad)"/>
          <path d="M34.2 7.2l1.5 4.1 4.1 1.5-4.1 1.5-1.5 4.1-1.5-4.1-4.1-1.5 4.1-1.5z" fill="#7bdccb"/>
          <path d="M10.4 31.2l1.1 3 3 1.1-3 1.1-1.1 3-1.1-3-3-1.1 3-1.1z" fill="#62d2c3"/>
        </svg>
        星海同行 · 共赴新程
        <svg class="pt-spark" width="16" height="16" viewBox="0 0 16 16"><path d="M8 0l1.8 6.2L16 8l-6.2 1.8L8 16l-1.8-6.2L0 8l6.2-1.8z" fill="#7fc8e8"/></svg>
      </div>

      <div class="pt-foot-exp">
        <span class="pt-foot-label">队伍经验</span>
        <div class="pt-exp-track">
          <div class="pt-exp-fill" :style="{ width: fb.expPct + '%' }"></div>
          <i class="pt-exp-knob" :style="{ left: 'calc(' + fb.expPct + '% - 9px)' }"></i>
        </div>
        <b class="pt-exp-pct">{{ fb.expPct }}%</b>
      </div>

      <div class="pt-foot-reward">
        <img class="pt-reward-img" src="@/assets/portal/foot-gift.png" alt="">
        <div>
          <div class="pt-foot-label">下个奖励</div>
          <div class="pt-foot-strong">{{ fb.reward }}</div>
        </div>
      </div>

      <div class="pt-foot-activity">
        <div>
          <div class="pt-foot-label">队伍活跃度</div>
          <div class="pt-foot-strong pt-foot-strong--teal">{{ fb.activity }}%</div>
        </div>
        <svg class="pt-foot-chart" width="104" height="60" viewBox="0 0 104 60" fill="none" aria-hidden="true">
          <g fill="#43cbbb" opacity=".18">
            <rect x="8" y="42" width="7" height="11" rx="2"/>
            <rect x="19" y="38" width="7" height="15" rx="2"/>
            <rect x="30" y="40" width="7" height="13" rx="2"/>
            <rect x="41" y="30" width="7" height="23" rx="2"/>
            <rect x="52" y="33" width="7" height="20" rx="2"/>
            <rect x="63" y="25" width="7" height="28" rx="2"/>
            <rect x="74" y="19" width="7" height="34" rx="2"/>
            <rect x="85" y="12" width="7" height="41" rx="2"/>
          </g>
          <path d="M6 45 L18 38 L29 41 L42 28 L54 32 L68 20 L82 15 L94 7"
                stroke="#20bdae" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>
          <path d="M85.5 7.5 H94 V16" stroke="#20bdae" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>
        </svg>
      </div>
    </footer>

    <!-- ============ 邀请成员（网页无邀请端点，复制游戏指令作为真实桥接） ============ -->
    <el-dialog
      title="邀请成员"
      :visible.sync="inviteVisible"
      width="420px"
      custom-class="pt-invite-dialog"
      append-to-body
    >
      <div class="pt-invite-tip">输入玩家名，复制邀请指令后到游戏内发送。</div>
      <el-input v-model="inviteName" placeholder="例如：cocosoys" maxlength="32" @keyup.enter.native="copyInvite"></el-input>
      <div slot="footer">
        <el-button @click="inviteVisible = false">取消</el-button>
        <el-button type="primary" @click="copyInvite">复制 /team invite 指令</el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script>
import api from '@/api/soyslinkteam'
import { mapGetters } from 'vuex'
import { routeRoot } from '@/router'
import bgImage from '@/assets/portal/bg-glass.jpg'
import bgEdgeLeft from '@/assets/portal/bg-edge-left.jpg'
import bgEdgeRight from '@/assets/portal/bg-edge-right.jpg'
import brandFullImage from '@/assets/portal/exact-brand-full.png'
import brandLogoImage from '@/assets/portal/exact-brand.png'
// ?demo=1 设计走查专用头像（从设计稿裁切）；真实模式使用 Crafatar / 首字回退。
import faceFeng from '@/assets/portal/demo/feng.jpg'
import faceYeling from '@/assets/portal/demo/yeling.jpg'
import faceXingchen from '@/assets/portal/demo/xingchen.jpg'
import faceMFeng from '@/assets/portal/demo/m-feng.jpg'
import faceMYeling from '@/assets/portal/demo/m-yeling.jpg'
import faceMXingchen from '@/assets/portal/demo/m-xingchen.jpg'
import faceRurumi from '@/assets/portal/demo/rurumi.jpg'
import faceRuannuan from '@/assets/portal/demo/ruannuan.jpg'

// 设计稿中存在、但后端当前没有对应字段的游戏化指标（经验/任务/协作度等）。
// 先以设计稿数值做视觉占位；后端补齐字段后，只需在 applyDetail() 中覆盖这些键。
const DESIGN_FALLBACK = {
  activity: 86,
  coop: 92,
  weekTasks: '12 / 15',
  expPct: 72,
  reward: '3 天后'
}

// ?demo=1 时使用的设计走查样例（与设计稿文案一致），不连接后端。
const DEMO_TEAM = {
  id: 'demo',
  name: '星轨远征',
  leaderName: '风见',
  size: 12,
  maxSize: 20,
  onlineCount: 10,
  createdAtText: '3 天前',
  notice: '跨越星辰，赴向更远的未来'
}
const DEMO_USER = { name: '风见', level: 60, avatar: faceFeng }
const DEMO_MEMBERS = [
  { uuid: '', name: '风见', level: 60, role: 'LEADER', roleDisplay: '队长', online: true, face: faceMFeng },
  { uuid: '', name: '夜翎', level: 58, role: 'MEMBER', roleDisplay: '成员', online: true, face: faceMYeling },
  { uuid: '', name: '星尘', level: 45, role: 'MEMBER', roleDisplay: '成员', online: true, face: faceMXingchen },
  { uuid: '', name: 'Rurumi', level: 50, role: 'MEMBER', roleDisplay: '成员', online: true, face: faceRurumi },
  { uuid: '', name: '软软', level: 42, role: 'MEMBER', roleDisplay: '成员', online: true, face: faceRuannuan }
]
const DEMO_APPS = [
  { applicant: 'demo-1', applicantName: '夜翎', level: 58, applyText: '申请加入队伍', face: faceYeling, message: '' },
  { applicant: 'demo-2', applicantName: '星尘', level: 45, applyText: '申请加入队伍', face: faceXingchen, message: '' }
]

export default {
  name: 'PortalMyTeam',
  data() {
    return {
      routeRoot,
      bgImage,
      bgEdgeLeft,
      bgEdgeRight,
      brandFullImage,
      brandLogoImage,
      tabs: [
        { key: 'overview', label: '概览', to: routeRoot + '/overview' },
        { key: 'my', label: '我的队伍', to: routeRoot + '/portal/my-team' },
        { key: 'buff', label: '队伍增幅', to: routeRoot + '/buff' },
        { key: 'application', label: '申请', to: routeRoot + '/application' },
        { key: 'settings', label: '设置', to: routeRoot + '/settings' }
      ],
      loading: false,
      denied: false,
      noTeam: false,
      loadError: '',
      teamId: '',
      team: {},
      members: [],
      applications: [],
      buffs: [],
      keyword: '',
      inviteVisible: false,
      inviteName: '',
      fb: { ...DESIGN_FALLBACK },
      demo: false,
      demoUser: null,
      // 背景星点 / 星芒（位置按 2047×1152 原稿百分比估算，纯装饰）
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
    ...mapGetters(['nickName', 'name', 'avatar', 'roles']),
    blockState() {
      if (this.denied) return 'denied'
      if (this.noTeam) return 'empty'
      if (this.loadError) return 'error'
      return ''
    },
    userInitial() {
      return this.initial(this.displayUserName || 'P')
    },
    displayUserName() {
      if (this.demoUser) return this.demoUser.name
      return this.nickName || this.name || '玩家'
    },
    userLevel() {
      return this.demoUser ? this.demoUser.level : ''
    },
    userAvatar() {
      if (this.demoUser) return this.demoUser.avatar
      return this.avatar || ''
    },
    roleText() {
      const r = this.roles && this.roles.length ? this.roles[0] : 'ERP 账号'
      return String(r).replace(/^ROLE_/, '')
    },
    size() {
      return this.team.size || this.members.length || 0
    },
    maxSize() {
      return this.team.maxSize || 20
    },
    onlineCount() {
      if (typeof this.team.onlineCount === 'number') return this.team.onlineCount
      return this.members.filter(m => m.online).length
    },
    createdText() {
      return this.team.createdAtText || '—'
    },
    ringDash() {
      const c = 2 * Math.PI * 82
      const pct = Math.max(0.04, Math.min(1, this.size / this.maxSize))
      return `${(c * pct).toFixed(1)} ${c.toFixed(1)}`
    },
    filteredMembers() {
      const kw = this.keyword.trim().toLowerCase()
      const list = this.members.slice().sort((a, b) => {
        if (!!b.online !== !!a.online) return a.online ? -1 : 1
        return 0
      })
      if (!kw) return list
      return list.filter(m => (m.name || '').toLowerCase().includes(kw))
    },
    buffTotal() {
      return this.demo ? 6 : this.buffs.length
    },
    buffRows() {
      if (this.demo) {
        return [
          { label: '完成周常任务', value: '+2' },
          { label: '参与组队战斗', value: '+3' },
          { label: '新人加入', value: '+1' }
        ]
      }
      return this.buffs.slice(0, 3).map(b => ({
        label: (b.displayName || b.effectKey || b.kindDisplay || '增幅') +
          (b.levelDisplay ? ' ' + b.levelDisplay : ''),
        value: b.remainingText || (b.amplifier != null ? 'Lv.' + (b.amplifier + 1) : '')
      }))
    }
  },
  created() {
    if (this.$route.query.demo === '1') {
      this.applyDemo()
    } else {
      this.loadAll()
    }
  },
  methods: {
    /* ---------------- 数据加载 ---------------- */
    loadAll() {
      this.loading = true
      this.denied = false
      this.noTeam = false
      this.loadError = ''
      api.get('/team/list', { params: { pageNum: 1, pageSize: 100 } })
        .then(res => {
          const rows = res.rows || []
          if (!rows.length) {
            this.noTeam = true
            return null
          }
          const id = this.$route.query.id || rows[0].id
          this.teamId = id
          // 三个接口同为 soyslinkteam.admin 权限；列表通过后并行拉取。
          return Promise.all([
            api.get('/team/' + id),
            api.get('/application/list', { params: { teamId: id } }),
            api.get('/buff/list', { params: { teamId: id } }).catch(() => ({ data: [] }))
          ]).then(([detail, apps, buffs]) => {
            const d = detail.data || {}
            this.team = d
            this.members = d.members || []
            this.applications = apps.data || []
            this.buffs = buffs.data || d.buffs || []
          })
        })
        .catch(err => {
          const msg = (err && err.message) || ''
          if (msg.indexOf('403') >= 0 || msg.indexOf('权限') >= 0) this.denied = true
          else this.loadError = msg
        })
        .finally(() => { this.loading = false })
    },
    reloadApplications() {
      if (!this.teamId) return
      api.get('/application/list', { params: { teamId: this.teamId } }).then(r => {
        this.applications = r.data || []
      })
      api.get('/team/' + this.teamId).then(r => {
        const d = r.data || {}
        this.team = d
        this.members = d.members || []
      })
    },
    applyDemo() {
      this.demo = true
      this.demoUser = { ...DEMO_USER }
      this.team = { ...DEMO_TEAM }
      this.members = DEMO_MEMBERS.map(m => ({ ...m }))
      this.applications = DEMO_APPS.map(a => ({ ...a }))
      this.buffs = []
    },

    /* ---------------- 申请审批 ---------------- */
    approve(a) {
      if (this.demo) {
        this.applications = this.applications.filter(x => x.applicant !== a.applicant)
        this.$message.success('已同意（演示数据）')
        return
      }
      this.$set(a, '__busy', true)
      api.post('/application/approve', {
        teamId: this.teamId, playerId: a.applicant, playerName: a.applicantName
      }).then(() => {
        this.$message.success('已批准 ' + a.applicantName)
        this.reloadApplications()
      }).finally(() => { a.__busy = false })
    },
    deny(a) {
      if (this.demo) {
        this.applications = this.applications.filter(x => x.applicant !== a.applicant)
        this.$message.success('已拒绝（演示数据）')
        return
      }
      this.$set(a, '__busy', true)
      api.post('/application/deny', {
        teamId: this.teamId, playerId: a.applicant, reason: '网页端拒绝'
      }).then(() => {
        this.$message.success('已拒绝 ' + a.applicantName)
        this.reloadApplications()
      }).finally(() => { a.__busy = false })
    },

    /* ---------------- 成员交互（无 Web 私聊端点，复制游戏指令） ---------------- */
    privateChat(m) {
      this.copyText('/msg ' + m.name, '已复制私聊指令，进入游戏粘贴发送：/msg ' + m.name)
    },
    onMemberCommand(cmd, m) {
      if (cmd === 'copyName') this.copyText(m.name, '已复制玩家名：' + m.name)
      if (cmd === 'teamChat') this.copyText('/team chat ', '已复制队伍频道指令')
    },
    copyInvite() {
      const name = (this.inviteName || '').trim()
      if (!name) {
        this.$message.warning('请输入玩家名')
        return
      }
      this.copyText('/team invite ' + name, '已复制邀请指令，进入游戏粘贴发送')
      this.inviteVisible = false
      this.inviteName = ''
    },
    copyText(text, okMsg) {
      const done = () => this.$message.success(okMsg || ('已复制：' + text))
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(text).then(done).catch(() => this.fallbackCopy(text, done))
      } else {
        this.fallbackCopy(text, done)
      }
    },
    fallbackCopy(text, done) {
      const ta = document.createElement('textarea')
      ta.value = text
      ta.style.position = 'fixed'
      ta.style.opacity = '0'
      document.body.appendChild(ta)
      ta.select()
      try { document.execCommand('copy'); done() } catch (e) { this.$message.warning('复制失败，请手动记录：' + text) }
      document.body.removeChild(ta)
    },

    /* ---------------- 导航 / 用户 ---------------- */
    go(path) {
      if (this.$route.fullPath !== path) this.$router.push(path).catch(() => {})
    },
    onUserCommand(cmd) {
      if (cmd === 'settings') this.go(routeRoot + '/settings')
      if (cmd === 'team') this.go(routeRoot + '/team')
      if (cmd === 'logout') {
        this.$confirm('确定注销并退出系统吗？', '提示', {
          confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
        }).then(() => this.$store.dispatch('LogOut').then(() => location.reload())).catch(() => {})
      }
    },

    /* ---------------- 展示工具 ---------------- */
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
    memberSrc(m) {
      if (m && m.face) return m.face
      return this.headUrl(m && m.uuid)
    },
    applySrc(a) {
      if (a && a.face) return a.face
      return this.headUrl(a && a.applicant)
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

<style lang="scss">
.pt-invite-dialog { border-radius: 18px; overflow: hidden; }
.pt-invite-dialog .el-dialog__header { background: linear-gradient(135deg, rgba(64,220,200,.12), rgba(111,182,242,.12)); }
.pt-invite-tip { font-size: 13px; color: #7488a0; margin-bottom: 12px; }
</style>
