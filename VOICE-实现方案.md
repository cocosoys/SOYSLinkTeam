# 队伍内语音功能 — 实现方案（待确认后执行）

> 基于 `VOICE-需求分析.md`，决策已确认：**仅网页端 / 插件自建 WS 中继 / relay 透明转发 / 浏览器 Opus-WASM**。
> 本文给出可直接落地的类级方案。**尚未编写任何实现代码**，待你确认后进入编码。

---

## 0. 已确认决策（来自需求分析问答）

| 维度 | 决策 |
|---|---|
| 参与者范围 | 仅网页端队伍成员互听（游戏内送达列为未来方向） |
| 传输架构 | 插件在独立端口自建 WebSocket 中继 |
| 服务端处理模式 | relay/SFU 透明转发（服务器不解码音频，只鉴权+路由） |
| 音频编码 | 浏览器端 WASM Opus（20ms 帧，24–40 kbps） |

---

## 1. 总体架构与数据流

```
浏览器A (wujie SPA / voice.html)          浏览器B
  getUserMedia → Web Audio(PCM)            
  → WASM Opus 编码 → WS 二进制帧 ─┐        │
                                  ▼        ▼
                    SOYSLinkTeam.VoiceRelayServer :25566
                      ├─ 握手校验 ticket(HMAC)
                      ├─ VoiceRoom(teamUUID)
                      └─ relay 转发 Opus 帧(带 sender 信封) ──► 浏览器B 收帧
                                                            → WASM Opus 解码 → Web Audio → 扬声器
   控制面(HTTP): /api/plugins/soyslinkteam/voice/*  (入会/离会/状态/静音, 复用现有 SOYSHTTPOverMC API)
```

**鉴权时序**
1. 前端 `POST /voice/join`（网关已注入当前登录玩家）。服务器：`TeamManager.getLoadedPlayerTeam(uuid)` 校验队伍归属 → 校验 `soyslinkteam.voice.use` 权限 → 取/建 `VoiceRoom(teamId)` → 签发 `VoiceTicket`（HMAC：`teamId+playerUuid+exp+roomSession`，TTL≈5min）→ 返回 `{ wsUrl, ticket, roomId, members[] }`。
2. 前端 `new WebSocket(wsUrl + "?ticket=...")`。中继 `onOpen` 校验 ticket：HMAC 通过且 `teamId` 匹配 → 注册 `VoiceSession` 入 `VoiceRoom`；否则关闭。
3. 音频帧：客户端发**二进制** Opus 帧，信封 `{ senderUuid(16B) + opusBytes }`；relay 模式服务器**不解码**，按 `VoiceRoom` 成员表转发给其他成员。mute/deafen 由服务端在转发前过滤。
4. 离开：`WS 关闭` 或 `POST /voice/leave`；`PlayerQuitEvent` 自动移除。

---

## 2. 服务端模块（包 `soys.soyslinkteam.voice`）

| 类 | 职责 | 关键方法 |
|---|---|---|
| `VoiceRelayServer` | 封装 `org.java-websocket.WebSocketServer`，监听可配端口；`start()/stop()`；`onOpen/onMessage(二进制)/onClose/onError`；握手校验 ticket | `start(int port)`, `broadcast(teamId, from, bytes)` |
| `VoiceRoom` | 以 `teamUUID` 为 key 的成员表；relay 转发矩阵；mute/deafen 感知 | `add(session)`, `remove(uuid)`, `relay(from, envelope)`, `isMuted(uuid)` |
| `VoiceSession` | 包装一条 WS 连接 + `playerUuid` + `teamId` | `send(bytes)`, `close()` |
| `VoiceSessionManager` | 持有 `Map<teamUUID, VoiceRoom>`；与 `TeamManager` 联动（首加入建房、空房销毁）；离线移除 | `join(uuid,teamId,ws)`, `leave(uuid)`, `removePlayer(uuid)` |
| `VoiceTicket` | HMAC 签发/校验；启动时生成随机 `secret`（存内存，重启失效） | `issue(teamId,uuid)`, `verify(token)->payload` |
| `VoiceController` | HTTP 控制面（spring），位于 `soys.soyslinkteam.spring.controller` | `join/leave/status/mute/deafen` |

**生命周期接线**
- `SOYSLinkTeam.onEnable`：若 `config.voice.enabled`，在异步线程 `voiceRelayServer.start(config.voice.port)`（Java-WebSocket 自阻塞，须独立线程/任务，勿占 Bukkit 主线程）。
- `SOYSLinkTeam.onDisable` / `WebIntegration.shutdown`：停止中继、清空房间。
- `PlayerListener`（既有）：新增 `PlayerQuitEvent` → `voiceSessionManager.removePlayer(uuid)`（跨线程安全：房间表为 `ConcurrentHashMap`）。
- 凡从 WS 线程回调需触碰 Bukkit API（`Bukkit.getPlayer` 读安全；写如广播消息用 `Bukkit.getScheduler().runTask`）时显式切主线程。

---

## 3. 控制面 HTTP 端点（`VoiceController`）

类级注解 `@ApiPermission("soyslinkteam.voice.use")` —— 网关自动拦截无权限者（与现有 `TeamUserApi` 同机制）。

| Method | Path | 入参 | 返回 |
|---|---|---|---|
| POST | `/voice/join` | 网关注入当前玩家 | `{ wsUrl, ticket, roomId, members:[uuid,name,muted,deafened,speaking] }` |
| POST | `/voice/leave` | — | `{ ok }` |
| GET | `/voice/status` | — | 房间成员 + 发言标志 |
| POST | `/voice/mute` | `{ muted:bool }` | 更新 `TeamMember.voiceMuted` 并即时生效转发过滤 |
| POST | `/voice/deafen` | `{ deafened:bool }` | 更新 `TeamMember.voiceDeafened` |

