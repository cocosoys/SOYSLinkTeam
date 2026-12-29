package soys.soyslinkteam.spring.entity.dto;

/**
 * 玩家门户：申请加入指定队伍请求体。
 */
public class PlayerApplyDTO {

    private String teamId;
    private String message;

    public String getTeamId() {
        return teamId;
    }

    public void setTeamId(String teamId) {
        this.teamId = teamId;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
