package soys.soyslinkteam.spring.entity.dto;

/**
 * 语音状态切换请求体：{@code /voice/mute}、{@code /voice/deafen} 共用。
 * 框架按 JSON 字段名（muted / deafened）绑定。
 */
public class VoiceStateDTO {

    private boolean muted;
    private boolean deafened;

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
}
