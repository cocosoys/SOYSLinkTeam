#!/usr/bin/env bash
# ============================================================================
#  build-opus.sh — 为 SOYSLinkTeam 队伍语音构建浏览器端 Opus WASM 编解码器
# ----------------------------------------------------------------------------
#  产出：web/public/opus.js  +  web/public/opus.wasm
#        （Vue 构建时 public/ 会被原样拷贝到 dist 根目录，
#          最终经 /web/plugins/soyslinkteam/opus.js 提供，
#          soyslinkteam.html 已用 <script src="./opus.js" defer> 引入，
#          前端 Voice.vue 的 loadOpusCodec() 读取 window.__SOYS_OPUS_MODULE__）
#
#  依赖：Emscripten SDK（emcc / emconfigure / emmake）。
#        在 emsdk 环境内执行，例如：
#          source /path/to/emsdk/emsdk_env.sh
#          bash web/build-opus.sh /path/to/opus-src
#
#  说明：构建脚本本身无法在沙箱内执行（无 emsdk），请在本机 emscripten 环境下运行。
#        若不想启用 Opus，可忽略本脚本——前端会自动回退到 PCM 16-bit（功能可用，
#        仅带宽/音质略差）。
# ============================================================================
set -euo pipefail

# ---- 参数：libopus 源码目录（含 configure.ac / 已 autoreconf 就绪）-------------
LIBOPUS_SRC="${1:-${LIBOPUS_SRC:-}}"
if [[ -z "$LIBOPUS_SRC" || ! -d "$LIBOPUS_SRC" ]]; then
  echo "[build-opus] 用法: bash web/build-opus.sh /path/to/opus-source" >&2
  echo "[build-opus] 或设置环境变量 LIBOPUS_SRC=/path/to/opus-source" >&2
  exit 2
fi

# ---- 工具检查 -----------------------------------------------------------------
for t in emcc emconfigure emmake; do
  if ! command -v "$t" >/dev/null 2>&1; then
    echo "[build-opus] 未找到 $t，请先 source emsdk_env.sh 激活 Emscripten 环境" >&2
    exit 3
  fi
done

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OUT_DIR="$SCRIPT_DIR/public"
mkdir -p "$OUT_DIR"

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

echo "[build-opus] 1/3 配置并编译 libopus 静态库 (emconfigure + emmake)..."
pushd "$LIBOPUS_SRC" >/dev/null
if [[ ! -f configure ]]; then
  echo "[build-opus]   未找到 configure，尝试 autoreconf..." >&2
  autoreconf -i || { echo "[build-opus] autoreconf 失败" >&2; exit 4; }
fi
emconfigure ./configure \
  --disable-doc \
  --disable-extra-programs \
  --disable-examples \
  --disable-shared \
  --enable-static \
  --with-pic
emmake make -j"$(nproc 2>/dev/null || echo 4)"
popd >/dev/null

# 优先取顶层 .a，找不到再递归
OPUS_A="$(find "$LIBOPUS_SRC" -name 'libopus.a' | head -n1)"
if [[ -z "$OPUS_A" ]]; then
  echo "[build-opus] 未找到 libopus.a，编译可能失败" >&2
  exit 5
fi
echo "[build-opus]   使用静态库: $OPUS_A"

echo "[build-opus] 2/3 链接为 Emscripten MODULARIZE 模块 (EXPORT_NAME=__SOYS_OPUS_MODULE__)..."
emcc \
  "$OPUS_A" \
  -O3 \
  -s WASM=1 \
  -s MODULARIZE=1 \
  -s EXPORT_NAME=__SOYS_OPUS_MODULE__ \
  -s EXPORTED_FUNCTIONS='["_opus_encoder_create","_opus_encoder_destroy","_opus_encoder_ctl","_opus_encode_float","_opus_decoder_create","_opus_decoder_destroy","_opus_decode_float"]' \
  -s EXPORTED_RUNTIME_METHODS='["cwrap","ccall","_malloc","_free"]' \
  -s ALLOW_MEMORY_GROWTH=1 \
  -s EXIT_RUNTIME=0 \
  -s ENVIRONMENT=web \
  -o "$OUT_DIR/opus.js"

# 若生成的 wasm 落在别的名字，统一对齐为 opus.wasm
if [[ -f "$OUT_DIR/opus.wasm" ]]; then
  echo "[build-opus] 3/3 完成 -> $OUT_DIR/opus.js / $OUT_DIR/opus.wasm"
else
  # 个别 emcc 版本会把 wasm 命名为 <out>.wasm 之外，兜底拷贝
  WASM_FILE="$(find "$OUT_DIR" -maxdepth 1 -name '*.wasm' | head -n1)"
  if [[ -n "$WASM_FILE" ]]; then
    mv -f "$WASM_FILE" "$OUT_DIR/opus.wasm"
    echo "[build-opus] 3/3 完成 -> $OUT_DIR/opus.js / $OUT_DIR/opus.wasm"
  else
    echo "[build-opus] 警告：未发现生成的 .wasm，请手动检查 $OUT_DIR" >&2
    exit 6
  fi
fi

echo "[build-opus] 构建成功。重新执行 SL_SUBAPP=1 npm run build 即可将 opus.* 打入 dist。"
