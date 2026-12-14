package soys.soyslinkteam.voice;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 队伍语音 WebSocket 中继（零外部依赖，纯 JDK 实现）。
 *
 * <p>职责：</p>
 * <ul>
 *   <li>在独立端口监听原始 TCP，自行完成 RFC6455 握手与帧编解码；</li>
 *   <li>握手阶段校验 {@link VoiceTicket}，校验失败立即断开（1008 POLICY_VIOLATION）；</li>
 *   <li>通过校验的连接按 playerUuid 登记，握手成功后交给 {@link VoiceSessionManager}
 *       登记会话；音频二进制帧经 {@code sessionManager.relayAudio} 转发给同房间其他成员。</li>
 * </ul>
 *
 * <p>说明：中继只做「传输 + 鉴权门禁 + 透明转发」，服务端不解码音频，CPU/延迟极低。
 * 中继本身为明文 ws；公网 wss 由反向代理终止 TLS，服务端不做 TLS 终结。</p>
 */
public class VoiceRelayServer {

    private static final String WS_MAGIC = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";

    private final JavaPlugin plugin;
    private final VoiceTicket ticket;
    private final String bindHost;
    private final int port;
    /** 单帧最大长度保护，防止恶意超长帧导致 OOM（来源: runtime.voice.max-frame-bytes）。 */
    private final long maxFrameBytes;
    private final Logger logger;

    private volatile boolean running = false;
    private ServerSocket serverSocket;
    private Thread acceptThread;
    private final Map<UUID, WsConnection> sessions = new ConcurrentHashMap<>();

    /** 会话编排器：握手成功登记、音频帧转发、断线注销（可空，降级为仅鉴权门禁）。 */
    private volatile VoiceSessionManager sessionManager;

    public VoiceRelayServer(JavaPlugin plugin, VoiceTicket ticket, String bindHost, int port) {
        this(plugin, ticket, bindHost, port, 1_000_000L);
    }

    public VoiceRelayServer(JavaPlugin plugin, VoiceTicket ticket, String bindHost, int port,
                            long maxFrameBytes) {
        this.plugin = plugin;
        this.ticket = ticket;
        this.bindHost = bindHost;
        this.port = port;
        this.maxFrameBytes = maxFrameBytes > 0 ? maxFrameBytes : 1_000_000L;
        this.logger = plugin.getLogger();
    }

    public void start() {
        if (running) {
            return;
        }
        try {
            serverSocket = new ServerSocket();
            serverSocket.setReuseAddress(true);
            serverSocket.bind(new InetSocketAddress(bindHost, port));
            running = true;
            acceptThread = new Thread(this::acceptLoop, "SOYS-Voice-Accept");
            acceptThread.setDaemon(true);
            acceptThread.start();
            logger.info("队伍语音中继已启动，监听 " + bindHost + ":" + port);
        } catch (IOException e) {
            logger.log(Level.SEVERE, "语音中继启动失败（端口 " + port + " 可能被占用）: " + e.getMessage());
            running = false;
        }
    }

