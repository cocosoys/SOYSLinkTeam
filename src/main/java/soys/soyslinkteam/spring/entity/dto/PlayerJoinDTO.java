package soys.soyslinkteam.spring.entity.dto;

/**
 * 玩家门户：直接加入队伍（公开 / 口令 / 经济等入队方式）请求体。
 */
public class PlayerJoinDTO {

    private String teamId;
    private String password;

    public String getTeamId() {
        return teamId;
    }

    public void setTeamId(String teamId) {
        this.teamId = teamId;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