> `wsUrl` 取值优先级：`config.voice.public-url`（公网/反代）→ 否则由 `window.SOYS_CONTEXT` 同 host + `config.voice.port` 推断（`ws://` 或 `wss://`）。

---

## 4. 前端交付形态（关键务实决策）

**现状**：仓库仅有 `src/main/resources/dist/`（Vue 构建产物），**无 Vue 源码目录** → 无法直接往 SPA 加路由。
**方案**：交付**自包含页面 `src/main/resources/web/voice.html`**（vanilla JS + Web Audio + WASM Opus），由插件 `registerPages` 挂载，可在 MCERP 门户以 `componentFullURL` 嵌入。全部在仓库内、Maven 可构建，后续可平移进 Vue 源码。

**`voice.html` 行为**
- 从 `window.SOYS_CONTEXT` 取 host/port/scheme；调 `/voice/join` 拿 `ticket`+`wsUrl`。
- `navigator.mediaDevices.getUserMedia({audio:true})` → `AudioContext` + `AudioWorklet`（退化 `ScriptProcessor`）取 PCM(48k,mono)。
- 编码：`ogg-opus-encoder`（WASM）PCM→Opus，20ms 帧；下行 `ogg-opus-decoder` Opus→PCM → `AudioContext.destination`。
- `new WebSocket(wsUrl+"?ticket=...")`；发 `{senderUuid+opus}` 二进制；收帧剥离信封 → 解码 → 按 sender 路由到对应用户音量节点。
- UI：成员列表 + 发言高亮（基于 VAD 或发送端标记）+ 麦克风/静音/ deafen 按钮 + 音量条；断线自动重连（ticket 过期则重新 `/voice/join`）。

**挂载**：`TeamExpansion` 覆写 `registerPages()`（保留 `resourceRoot="dist"` 原有 SPA），额外
`registerProxyPage(owner, "/web/plugins/soyslinkteam/voice", readResource("web/voice.html"), "text/html; charset=utf-8")`；并在 `menus()` 增 `menu("voice","队伍语音","voice").componentFullURL("/web/plugins/soyslinkteam/voice")`。
> `readResource` 用 `owner.getResourceAsStream("/web/voice.html")` 读取 jar 内资源（新增小工具方法）。

---

## 5. 集成点（复用既有，不伤既有逻辑）

- `TeamMember`：新增 `voiceMuted` / `voiceDeafened` 持久化布尔（仿 `chatChannel`）；YAML/SQL/SQLite/MySQL 四端持久化补列。
- `TeamSettings`：可选 `voiceEnabled`（默认 true）、`voiceDefaultMuted`。
- `TeamAction`：可选增 `VOICE_JOIN` 纳入角色映射（v1 也可仅用单一 Bukkit 节点 `soyslinkteam.voice.use`，先不扩枚举以降低改动面）。
- `ConfigManager`：新增 `voice.*` getter（`isVoiceEnabled/getVoicePort/getVoiceBindHost/getVoicePublicUrl/getVoiceMode/getVoiceBitrateKbps/getVoiceMaxMembers` 等）。
- `config.yml`（resources 默认）：新增 `voice:` 段（见需求分析 §6）。
- `plugin.yml`：无需改（WS 端口与插件无关）。

---

## 6. 依赖（pom.xml）

新增 `org.java-websocket:Java-WebSocket:1.5.7`（Java 8 兼容），**compile 作用域并 shade 进最终 jar**（复用现有 maven-shade-plugin），使插件自包含、避免与 SOYSHTTPOverMC 内部 Netty 冲突。
> 注：明确**不直接依赖** SOYSHTTPOverMC 携带的 Netty（内部、非公开 API）。

---

## 7. 分阶段任务与验证

- **Phase 1 — 基座**：pom 加依赖 + shade；`ConfigManager` voice getter；`VoiceTicket`；`VoiceRelayServer` 骨架（start/stop，无 ticket 直接拒）。
- **Phase 2 — 房间+控制**：`VoiceRoom/VoiceSession/VoiceSessionManager`；`VoiceController`(join/leave/status/mute/deafen)；`TeamManager` 联动；`PlayerListener` 离线移除；`TeamMember` 语音字段 + 四端持久化。
- **Phase 3 — 前端**：`web/voice.html`（采集/Opus WASM/WS/UI）；`TeamExpansion` 页面+菜单挂载。
- **Phase 4 — 构建+实机**：`mvn.cmd -o -B -DskipTests package`（JAVA_HOME=JDK8）；部署本地测试服；两浏览器同队验证。

**servertest 实机验证清单**
1. 同队两账号都打开语音页、授权麦克风后能互听；
2. 静音后对方收不到该成员音频；
3. 离开/关闭页面后房间移除该成员；
4. 成员离线（退出游戏）自动移除；
5. 非队员调用 `/voice/join` 被拒；
6. 无 `soyslinkteam.voice.use` 权限被网关 403；
7. WS 端口可达，`ticket` 错误/过期连接被拒。

---

## 8. 风险与遗留

- **线程模型**：Java-WebSocket 自阻塞 → 必须独立线程；与 Bukkit 交互切主线程。
- **Opus WASM**：`ogg-opus-encoder/decoder` 体积小、性能足够小队；需实测首帧延迟。
- **端口/防火墙**：WS 端口需放行；公网必须 `wss`（插件 TLS 或反代终止）。
- **游戏内送达**：明确不在 v1（需客户端 mod/资源包语音，未来方向）。
- **前端源归属**：v1 用自包含 `voice.html`；若后续并入 Vue 源码仓库需重新落地（方案已预留 `componentFullURL` 嵌入位）。