    public void stop() {
        running = false;
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
                // 关闭过程中忽略异常
            }
        }
        for (WsConnection conn : sessions.values()) {
            conn.closeQuietly();
        }
        sessions.clear();
        logger.info("队伍语音中继已停止。");
    }

    public boolean isRunning() {
        return running;
    }

    /** 向指定成员转发一帧音频（由会话编排器在 relay 时调用）。 */
    public void sendBinary(UUID playerUuid, byte[] data) {
        WsConnection conn = sessions.get(playerUuid);
        if (conn != null) {
            conn.sendBinary(data);
        }
    }

    public int getSessionCount() {
        return sessions.size();
    }

    /**
     * 接入会话编排器。须在 {@link #start()} 之前调用，确保握手成功后即可登记会话。
     */
    public void setSessionManager(VoiceSessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                new Thread(new WsConnection(socket), "SOYS-Voice-Conn").start();
            } catch (SocketException e) {
                if (running) {
                    logger.log(Level.WARNING, "语音中继 accept 异常: " + e.getMessage());
                }
                break;
            } catch (IOException e) {
                if (running) {
                    logger.log(Level.WARNING, "语音中继 accept 异常: " + e.getMessage());
                }
            }
        }
    }

    private final class WsConnection implements Runnable {

        private final Socket socket;
        private InputStream in;
        private OutputStream out;
        private UUID playerUuid;
        private UUID teamId;

        WsConnection(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try {
                in = socket.getInputStream();
                out = socket.getOutputStream();
                String requestLine = readLine(in);
                if (requestLine == null || !requestLine.startsWith("GET ")) {
                    closeQuietly();
                    return;
                }
                String token = parseToken(requestLine);
                String wsKey = null;
                String header;
                while ((header = readLine(in)) != null && !header.isEmpty()) {
                    int idx = header.indexOf(':');
                    if (idx > 0) {
                        String name = header.substring(0, idx).trim().toLowerCase();
                        String value = header.substring(idx + 1).trim();
                        if (name.equals("sec-websocket-key")) {
                            wsKey = value;
                        }
                    }
                }
                if (wsKey == null) {
                    closeQuietly();
                    return;
                }
                VoiceTicket.Payload payload = (token == null) ? null : ticket.verify(token);
                if (payload == null) {
                    writeHttpReject(out);
                    closeQuietly();
                    return;
                }
                this.playerUuid = payload.playerUuid;
                this.teamId = payload.teamId;
                writeHandshake(out, wsKey);
                sessions.put(playerUuid, this);
                if (sessionManager != null) {
                    sessionManager.registerSession(playerUuid, teamId);
                }
                logger.info("语音连接已建立: " + playerUuid + " (团队 " + teamId + ")");
                frameLoop();
            } catch (Exception e) {
                // 任意异常均结束该连接
            } finally {
                if (playerUuid != null) {
                    sessions.remove(playerUuid);
                    if (sessionManager != null) {
                        sessionManager.removeSession(playerUuid, teamId);
                    }
                }
                closeQuietly();
            }
        }

        private void frameLoop() throws IOException {
            while (running && !socket.isClosed()) {
                int b0 = in.read();
                if (b0 < 0) {
                    return;
                }
                int b1 = in.read();
                if (b1 < 0) {
                    return;
                }
                int opcode = b0 & 0x0F;
                boolean masked = (b1 & 0x80) != 0;
                long len = b1 & 0x7F;
                if (len == 126) {
                    len = ((long) (in.read() & 0xFF) << 8) | (in.read() & 0xFF);
                } else if (len == 127) {
                    len = 0;
                    for (int i = 0; i < 8; i++) {
                        len = (len << 8) | (in.read() & 0xFF);
                    }
                }
                if (len > maxFrameBytes) {
                    sendClose(1009);
                    return;
                }
                byte[] mask = null;
                if (masked) {
                    mask = new byte[4];
                    readFully(in, mask, 4);
                }
                byte[] payload = new byte[(int) len];
                readFully(in, payload, (int) len);
                if (masked) {
                    for (int i = 0; i < payload.length; i++) {
                        payload[i] = (byte) (payload[i] ^ mask[i & 3]);
                    }
                }
                if (opcode == 0x8) {                 // close
                    sendClose(1000);
                    return;
                } else if (opcode == 0x9) {          // ping -> pong
                    sendFrame(0xA, payload);
                } else if (opcode == 0x1 || opcode == 0x2) {
                    // 文本/二进制帧：经会话编排器做 relay 透明转发（带发送者信封）
                    if (sessionManager != null && payload.length > 0) {
                        sessionManager.relayAudio(playerUuid, teamId, payload);
                    }
                }
                // 其余 opcode（continuation 等）忽略
            }
        }

        void sendBinary(byte[] data) {
            sendFrame(0x2, data);
        }

        private void sendClose(int code) {
            sendFrame(0x8, new byte[] { (byte) (code >> 8), (byte) code });
        }

        private void sendFrame(int opcode, byte[] payload) {
            if (out == null) {
                return;
            }
            try {
                synchronized (out) {
                    int len = payload.length;
                    out.write(0x80 | opcode);
                    if (len < 126) {
                        out.write(len);
                    } else if (len < 65536) {
                        out.write(126);
                        out.write((len >> 8) & 0xFF);
                        out.write(len & 0xFF);
                    } else {
                        out.write(127);
                        for (int i = 7; i >= 0; i--) {
                            out.write((int) ((((long) len) >> (8 * i)) & 0xFF));
                        }
                    }
                    out.write(payload);
                    out.flush();
                }
            } catch (IOException e) {
                closeQuietly();
            }
        }

        void closeQuietly() {
            try {
                if (out != null) {
                    out.close();
                }
            } catch (IOException ignored) {
                // 忽略
            }
            try {
                if (in != null) {
                    in.close();
                }
            } catch (IOException ignored) {
                // 忽略
            }
            try {
                socket.close();
            } catch (IOException ignored) {
                // 忽略
            }
        }
    }

    // ================================================================
    //  静态工具
    // ================================================================

    /** 按行读取（以 LF 结束，跳过 CR），EOF 且无内容时返回 null。 */
    private static String readLine(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') {
                break;
            }
            if (c == '\r') {
                continue;
            }
            sb.append((char) c);
        }
        if (c == -1 && sb.length() == 0) {
            return null;
        }
        return sb.toString();
    }

    private static void readFully(InputStream in, byte[] buf, int len) throws IOException {
        int off = 0;
        while (off < len) {
            int n = in.read(buf, off, len - off);
            if (n < 0) {
                throw new IOException("EOF");
            }
            off += n;
        }
    }

    private static String parseToken(String requestLine) {
        int q = requestLine.indexOf('?');
        if (q < 0) {
            return null;
        }
        int sp = requestLine.indexOf(' ', q);
        String query = sp < 0 ? requestLine.substring(q + 1) : requestLine.substring(q + 1, sp);
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0 && pair.substring(0, eq).equals("ticket")) {
                return pair.substring(eq + 1);
            }
        }
        return null;
    }

    private static void writeHandshake(OutputStream out, String wsKey) throws IOException {
        String accept = base64Sha1(wsKey + WS_MAGIC);
        StringBuilder sb = new StringBuilder();
        sb.append("HTTP/1.1 101 Switching Protocols\r\n");
        sb.append("Upgrade: websocket\r\n");
        sb.append("Connection: Upgrade\r\n");
        sb.append("Sec-WebSocket-Accept: ").append(accept).append("\r\n");
        sb.append("\r\n");
        out.write(sb.toString().getBytes(StandardCharsets.US_ASCII));
        out.flush();
    }

    private static void writeHttpReject(OutputStream out) {
        try {
            String r = "HTTP/1.1 401 Unauthorized\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
            out.write(r.getBytes(StandardCharsets.US_ASCII));
            out.flush();
        } catch (IOException ignored) {
            // 忽略
        }
    }

    private static String base64Sha1(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] raw = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(raw);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
