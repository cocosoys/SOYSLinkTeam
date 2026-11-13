# 队伍内语音功能 — 需求分析（v0 分析版，尚未实现）

> 状态：**仅需求分析**，未编写任何实现代码。待下方「待确认决策」由你拍板后，再进入方案设计 / 编码。
> 结论前置：现有 SOYSHTTPOverMC 只暴露 HTTP API，**没有供插件使用的 WebSocket / SSE / 流通道**，
> 因此语音音频必须走一条**插件自建的独立实时通道**，HTTP 层只承担「控制面」（入会 / 鉴权 / 拿地址）。

---

## 1. 功能定义与边界

**目标**：玩家在队伍前端页面（`/web/plugins/soyslinkteam/` 的 wujie 子应用）点击「加入语音」，
浏览器采集麦克风 → 数据上传服务器 → 服务器完成处理（鉴权、路由、转发 / 混音）→ 同队其他成员实时听到。

**必须先澄清的边界**：
- 本功能天然是**网页端 ↔ 网页端**的语音。游戏内玩家（Bukkit `Player`）没有浏览器、也没有从 Web 服务器接收音频的音频输出通道，
  若要「游戏内玩家也能听到」，需要客户端 mod / 资源包语音系统（如 Plasmo Voice 类方案），**超出本功能范围**。
- 建议 v1 范围 = **仅网页端队伍成员互听**，游戏内送达列为未来方向（见 §9）。

---

## 2. 现状核对（基于代码事实）

### 2.1 前端（已就绪，可直接挂载语音模块）
- wujie 子应用构建产物位于 `src/main/resources/dist/`，由 `TeamExpansion.resourceRoot()="dist"` 托管于 `/web/plugins/soyslinkteam/`。
- 前端通过 `window.SOYS_CONTEXT` 契约拿运行环境：`{ scheme, host, port, apiPrefix:"/api", pluginsPrefix:"/plugins", apiFullPrefix, pageFullPrefix, ... }`。
  （见 `dist/__SOYS_CONTEXT__.js`）→ **拼 WebSocket 地址只需 `{scheme}://{host}:{voicePort}` 或走反代 path**，无需硬编码。
- **现状：前端无任何语音 / 音频 / WebSocket 代码**（已 grep 确认：`getUserMedia / WebSocket / AudioContext / MediaRecorder` 全空）。纯绿地。

### 2.2 后端团队模型（可复用，无需改动既有逻辑）
- `TeamManager.getLoadedPlayerTeam(UUID)` / `getPlayerTeamAsync(UUID, cb)`：按玩家查所属队伍 → 语音房间归属。
- `Team.getMembers()`、`TeamMember.getUuid()`、`TeamMember.isOnline()` / `getPlayer()`：房间成员枚举与在线判定。
- `TeamMember` 已有 `chatChannel` 持久化布尔字段（`Team.java:20`）→ 可照例加 `voiceChannel / mute / deafen`。
- `TeamSettings`（`TeamSettings.java`）：可变设置桶，注释明确「便于后续扩展新设置」→ 可加语音开关 / 默认静音。
- `TeamAction` 枚举（`TeamAction.java`）：登记可权限化动作，新增即自动纳入 `config.yml` 角色映射与所有 `PermissionProvider` → 可加 `VOICE_JOIN / VOICE_MUTE` 等。

### 2.3 SOYSHTTPOverMC 1.4.1 传输能力（**核心约束**）
- 扫描 `soyshttpovermc-core-1.4.1.jar`（1838 类）：HTTP 层底层是 **Netty**
  （`web/http/handler/netty/NettyEventLoopRequestHandler`、`web/http/sniffer/AbstractNettyHttpSniffer`、`SocketSniffer`），
  但这些**全部是框架内部类**，插件只通过 `SoysHttpOverMcApi` 的 7 个能力组（ApiRegistration / WebPage / AuthCredential / ApiToolkit / HttpClient / Extension / DataRegistration）交互。
