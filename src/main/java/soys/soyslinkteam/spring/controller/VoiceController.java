package soys.soyslinkteam.spring.controller;

import soys.soyslinkteam.util.Permissions;
import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiName;
import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiPermission;
import com.github.cocosoys.mc.soyshttpovermc.annotations.GetMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PostMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestBody;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestMapping;
import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.web.ApiRequestContext;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import soys.soyslinkteam.SOYSLinkTeam;
import soys.soyslinkteam.spring.entity.dto.VoiceStateDTO;
import soys.soyslinkteam.team.Team;
import soys.soyslinkteam.team.TeamMember;
import soys.soyslinkteam.voice.VoiceMemberView;
import soys.soyslinkteam.voice.VoiceSessionManager;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * 队伍语音控制面（HTTP）：入会 / 离会 / 状态 / 静音 / 聋听。
 *
 * <p>鉴权由类级 {@code @ApiPermission(Permissions.VOICE_USE)} 在网关层统一拦截，
 * 仅拥有权限的网页端用户可访问；队伍归属校验在 handler 内补充。
 * 控制面只做鉴权、签发票据与状态读写，音频流本身走独立 WS 中继（{@link VoiceSessionManager}）。</p>
 */
@RequestMapping("/voice")
@ApiPermission(Permissions.VOICE_USE)
public class VoiceController {

    private final SOYSLinkTeam plugin;

    public VoiceController(SOYSLinkTeam plugin) {
        this.plugin = plugin;
    }

    private VoiceSessionManager sessionManager() {
        return plugin.getVoiceSessionManager();
    }

    /** 取网页层文案：命中 language/web.* 用语言文件，缺失时回落原中文。 */
    private String msg(String key, String fallback, Object... args) {
        return plugin.getMessageManager().t(key, fallback, args);
    }

    /**
     * 解析当前网页登录玩家的 UUID：优先取在线实体（携带正确 UUID），离线回退按玩家名解析。
     * 语音权限门禁已要求玩家在线（非 op 离线将被网关 403），此处离线分支仅为兜底。
     */
    private UUID resolveUuid(ApiRequestContext ctx) {
        Player player = ctx.getSyncPlayer();
        if (player != null) {
            return player.getUniqueId();
        }
        String name = ctx.getPlayerName();
        if (name == null) {
            return null;
        }
        return Bukkit.getOfflinePlayer(name).getUniqueId();
    }

