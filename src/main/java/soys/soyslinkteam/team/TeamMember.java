package soys.soyslinkteam.team;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * 队伍成员。
 * <p>玩家名仅作缓存用于离线展示，判定一律以 UUID 为准。</p>
 */
public class TeamMember {

    private final UUID uuid;
    private volatile String name;
    private volatile TeamRole role;
    private final long joinedAt;
    private volatile long lastSeen;
    /** 是否开启队伍频道聊天（持久化） */
    private volatile boolean chatChannel = false;

    /** 语音静音（持久化，由 /voice/mute 切换） */
    private volatile boolean voiceMuted = false;

    /** 语音聋听（持久化，由 /voice/deafen 切换） */
    private volatile boolean voiceDeafened = false;

    public TeamMember(UUID uuid, String name, TeamRole role, long joinedAt, long lastSeen, boolean chatChannel) {
        this(uuid, name, role, joinedAt, lastSeen, chatChannel, false, false);
    }

    public TeamMember(UUID uuid, String name, TeamRole role, long joinedAt, long lastSeen,
                      boolean chatChannel, boolean voiceMuted, boolean voiceDeafened) {
        this.uuid = uuid;
        this.name = name;
        this.role = role == null ? TeamRole.MEMBER : role;
        this.joinedAt = joinedAt;
        this.lastSeen = lastSeen;
        this.chatChannel = chatChannel;
        this.voiceMuted = voiceMuted;
        this.voiceDeafened = voiceDeafened;
    }

    public static TeamMember of(Player player, TeamRole role) {
        long now = System.currentTimeMillis();
        return new TeamMember(player.getUniqueId(), player.getName(), role, now, now, false);
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getName() {
        return name == null ? uuid.toString().substring(0, 8) : name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public TeamRole getRole() {
        return role;
    }

    public void setRole(TeamRole role) {
        this.role = role == null ? TeamRole.MEMBER : role;
    }

    public long getJoinedAt() {
        return joinedAt;
    }

    public long getLastSeen() {
        return lastSeen;
    }

    public void setLastSeen(long lastSeen) {
        this.lastSeen = lastSeen;
    }

    public void touchLastSeen() {
        this.lastSeen = System.currentTimeMillis();
    }

    public boolean isChatChannel() {
        return chatChannel;
    }

    public void setChatChannel(boolean chatChannel) {
        this.chatChannel = chatChannel;
    }

    public boolean isVoiceMuted() {
        return voiceMuted;
    }

    public void setVoiceMuted(boolean voiceMuted) {
        this.voiceMuted = voiceMuted;
    }

    public boolean isVoiceDeafened() {
        return voiceDeafened;
    }

    public void setVoiceDeafened(boolean voiceDeafened) {
        this.voiceDeafened = voiceDeafened;
    }

    /**
     * 获取在线的 Player 实例，离线时返回 null。
     */
    public Player getPlayer() {
        return Bukkit.getPlayer(uuid);
    }

    public boolean isOnline() {
        Player player = getPlayer();
        return player != null && player.isOnline();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof TeamMember)) {
            return false;
        }
        return uuid.equals(((TeamMember) obj).uuid);
    }

    @Override
    public int hashCode() {
        return uuid.hashCode();
    }
}