- **没有任何插件可用的 WebSocket / SSE / 分块流 / 推送端点**。`RpcChannel / BlockingRpcChannel` 是 protobuf 内部类；`JwtCodec` 是网关鉴权；`SnifferChannelState` 是内部状态。
- **结论**：实时音频流**不能**走现有 HTTP API。必须插件自建独立通道（见 §3）。

---

## 3. 架构方案（传输层是核心决策）

```
┌──────────────┐  控制面(HTTP)   ┌──────────────────────────────┐
│ 浏览器前端    │ ──/voice/*────► │ SOYSLinkTeam HTTP 端点        │
│ (wujie SPA)  │                 │  · 校验队伍归属 / 权限        │
│              │ ◄── ticket+地址─ │  · 签发短期 ticket            │
└──────┬───────┘                 │  · 返回 WS 中继地址           │
       │ 数据面(WebSocket/Opus)  └──────────────────────────────┘
       │                                                         
       ▼  Opus帧                                   
┌──────────────────────────────────────────────────────────────┐
│  SOYSLinkTeam 语音中继 (独立端口, 如 25566)                     │
│   VoiceRelayServer → VoiceRoom(按 teamUUID) → 转发/混音矩阵    │
│   处理: 鉴权(ticket) · 队伍隔离 · 静音/ deafen · 带宽/人数上限  │
└──────────────────────────────────────────────────────────────┘
       ▲  Opus帧(转发给同队其他成员)       
       │                                                         
┌──────┴───────┐                                                
│ 其他成员浏览器│  Opus解码 → Web Audio → 扬声器                
└──────────────┘                                                
```

### 方案 A — 插件自建 WebSocket 中继（**推荐**）
- **控制面**：复用现有 SOYSHTTPOverMC HTTP API，新增 `/api/plugins/soyslinkteam/voice/*`
  （start / join / leave / status），负责队伍归属校验、权限校验、签发短期 `ticket`、返回 WS 地址。
- **数据面**：SOYSLinkTeam 内起一个**独立端口**的 WebSocket 服务（默认建议 `25566`，可配）。
  浏览器 `getUserMedia` → Web Audio 取 PCM → **WASM Opus 编码** → WS 发送；
  下行 Opus → WASM 解码 → Web Audio 播放。
- **服务端「处理」** = 鉴权 + 路由转发 + 可加 VAD/静音同步 +（可选）MCU 混音。
  在 **relay 模式**下服务器对 Opus 字节**透明转发**，完全不需要理解 codec，最稳。

### 方案 B — WebRTC P2P mesh
- 仅用 HTTP 做信令 + 鉴权 + 队伍关系图；音频浏览器间直连。
- 缺点：服务器几乎不碰音频，**不满足「服务器完成处理」**；NAT 下需 STUN/TURN；
  队伍人数多（>4）时上行带宽爆炸；同样无法送达游戏内玩家。不推荐。

### 方案 C — 升级 SOYSHTTPOverMC 增加 WS 端点
- 需改宿主框架、跨项目、影响面大。**不纳入 v1**。

> **推荐 A（relay/SFU 模式）**：最贴合「服务器完成处理」，延迟可控，与现有团队模型 / 权限 / 前端契约天然契合，范围自包含。

---

## 4. 服务端模块设计（仅规划，未实现）

| 类 / 组件 | 职责 |
|---|---|
| `voice.VoiceRelayServer` | 独立端口 WS 服务（建议 `org.java-websocket` 或自带 Netty 子模块）；handshake 校验 `ticket`；帧路由 |
| `voice.VoiceRoom` | 每支队伍一个房间（key = team UUID）；维护成员会话、转发矩阵、静音状态 |
| `voice.VoiceSessionManager` | 与 `TeamManager` 联动：入会先 `getPlayerTeamAsync` 校验队伍归属；房间生命周期；离线自动退出 |
| `voice.VoiceTicket` | HTTP 控制面签发 HMAC/JWT 短期票据，relay 校验（防冒名 / 防越队） |
| 集成点 | `TeamMember` 加 `voiceChannel/mute/deafen`；`TeamSettings` 加语音开关；`TeamAction` 加 `VOICE_JOIN/VOICE_MUTE`；`PlayerListener` 离线自动踢出房间 |

