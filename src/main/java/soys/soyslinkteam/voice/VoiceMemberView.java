package soys.soyslinkteam.voice;

/**
 * 语音房间成员快照：用于 /voice/join、/voice/status 的返回体。
 */
public class VoiceMemberView {

    /** 玩家 UUID（字符串） */
    public final String uuid;
    /** 玩家名（离线展示用） */
    public final String name;
    /** 持久化静音标志 */
    public final boolean muted;
    /** 持久化聋听标志 */
    public final boolean deafened;
    /** 当前是否已建立 WS 语音连接 */
    public final boolean connected;
    /** 最近窗口内是否有音频活动（正在讲话） */
    public final boolean speaking;

    public VoiceMemberView(String uuid, String name, boolean muted, boolean deafened,
                           boolean connected, boolean speaking) {
        this.uuid = uuid;
        this.name = name;
        this.muted = muted;
        this.deafened = deafened;
        this.connected = connected;
        this.speaking = speaking;
    }
}
