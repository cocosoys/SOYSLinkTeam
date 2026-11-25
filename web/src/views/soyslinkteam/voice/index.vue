<template>
  <div class="voice-page">
    <el-card class="sl-card" shadow="never">
      <div slot="header" class="vp-header">
        <span class="vp-title">队伍语音</span>
        <span class="vp-team" v-if="teamName">· {{ teamName }}</span>
        <span class="vp-state" :class="'vp-state--' + status">{{ stateText }}</span>
      </div>

      <el-alert
        v-if="errorMsg"
        type="error"
        :closable="false"
        :title="errorMsg"
        show-icon
        class="vp-alert"
      />

      <div v-if="!joined" class="vp-join">
        <el-button type="primary" :loading="connecting" @click="join">加入语音</el-button>
        <span class="vp-hint">需要麦克风权限，请在 HTTPS 或 localhost 下使用。</span>
      </div>

      <div v-else class="vp-room">
        <div class="vp-controls">
          <el-button :type="selfMuted ? 'danger' : 'default'" @click="toggleMute">
            {{ selfMuted ? '取消静音' : '静音' }}
          </el-button>
          <el-button :type="selfDeafened ? 'warning' : 'default'" @click="toggleDeafen">
            {{ selfDeafened ? '取消聋听' : '聋听' }}
          </el-button>
          <el-button @click="leave">离开语音</el-button>
          <span class="vp-codec">编解码：{{ useOpus ? 'Opus (WASM)' : 'PCM (回退)' }}</span>
        </div>

        <el-divider>房间成员 ({{ members.length }})</el-divider>
        <div class="vp-members">
          <div
            v-for="m in members"
            :key="m.uuid"
            class="vp-member"
            :class="{ 'vp-member--speaking': isSpeaking(m.uuid) }"
          >
            <span class="vp-avatar">{{ (m.name || '?').slice(0, 1) }}</span>
            <span class="vp-name">
              {{ m.name }}<template v-if="m.uuid === selfUuid"> (我)</template>
            </span>
            <span class="vp-badges">
              <el-tag v-if="m.muted" size="mini" type="info">静音</el-tag>
              <el-tag v-if="m.deafened" size="mini" type="warning">聋听</el-tag>
              <el-tag v-if="!m.connected" size="mini" type="danger">离线</el-tag>
              <el-tag v-else-if="isSpeaking(m.uuid)" size="mini" type="success">讲话中</el-tag>
              <el-tag v-else size="mini" type="success" plain>在线</el-tag>
            </span>
          </div>
          <div v-if="members.length === 0" class="vp-empty">暂无成员</div>
        </div>
      </div>
    </el-card>
  </div>
</template>

<script>
import api from '@/api/soyslinkteam'

// 音频常量：Opus 仅支持 48k 固定采样率，20ms 帧 = 960 样本。
const SAMPLE_RATE = 48000
const FRAME = 960 // 20ms @ 48kHz
const OPUS_APP_VOIP = 2048
const OPUS_SET_BITRATE = 4002
const OPUS_BITRATE = 32000
const CODEC_OPUS = 0
const CODEC_PCM = 1

// 服务端信封：16 字节发送者 UUID + [codecTag(1B)] + payload。
// 接收端先剥 16 字节得到 UUID（与后端 member.uuid 字符串一致），再按 codecTag 解码。
function bytesToUuid(b) {
  let s = ''
  for (let i = 0; i < 16; i++) {
    s += ('0' + b[i].toString(16)).slice(-2)
    if (i === 3 || i === 5 || i === 7 || i === 9) s += '-'
  }
  return s
}