**依赖评估**：建议新增一个独立的轻量 WS 库（如 `org.java-websocket:Java-WebSocket`，~100KB，`provided`/shade），
**不要直接依赖** SOYSHTTPOverMC 内部携带的 Netty（版本耦合、非公开 API）。

---

## 5. 前端模块设计（wujie 子应用内新增）

- **新增路由 `/voice`**（或嵌入现有「队伍」页）：成员列表 + 发言指示（VAD）+ 麦克风 / 静音 /  deafen 按钮 + 音量条。
- **采集**：`navigator.mediaDevices.getUserMedia({audio:true})` → `AudioContext` + `AudioWorklet`（或 `ScriptProcessor`）取 PCM。
- **编码**：WASM Opus（如 `ogg-opus-encoder` / `opus-recorder`），20ms 帧，24–40 kbps。
- **传输**：`new WebSocket(wsUrl)` 发 Opus 帧；收帧 → Opus 解码 → `AudioContext.destination` 播放。
- **控制**：调用 `/api/plugins/soyslinkteam/voice/*` 取得 `ticket`+`wsUrl`、加入 / 离开、同步静音状态。
- **复用契约**：从 `window.SOYS_CONTEXT` 取 `host/port/scheme` 拼 WS 地址（LAN 用 `ws://`，公网用 `wss://`）。

---

## 6. 配置（config.yml 新增 `voice` 段，仅规划）

```yaml
voice:
  enabled: true
  port: 25566                 # 中继监听端口（独立于 HTTP 端口）
  bind-host: "0.0.0.0"
  public-url: ""              # 公网/反代场景填 wss://host:port，留空则前端用 SOYS_CONTEXT 推断
  codec: opus                 # v1 仅 opus
  frame-ms: 20
  bitrate-kbps: 32
  mode: relay                 # relay(SFU 透明转发) | mcu(服务端混音)
  max-members: 16
  require-permission: "soyslinkteam.voice.use"
  tls:                       # 可选，公网 wss 用
    enabled: false
    cert: ""
    key: ""
```

---

## 7. 权限与安全

- **控制面**：队伍归属校验（`TeamManager`）+ 权限节点 `soyslinkteam.voice.use`。
- **数据面**：`ticket` 防冒名；校验 `ticket.teamId == 请求者队伍`；房间隔离；每房间带宽 / 人数上限；客户端不得声明他人身份。
- **传输安全**：LAN / 单机服用 `ws://` 即可；公网必须 `wss://`（插件自带 TLS 或反向代理终止 WS 升级）。
- **合规**：语音内容默认**不落盘**（除非明确做录制，列为未来功能）。

---

## 8. 待确认决策（决定后续方案走向）

见附带的提问卡片。要点：
1. **参与者范围**：仅网页端（推荐）/ 还是也要送达游戏内玩家（需 mod，未来）。
2. **传输架构**：插件自建 WS 中继（推荐）/ WebRTC mesh。
3. **v1 处理模式**：relay 透明转发（推荐）/ MCU 服务端混音。
4. **音频编码**：浏览器 Opus-WASM（推荐）/ 原始 PCM。

---

## 9. 风险与遗留

- 新增 WS 依赖，须规避与 SOYSHTTPOverMC 内部 Netty 的冲突（用独立库）。
- MCU 混音 CPU 开销显著；relay 模式 CPU 极低 → v1 选 relay。
- 浏览器 Opus WASM 的体积与性能需实测（小队规模无压力）。
- **游戏内玩家收听**需要客户端 mod / 资源包语音系统（如 Plasmo Voice 协议对接），明确不在本功能 v1 范围，列为未来方向。
- 公网部署的 `wss` / 反代（Nginx `Upgrade` 头）需另行规划，v1 以 LAN / 单机服为主场景。