    /** 同步加载队伍（内存优先，否则从主存储读取并激活到内存）。 */
    private Team loadTeam(UUID teamId) {
        Team team = plugin.getTeamManager().getLoadedTeam(teamId);
        if (team != null) {
            return team;
        }
        try {
            team = plugin.getStorageManager().loadTeam(teamId);
            if (team != null) {
                plugin.getTeamManager().activate(team);
            }
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "语音加载队伍失败: " + e.getMessage(), e);
        }
        return team;
    }

    @ApiName("加入语音")
    @PostMapping("/join")
    public AjaxResult join(ApiRequestContext ctx) {
        UUID uuid = resolveUuid(ctx);
        if (uuid == null) {
            return AjaxResult.error(msg("web.voice.player-unresolved", "无法解析当前登录玩家"));
        }
        UUID teamId = plugin.getTeamManager().getPlayerTeamId(uuid);
        if (teamId == null) {
            return AjaxResult.error(msg("web.voice.not-in-team-join", "你不在任何队伍中，无法加入语音"));
        }
        // 房间人数上限校验（防止超额挤入）
        VoiceSessionManager mgr = sessionManager();
        int max = plugin.getConfigManager().getVoiceMaxMembers();
        if (mgr != null && max > 0 && mgr.getRoomSize(teamId) >= max) {
            return AjaxResult.error(msg("web.voice.room-full", "语音房间已满（上限 {0} 人）", max));
        }
        Team team = loadTeam(teamId);
        if (team == null) {
            return AjaxResult.error(msg("web.voice.team-missing", "队伍数据不存在"));
        }
        String ticket = plugin.getVoiceTicket().issue(teamId, uuid);
        List<VoiceMemberView> members = mgr != null
                ? mgr.buildMemberViews(team) : Collections.<VoiceMemberView>emptyList();

        // 中继恒为明文 ws；公网 wss 由反向代理终止，scheme 以 public-url 为准（空则由前端按页面协议推断）
        String scheme = plugin.getConfigManager().getVoiceWsScheme();
        int port = plugin.getConfigManager().getVoicePort();
        String publicUrl = plugin.getConfigManager().getVoicePublicUrl();

        Map<String, Object> data = new HashMap<>();
        data.put("selfUuid", uuid.toString());
        data.put("ticket", ticket);
        data.put("wsScheme", scheme);
        data.put("wsPort", port);
        data.put("publicUrl", publicUrl == null ? "" : publicUrl);
        data.put("roomId", teamId.toString());
        data.put("teamName", team.getName());
        data.put("bitrateKbps", plugin.getConfigManager().getVoiceBitrateKbps());
        data.put("members", members);
        return AjaxResult.success(data);
    }

    @ApiName("离开语音")
    @PostMapping("/leave")
    public AjaxResult leave(ApiRequestContext ctx) {
        UUID uuid = resolveUuid(ctx);
        if (uuid == null) {
            return AjaxResult.error(msg("web.voice.player-unresolved", "无法解析当前登录玩家"));
        }
        VoiceSessionManager mgr = sessionManager();
        if (mgr != null) {
            UUID teamId = plugin.getTeamManager().getPlayerTeamId(uuid);
            if (teamId != null) {
                mgr.removeSession(uuid, teamId);
            }
        }
        return AjaxResult.success(msg("web.voice.left", "已离开语音"));
    }

    @ApiName("语音状态")
    @GetMapping("/status")
    public AjaxResult status(ApiRequestContext ctx) {
        UUID uuid = resolveUuid(ctx);
        if (uuid == null) {
            return AjaxResult.error(msg("web.voice.player-unresolved", "无法解析当前登录玩家"));
        }
        UUID teamId = plugin.getTeamManager().getPlayerTeamId(uuid);
        if (teamId == null) {
            return AjaxResult.error(msg("web.voice.not-in-team", "你不在任何队伍中"));
        }
        Team team = loadTeam(teamId);
        if (team == null) {
            return AjaxResult.error(msg("web.voice.team-missing", "队伍数据不存在"));
        }
        VoiceSessionManager mgr = sessionManager();
        List<VoiceMemberView> members = mgr != null
                ? mgr.buildMemberViews(team) : Collections.<VoiceMemberView>emptyList();
        Map<String, Object> data = new HashMap<>();
        data.put("selfUuid", uuid.toString());
        data.put("roomId", teamId.toString());
        data.put("members", members);
        return AjaxResult.success(data);
    }

    @ApiName("设置静音")
    @PostMapping("/mute")
    public AjaxResult mute(@RequestBody VoiceStateDTO dto, ApiRequestContext ctx) {
        return setState(ctx, true, dto == null ? false : dto.isMuted());
    }

    @ApiName("设置聋听")
    @PostMapping("/deafen")
    public AjaxResult deafen(@RequestBody VoiceStateDTO dto, ApiRequestContext ctx) {
        return setState(ctx, false, dto == null ? false : dto.isDeafened());
    }

    private AjaxResult setState(ApiRequestContext ctx, boolean mute, boolean value) {
        UUID uuid = resolveUuid(ctx);
        if (uuid == null) {
            return AjaxResult.error(msg("web.voice.player-unresolved", "无法解析当前登录玩家"));
        }
        UUID teamId = plugin.getTeamManager().getPlayerTeamId(uuid);
        if (teamId == null) {
            return AjaxResult.error(msg("web.voice.not-in-team", "你不在任何队伍中"));
        }
        Team team = loadTeam(teamId);
        if (team == null) {
            return AjaxResult.error(msg("web.voice.team-missing", "队伍数据不存在"));
        }
        TeamMember member = team.getMember(uuid);
        if (member == null) {
            return AjaxResult.error(msg("web.voice.not-member", "你不是该队伍成员"));
        }
        // 更新持久化字段
        if (mute) {
            member.setVoiceMuted(value);
        } else {
            member.setVoiceDeafened(value);
        }
        // 即时生效：同步内存房间会话状态，下一帧转发即生效
        VoiceSessionManager mgr = sessionManager();
        if (mgr != null) {
            if (mute) {
                mgr.setMuted(uuid, teamId, value);
            } else {
                mgr.setDeafened(uuid, teamId, value);
            }
        }
        // 落盘（异步）
        team.markDirty();
        plugin.getTeamManager().save(team);

        Map<String, Object> data = new HashMap<>();
        data.put("muted", member.isVoiceMuted());
        data.put("deafened", member.isVoiceDeafened());
        if (mute) {
            return AjaxResult.success(value
                    ? msg("web.voice.muted", "已静音")
                    : msg("web.voice.unmuted", "已取消静音"), data);
        }
        return AjaxResult.success(value
                ? msg("web.voice.deafened", "已聋听")
                : msg("web.voice.undeafened", "已取消聋听"), data);
    }
}