// 简单浮点环缓冲（播放侧拉取，捕获侧压入，自动处理溢出/欠载）。
class Ring {
  constructor(cap) {
    this.buf = new Float32Array(cap)
    this.cap = cap
    this.r = 0
    this.w = 0
    this.len = 0
  }
  push(samples) {
    for (let i = 0; i < samples.length; i++) {
      this.buf[this.w] = samples[i]
      this.w = (this.w + 1) % this.cap
      if (this.len < this.cap) this.len++
      else this.r = (this.r + 1) % this.cap
    }
  }
  pull(out) {
    for (let i = 0; i < out.length; i++) {
      if (this.len > 0) {
        out[i] = this.buf[this.r]
        this.r = (this.r + 1) % this.cap
        this.len--
      } else {
        out[i] = 0
      }
    }
  }
}

// PCM 编解码（始终可用，作为 Opus 不可用时的回退）。
const pcmCodec = {
  tag: CODEC_PCM,
  encode(pcm) {
    const out = new Int16Array(pcm.length)
    for (let i = 0; i < pcm.length; i++) {
      const s = Math.max(-1, Math.min(1, pcm[i]))
      out[i] = s < 0 ? s * 0x8000 : s * 0x7fff
    }
    return new Uint8Array(out.buffer)
  },
  decode(bytes) {
    const u8 = bytes.slice()
    const int16 = new Int16Array(u8.buffer)
    const out = new Float32Array(int16.length)
    for (let i = 0; i < int16.length; i++) out[i] = int16[i] / 0x8000
    return out
  }
}

/**
 * 尝试加载浏览器端 Opus WASM 编解码器。
 * 启用方式：在 public/index.html 或运行时注入一个 Emscripten MODULARIZE 构建的
 * libopus，使其暴露全局工厂 window.__SOYS_OPUS_MODULE__（或 window.OpusModule）。
 * 未提供时返回 null，调用方自动回退到 PCM。
 */
async function loadOpusCodec() {
  try {
    const O = window.__SOYS_OPUS_MODULE__ || window.OpusModule
    if (!O) return null
    const Module = typeof O === 'function' ? await O() : O
    if (!Module || !Module.cwrap) return null

    const _malloc = Module._malloc
    const _free = Module._free
    const enc_create = Module.cwrap('opus_encoder_create', 'number', ['number', 'number', 'number', 'number'])
    const enc_destroy = Module.cwrap('opus_encoder_destroy', 'void', ['number'])
    const enc_ctl = Module.cwrap('opus_encoder_ctl', 'number', ['number', 'number', 'number'])
    const enc_float = Module.cwrap('opus_encode_float', 'number', ['number', 'number', 'number', 'number', 'number'])
    const dec_create = Module.cwrap('opus_decoder_create', 'number', ['number', 'number', 'number'])
    const dec_destroy = Module.cwrap('opus_decoder_destroy', 'void', ['number'])
    const dec_float = Module.cwrap('opus_decode_float', 'number', ['number', 'number', 'number', 'number', 'number'])

    const errPtr = _malloc(4)
    Module.HEAP32[errPtr / 4] = 0
    const enc = enc_create(SAMPLE_RATE, 1, OPUS_APP_VOIP, errPtr)
    const dec = dec_create(SAMPLE_RATE, 1, errPtr)
    _free(errPtr)
    if (!enc || !dec) return null
    enc_ctl(enc, OPUS_SET_BITRATE, bitrate || OPUS_BITRATE)

    return {
      tag: CODEC_OPUS,
      encode(pcm) {
        const pcmPtr = _malloc(FRAME * 4)
        Module.HEAPF32.set(pcm, pcmPtr / 4)
        const outPtr = _malloc(4000)
        const len = enc_float(enc, pcmPtr, FRAME, outPtr, 4000)
        const out = Module.HEAPU8.subarray(outPtr, outPtr + Math.max(0, len)).slice()
        _free(pcmPtr)
        _free(outPtr)
        return out
      },
      decode(packet) {
        const pcmPtr = _malloc(FRAME * 4)
        const pktPtr = _malloc(packet.length)
        Module.HEAPU8.set(packet, pktPtr)
        const n = dec_float(dec, pktPtr, packet.length, pcmPtr, FRAME, 0)
        const out = n > 0 ? Module.HEAPF32.subarray(pcmPtr / 4, pcmPtr / 4 + n).slice() : new Float32Array(FRAME)
        _free(pktPtr)
        _free(pcmPtr)
        return out
      }
    }
  } catch (e) {
    console.warn('[Voice] Opus WASM 加载失败，回退 PCM：', e)
    return null
  }
}

