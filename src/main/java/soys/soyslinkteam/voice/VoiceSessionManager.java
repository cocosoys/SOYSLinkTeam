package soys.soyslinkteam.voice;

import soys.soyslinkteam.SOYSLinkTeam;
import soys.soyslinkteam.team.Team;
import soys.soyslinkteam.team.TeamMember;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 语音会话编排器：以队伍为维度维护语音房间，负责
 * <ul>
 *   <li>① WS 连接开/关时登记与注销会话；</li>
 *   <li>② 收到音频帧时做 relay 透明转发（前置发送者信封）；</li>
 *   <li>③ 按 mute/deafen 状态过滤转发；</li>
 *   <li>④ 提供房间状态快照。</li>
 * </ul>
 *
 * <p><b>线程模型</b>：本类被两类线程并发访问——</p>
 * <ul>
 *   <li>relay 的每连接帧处理线程（register / relay / remove）；</li>
 *   <li>HTTP 控制面线程（mute / deafen / status）。</li>
 * </ul>
 * 所有可变状态都收敛到 {@link ConcurrentHashMap}，单条会话的开关标志为 volatile，
 * 无需额外加锁即可保证安全。
 */
public class VoiceSessionManager {

    /** 信封前缀固定长度：发送者 UUID 占 16 字节。 */
    private static final int ENVELOPE_UUID_BYTES = 16;

    private final SOYSLinkTeam plugin;
    private final Map<UUID, VoiceRoom> rooms = new ConcurrentHashMap<>();

    private volatile VoiceRelayServer relayServer;

    public VoiceSessionManager(SOYSLinkTeam plugin) {
        this.plugin = plugin;
    }

    public void setRelayServer(VoiceRelayServer relayServer) {
        this.relayServer = relayServer;
    }

    // ================================================================
    //  会话生命周期
    // ================================================================

    /**
     * WS 握手成功后登记会话。初始静音/聋听状态取自队伍成员的持久化字段，
     * 使刷新后重新进房能延续上一次的静音偏好。
     */
    public void registerSession(UUID playerUuid, UUID teamId) {
        if (playerUuid == null || teamId == null) {
            return;
        }
        boolean muted = false;
        boolean deafened = false;
        Team team = plugin.getTeamManager().getLoadedPlayerTeam(playerUuid);
        if (team != null) {
            TeamMember member = team.getMember(playerUuid);
            if (member != null) {
                muted = member.isVoiceMuted();
                deafened = member.isVoiceDeafened();
            }
        }
        rooms.computeIfAbsent(teamId, VoiceRoom::new)
                .add(new VoiceSession(playerUuid, teamId, muted, deafened,
                        plugin.getConfigManager().getVoiceSpeakingWindowMillis()));
        plugin.getLogger().info("语音会话已登记: " + playerUuid + " (团队 " + teamId + ")");
    }

    /**
     * 收到一帧音频：打上发送者信封后转发给同房间其他成员，按 mute/deafen 过滤。
     *
     * @param senderUuid 发送者（用于信封与发言标记）
     * @param teamId     所属队伍房间
     * @param opusFrame  原始 Opus 音频帧
     */
    public void relayAudio(UUID senderUuid, UUID teamId, byte[] opusFrame) {
        if (senderUuid == null || teamId == null || opusFrame == null || opusFrame.length == 0) {
            return;
        }
        VoiceRoom room = rooms.get(teamId);
        if (room == null) {
            return;
        }
        VoiceSession sender = room.get(senderUuid);
        if (sender == null) {
            // 未登记会话的发送者：为防数据错乱直接丢弃
            return;
        }
        if (sender.isMuted()) {
            // 发送者已静音：丢弃其音频，不转发给任何人，也不刷新发言时间戳
            return;
        }
        sender.touchAudio();
        byte[] envelope = wrapEnvelope(senderUuid, opusFrame);
        VoiceRelayServer relay = relayServer;
        if (relay == null) {
            return;
        }
        for (VoiceSession receiver : room.snapshot()) {
            if (receiver.getPlayerUuid().equals(senderUuid)) {
                continue;
            }
            if (receiver.isDeafened()) {
                // 接收者已聋听：跳过
                continue;
            }
            relay.sendBinary(receiver.getPlayerUuid(), envelope);
        }
    }

