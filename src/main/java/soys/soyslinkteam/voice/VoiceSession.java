package soys.soyslinkteam.voice;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 单条语音会话：绑定一个玩家在某一队伍房间内的实时连接状态。
 *
 * <p>由 {@link VoiceSessionManager} 维护：</p>
 * <ul>
 *   <li>{@code muted} / {@code deafened} 为 volatile 开关，由 /voice/mute、/voice/deafen
 *       切换并即时生效到转发过滤；</li>
 *   <li>{@code lastAudioTs} 由音频帧到达时刷新，供状态接口判断是否"正在讲话"。</li>
 * </ul>
 */
public class VoiceSession {

    /** 超过该时间窗口无音频帧，视为停止讲话。默认 1500ms，可由 runtime.voice.speaking-window-millis 覆盖。 */
    private static final long DEFAULT_SPEAKING_WINDOW_MILLIS = 1500L;

    private final UUID playerUuid;
    private final UUID teamId;
    private final long speakingWindowMillis;

    private volatile boolean muted = false;
    private volatile boolean deafened = false;
    private final AtomicLong lastAudioTs = new AtomicLong(0L);

    public VoiceSession(UUID playerUuid, UUID teamId, boolean muted, boolean deafened) {
        this(playerUuid, teamId, muted, deafened, DEFAULT_SPEAKING_WINDOW_MILLIS);
    }

    public VoiceSession(UUID playerUuid, UUID teamId, boolean muted, boolean deafened,
                        long speakingWindowMillis) {
        this.playerUuid = playerUuid;
        this.teamId = teamId;
        this.muted = muted;
        this.deafened = deafened;
        this.speakingWindowMillis = speakingWindowMillis > 0
                ? speakingWindowMillis : DEFAULT_SPEAKING_WINDOW_MILLIS;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public UUID getTeamId() {
        return teamId;
    }

    public boolean isMuted() {
        return muted;
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
    }

    public boolean isDeafened() {
        return deafened;
    }

    public void setDeafened(boolean deafened) {
        this.deafened = deafened;
    }

    /** 收到音频帧时调用，刷新发言时间戳。 */
    public void touchAudio() {
        lastAudioTs.set(System.currentTimeMillis());
    }

    /** 是否在最近的发言窗口内有音频活动。 */
    public boolean isSpeaking() {
        return System.currentTimeMillis() - lastAudioTs.get() < speakingWindowMillis;
    }
}