export default {
  name: 'Voice',
  data() {
    return {
      joined: false,
      connecting: false,
      status: 'idle', // idle | connecting | connected | error
      statusText: '',
      teamName: '',
      roomId: '',
      selfUuid: '',
      members: [],
      selfMuted: false,
      selfDeafened: false,
      useOpus: false,
      errorMsg: '',
      tick: 0,
      speakingMap: {}
    }
  },
  computed: {
    stateText() {
      return { idle: '未加入', connecting: '连接中…', connected: '已连接', error: '异常' }[this.status] || this.status
    }
  },
  mounted() {
    this._pollTimer = null
    this._tickTimer = null
  },
  beforeDestroy() {
    this.leave()
  },
  methods: {
    isSpeaking(uuid) {
      const t = this.speakingMap[uuid]
      return t !== undefined && this.tick - t < 3 // tick 每 500ms，3 次 = 1.5s 发言窗口
    },
    markSpeaking(uuid) {
      const m = Object.assign({}, this.speakingMap)
      m[uuid] = this.tick
      this.speakingMap = m
    },

    async ensureAudio() {
      if (this._ctx) return
      const Ctx = window.AudioContext || window.webkitAudioContext
      if (!Ctx) throw new Error('当前浏览器不支持 Web Audio')
      this._ctx = new Ctx({ sampleRate: SAMPLE_RATE })
      await this._ctx.resume()
      this._ring = new Ring(SAMPLE_RATE * 4)
      this._captureBuf = new Float32Array(0)
      const opus = await loadOpusCodec()
      this._codec = opus || pcmCodec
      this.useOpus = !!opus
    },

    async join() {
      this.connecting = true
      this.errorMsg = ''
      this.status = 'connecting'
      try {
        await this.ensureAudio()
        const r = await api.post('/voice/join')
        if (!r || r.code !== 200) throw new Error((r && r.msg) || '加入失败')
        const d = r.data || {}
        this.selfUuid = d.selfUuid || ''
        this.teamName = d.teamName || ''
        this.roomId = d.roomId || ''
        this.members = d.members || []
        const me = this.members.find(m => m.uuid === this.selfUuid)
        if (me) {
          this.selfMuted = !!me.muted
          this.selfDeafened = !!me.deafened
        }
        this.connectWs(d)
        await this.startMic()
        this.joined = true
        this.status = 'connected'
        this.statusText = '已连接'
        this.startTimers()
      } catch (e) {
        this.status = 'error'
        this.errorMsg = '加入语音失败：' + (e.msg || e.message || e)
        this.cleanupAudio()
      } finally {
        this.connecting = false
      }
    },

    connectWs(info) {
      const raw = (info.publicUrl && info.publicUrl.trim()) ? info.publicUrl.trim() : ''
      // scheme 以服务端下发的为准；为空（public-url 未填/未带 scheme）时按当前页面协议推断
      const scheme = info.wsScheme || (window.location.protocol === 'https:' ? 'wss' : 'ws')
      let base
      if (/^wss?:\/\//i.test(raw)) {
        // public-url 为完整 ws(s)://host[:port]，直接作为基址（含端口），不再拼 wsPort
        base = raw.replace(/\/+$/, '')
      } else if (raw) {
        // 裸 host[:port]：剥离可能误填的 http(s):// 前缀后与 scheme 组合
        base = scheme + '://' + raw.replace(/^https?:\/\//i, '').replace(/\/+$/, '')
      } else {
        // 未填外部地址：同主机 + 中继端口
        base = scheme + '://' + (window.location.hostname || '127.0.0.1') + ':' + info.wsPort
      }
      const url = base + '/?ticket=' + encodeURIComponent(info.ticket)
      const ws = new WebSocket(url)
      ws.binaryType = 'arraybuffer'
      ws.onopen = () => { this.status = 'connected'; this.statusText = '已连接' }
      ws.onmessage = (ev) => this.onWsMessage(ev)
      ws.onclose = () => { if (this.joined) { this.status = 'error'; this.statusText = '连接已断开' } }
      ws.onerror = () => { this.status = 'error'; this.statusText = '连接错误' }
      this._ws = ws
    },

    onWsMessage(ev) {
      const buf = new Uint8Array(ev.data)
      if (buf.length < 17) return
      const uuid = bytesToUuid(buf.subarray(0, 16))
      // 纵深防御：服务端 relay 已排除发送者本人，此处再兜一层，
      // 防止服务端改为广播含自己 / 升级 SFU 环回 / UUID 异常时产生自听回音。
      if (this.selfUuid && uuid === this.selfUuid) return
      const tag = buf[16]
      const payload = buf.subarray(17)
      let pcm
      try {
        pcm = (tag === CODEC_OPUS && this.useOpus) ? this._codec.decode(payload) : pcmCodec.decode(payload)
      } catch (e) {
        pcm = pcmCodec.decode(payload)
      }
      if (!this.selfDeafened) this._ring.push(pcm)
      this.markSpeaking(uuid)
    },

    async startMic() {
      if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
        throw new Error('浏览器不支持麦克风采集')
      }
      const stream = await navigator.mediaDevices.getUserMedia({
        audio: { sampleRate: SAMPLE_RATE, channelCount: 1, echoCancellation: true, noiseSuppression: true, autoGainControl: true }
      })
      this._stream = stream
      const src = this._ctx.createMediaStreamSource(stream)
      const cap = this._ctx.createScriptProcessor(2048, 1, 1)
      cap.onaudioprocess = (e) => {
        if (this.selfMuted) return
        this.feedCapture(e.inputBuffer.getChannelData(0))
      }
      src.connect(cap)
      // ScriptProcessor 必须接入输出图才会持续触发 onaudioprocess；
      // 经零增益节点汇入 destination，确保麦克风输入永不被直接回放（防自听/回音）。
      const capSink = this._ctx.createGain()
      capSink.gain.value = 0
      cap.connect(capSink)
      capSink.connect(this._ctx.destination)
      this._src = src
      this._cap = cap
      this._capSink = capSink
      this._captureBuf = new Float32Array(0)

      const play = this._ctx.createScriptProcessor(1024, 1, 1)
      play.onaudioprocess = (e) => {
        const out = e.outputBuffer.getChannelData(0)
        if (this.selfDeafened) out.fill(0)
        else this._ring.pull(out)
      }
      play.connect(this._ctx.destination)
      this._play = play
    },

    feedCapture(input) {
      const merged = new Float32Array(this._captureBuf.length + input.length)
      merged.set(this._captureBuf)
      merged.set(input, this._captureBuf.length)
      this._captureBuf = merged
      while (this._captureBuf.length >= FRAME) {
        const f = this._captureBuf.subarray(0, FRAME).slice()
        this._captureBuf = this._captureBuf.subarray(FRAME)
        this.sendFrame(f)
      }
    },

    sendFrame(f) {
      if (!this._ws || this._ws.readyState !== 1) return
      let payload
      try {
        payload = this._codec.encode(f)
      } catch (e) {
        return
      }
      const out = new Uint8Array(1 + payload.length)
      out[0] = this._codec.tag
      out.set(payload, 1)
      try {
        this._ws.send(out.buffer)
      } catch (e) { /* 发送失败时忽略本帧 */ }
    },

    async toggleMute() {
      const next = !this.selfMuted
      try {
        const r = await api.post('/voice/mute', { muted: next })
        if (r && r.code === 200) {
          this.selfMuted = !!(r.data && r.data.muted)
          this.syncSelfMember()
        }
      } catch (e) {
        this.$message && this.$message.error('操作失败：' + (e.msg || e.message || e))
      }
    },

    async toggleDeafen() {
      const next = !this.selfDeafened
      try {
        const r = await api.post('/voice/deafen', { deafened: next })
        if (r && r.code === 200) {
          this.selfDeafened = !!(r.data && r.data.deafened)
          this.syncSelfMember()
        }
      } catch (e) {
        this.$message && this.$message.error('操作失败：' + (e.msg || e.message || e))
      }
    },

    syncSelfMember() {
      this.members = this.members.map(m =>
        m.uuid === this.selfUuid ? Object.assign({}, m, { muted: this.selfMuted, deafened: this.selfDeafened }) : m
      )
    },

    startTimers() {
      this.stopTimers()
      this._tickTimer = setInterval(() => { this.tick++ }, 500)
      this._pollTimer = setInterval(() => this.pollStatus(), 3000)
    },
    stopTimers() {
      if (this._tickTimer) clearInterval(this._tickTimer)
      if (this._pollTimer) clearInterval(this._pollTimer)
      this._tickTimer = null
      this._pollTimer = null
    },

    async pollStatus() {
      try {
        const r = await api.get('/voice/status')
        if (r && r.code === 200 && r.data) {
          this.members = r.data.members || []
          const me = this.members.find(m => m.uuid === this.selfUuid)
          if (me) {
            // 以服务端为准，但本地即时操作优先（仅在服务端状态更"严格"时同步）
            if (me.muted && !this.selfMuted) this.selfMuted = true
            if (me.deafened && !this.selfDeafened) this.selfDeafened = true
          }
        }
      } catch (e) { /* 轮询失败静默忽略 */ }
    },

    cleanupAudio() {
      try {
        if (this._stream) this._stream.getTracks().forEach(t => t.stop())
        if (this._cap) this._cap.disconnect()
        if (this._capSink) this._capSink.disconnect()
        if (this._play) this._play.disconnect()
        if (this._src) this._src.disconnect()
      } catch (e) { /* ignore */ }
      this._stream = null
      this._cap = null
      this._capSink = null
      this._play = null
      this._src = null
    },

    async leave() {
      this.stopTimers()
      this.cleanupAudio()
      if (this._ws) {
        try { this._ws.close() } catch (e) { /* ignore */ }
        this._ws = null
      }
      try {
        await api.post('/voice/leave')
      } catch (e) { /* ignore */ }
      this.joined = false
      this.members = []
      this.speakingMap = {}
      this.status = 'idle'
      this.statusText = ''
    }
  }
}
</script>

