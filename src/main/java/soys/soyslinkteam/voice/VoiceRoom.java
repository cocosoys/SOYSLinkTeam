package soys.soyslinkteam.voice;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 以队伍 UUID 为键的语音房间：维护本房间内的成员会话表，并提供转发目标筛选。
 *
 * <p>所有写操作都收敛到 {@link ConcurrentHashMap}，可被 relay 的每连接帧处理线程与
 * HTTP 控制面线程安全并发访问。</p>
 */
public class VoiceRoom {

    private final UUID teamId;
    private final Map<UUID, VoiceSession> sessions = new ConcurrentHashMap<>();

    public VoiceRoom(UUID teamId) {
        this.teamId = teamId;
    }

    public UUID getTeamId() {
        return teamId;
    }

    public void add(VoiceSession session) {
        sessions.put(session.getPlayerUuid(), session);
    }

    public VoiceSession get(UUID playerUuid) {
        return sessions.get(playerUuid);
    }

    public void remove(UUID playerUuid) {
        sessions.remove(playerUuid);
    }

    public boolean isEmpty() {
        return sessions.isEmpty();
    }

    public int size() {
        return sessions.size();
    }

    /** 当前房间内所有会话的快照（用于转发遍历，避免持锁遍历）。 */
    public List<VoiceSession> snapshot() {
        return new ArrayList<>(sessions.values());
    }
}