    /**
     * 玩家主动离开 / WS 关闭时移除其在房间的会话；房间空了则整体回收。
     */
    public void removeSession(UUID playerUuid, UUID teamId) {
        if (playerUuid == null || teamId == null) {
            return;
        }
        VoiceRoom room = rooms.get(teamId);
        if (room != null) {
            room.remove(playerUuid);
            if (room.isEmpty()) {
                rooms.remove(teamId, room);
            }
        }
    }

    /**
     * 玩家离线（PlayerQuit 等）：跨所有房间按 UUID 移除该玩家的会话。
     */
    public void removePlayer(UUID playerUuid) {
        if (playerUuid == null) {
            return;
        }
        for (Map.Entry<UUID, VoiceRoom> entry : rooms.entrySet()) {
            VoiceRoom room = entry.getValue();
            if (room.get(playerUuid) != null) {
                room.remove(playerUuid);
                if (room.isEmpty()) {
                    rooms.remove(entry.getKey(), room);
                }
            }
        }
    }

    // ================================================================
    //  状态变更（来自 /voice/mute、/voice/deafen）
    // ================================================================

    public void setMuted(UUID playerUuid, UUID teamId, boolean muted) {
        VoiceRoom room = rooms.get(teamId);
        if (room != null) {
            VoiceSession session = room.get(playerUuid);
            if (session != null) {
                session.setMuted(muted);
            }
        }
    }

    public void setDeafened(UUID playerUuid, UUID teamId, boolean deafened) {
        VoiceRoom room = rooms.get(teamId);
        if (room != null) {
            VoiceSession session = room.get(playerUuid);
            if (session != null) {
                session.setDeafened(deafened);
            }
        }
    }

    // ================================================================
    //  状态快照
    // ================================================================

    /**
     * 构建房间成员视图（含是否在线连接、是否正在讲话），供 /voice/status 返回。
     */
    public List<VoiceMemberView> buildMemberViews(Team team) {
        List<VoiceMemberView> views = new ArrayList<>();
        if (team == null) {
            return views;
        }
        VoiceRoom room = rooms.get(team.getId());
        for (TeamMember member : team.getMembers()) {
            VoiceSession session = room != null ? room.get(member.getUuid()) : null;
            views.add(new VoiceMemberView(
                    member.getUuid().toString(),
                    member.getName(),
                    member.isVoiceMuted(),
                    member.isVoiceDeafened(),
                    session != null,
                    session != null && session.isSpeaking()));
        }
        return views;
    }

    public int getRoomCount() {
        return rooms.size();
    }

    public int getSessionCount() {
        int total = 0;
        for (VoiceRoom room : rooms.values()) {
            total += room.size();
        }
        return total;
    }

    /** 指定队伍房间当前会话数（用于入会时的人数上限校验）。 */
    public int getRoomSize(UUID teamId) {
        VoiceRoom room = rooms.get(teamId);
        return room == null ? 0 : room.size();
    }

    /**
     * 关闭：清空所有房间（关服时调用）。
     */
    public void shutdown() {
        rooms.clear();
    }

    // ================================================================
    //  信封封装
    // ================================================================

    /**
     * 把发送者 UUID（16 字节）前置到 Opus 帧，形成 {@code {senderUuid(16B) + opus}} 信封，
     * 接收端据此把音频路由到对应说话人。
     */
    private static byte[] wrapEnvelope(UUID senderUuid, byte[] opusFrame) {
        byte[] envelope = new byte[ENVELOPE_UUID_BYTES + opusFrame.length];
        ByteBuffer buffer = ByteBuffer.wrap(envelope);
        buffer.putLong(senderUuid.getMostSignificantBits());
        buffer.putLong(senderUuid.getLeastSignificantBits());
        buffer.put(opusFrame);
        return envelope;
    }
}