<style scoped>
.vp-header { display: flex; align-items: center; gap: 8px; }
.vp-title { font-size: 16px; font-weight: 600; }
.vp-team { color: #909399; }
.vp-state { margin-left: auto; font-size: 12px; padding: 2px 8px; border-radius: 10px; background: #f4f4f5; color: #909399; }
.vp-state--connected { background: #f0f9eb; color: #67c23a; }
.vp-state--connecting { background: #fdf6ec; color: #e6a23c; }
.vp-state--error { background: #fef0f0; color: #f56c6c; }
.vp-alert { margin-bottom: 12px; }
.vp-join { display: flex; align-items: center; gap: 12px; }
.vp-hint { color: #909399; font-size: 12px; }
.vp-controls { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.vp-codec { margin-left: auto; color: #909399; font-size: 12px; }
.vp-members { display: flex; flex-direction: column; gap: 8px; }
.vp-member {
  display: flex; align-items: center; gap: 10px;
  padding: 8px 12px; border-radius: 6px; background: #fafafa;
  border: 1px solid transparent; transition: all .2s;
}
.vp-member--speaking { border-color: #67c23a; background: #f0f9eb; }
.vp-avatar {
  width: 32px; height: 32px; border-radius: 50%;
  background: #409eff; color: #fff; display: flex; align-items: center; justify-content: center;
  font-weight: 600;
}
.vp-name { font-weight: 500; }
.vp-badges { margin-left: auto; display: flex; gap: 4px; }
.vp-empty { color: #c0c4cc; text-align: center; padding: 16px; }
</style>
