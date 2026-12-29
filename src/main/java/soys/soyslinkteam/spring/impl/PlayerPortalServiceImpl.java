package soys.soyslinkteam.spring.impl;

import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.web.ApiRequestContext;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import soys.soyslinkteam.SOYSLinkTeam;
import soys.soyslinkteam.application.ApplicationManager;
import soys.soyslinkteam.application.JoinApplication;
import soys.soyslinkteam.buff.TeamBuff;
import soys.soyslinkteam.event.PlayerLeaveTeamEvent;
import soys.soyslinkteam.event.TeamTransferEvent;
import soys.soyslinkteam.join.JoinContext;
import soys.soyslinkteam.join.JoinResult;
import soys.soyslinkteam.permission.TeamAction;
import soys.soyslinkteam.spring.entity.dto.ApproveDTO;
import soys.soyslinkteam.spring.entity.dto.DenyDTO;
import soys.soyslinkteam.spring.entity.dto.PlayerApplyDTO;
import soys.soyslinkteam.spring.entity.dto.PlayerCreateDTO;
import soys.soyslinkteam.spring.entity.dto.PlayerJoinDTO;
import soys.soyslinkteam.spring.entity.vo.ApplicationVO;
import soys.soyslinkteam.spring.entity.vo.PlayerTeamItemVO;
import soys.soyslinkteam.spring.entity.vo.TeamDetailVO;
import soys.soyslinkteam.spring.service.PlayerPortalService;
import soys.soyslinkteam.spring.support.TeamVoAssembler;
import soys.soyslinkteam.team.Team;
import soys.soyslinkteam.team.TeamMember;
import soys.soyslinkteam.util.Constants;
import soys.soyslinkteam.util.CooldownManager;
import soys.soyslinkteam.util.NameValidator;
import soys.soyslinkteam.util.Permissions;
import soys.soyslinkteam.util.Text;
import soys.soyslinkteam.web.WebIntegration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;

/**
 * 玩家层门户服务实现。
 *
 * <h3>安全与线程约束</h3>
 * <ul>
 *   <li>身份唯一来源：登录凭证解析出的 {@link ApiRequestContext#getPlayerName()}，
 *       绝不使用请求参数里的玩家名作为操作者；</li>
 *   <li>所有业务逻辑经 {@link #callOnMain(java.util.concurrent.Callable)} 收敛到 Bukkit 主线程执行，
 *       保证队伍索引、事件派发（TeamCreateEvent / PlayerJoinTeamEvent / PlayerLeaveTeamEvent 等）
 *       与经济扣费都在主线程安全执行；</li>
 *   <li>审批目标队伍固定取「操作者自己所在的队伍」（playerIndex），并校验
 *       {@link TeamAction#APPROVE} 角色权限，前端传任何其它 teamId 都无法越权审批；</li>
 *   <li>业务规则逐项对齐游戏内指令子类：CreateSub / ApplySub / JoinSub / ApplicationsSub /
 *       ApproveSub / RejectSub / LeaveSub，不另造一套不一致的规则。</li>
 * </ul>
 */
public class PlayerPortalServiceImpl implements PlayerPortalService {

    /** 留言最大长度（字符），避免超长文本刷屏或撑爆卡片布局。 */
    private static final int MAX_APPLY_MESSAGE_LEN = 200;
    /** 浏览队伍单页最大条数。 */
    private static final int MAX_PAGE_SIZE = 100;

    private final SOYSLinkTeam plugin;
    private final WebIntegration integration;

    public PlayerPortalServiceImpl(SOYSLinkTeam plugin, WebIntegration integration) {
        this.plugin = plugin;
        this.integration = integration;
    }

    /** 网页文案：命中 language/web.portal.* 用语言文件（外部文件缺键自动回落 jar 内置），缺失时回落中文兜底。 */
    private String msg(String key, String fallback, Object... args) {
        String raw = plugin.getMessageManager().t(key, fallback, args);
        return clean(raw);
    }

    /** 去除 & / § 颜色代码，保证网页弹窗不会把颜色码原样显示成乱码。 */
    private static String clean(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        return ChatColor.stripColor(Text.color(raw)).trim();
    }

    /** 命令标签（用于游戏内提示里的 /steam 用法占位）。 */
    private String label() {
        return Constants.COMMAND_PLAYER;
    }

    // ================================================================
    //  主线程执行与身份解析
    // ================================================================

    /**
     * 在 Bukkit 主线程同步执行业务逻辑（已在主线程时直接执行，避免自等待死锁）。
     */
    private AjaxResult callOnMain(java.util.concurrent.Callable<AjaxResult> task) {
        try {
            if (Bukkit.isPrimaryThread()) {
                return task.call();
            }
            FutureTask<AjaxResult> future = new FutureTask<>(task);
            Bukkit.getScheduler().runTask(plugin, future);
            return future.get(20L, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            plugin.getLogger().log(Level.WARNING, "玩家门户请求被中断", e);
        } catch (TimeoutException e) {
            plugin.getLogger().warning("玩家门户操作主线程响应超时");
        } catch (ExecutionException e) {
            plugin.getLogger().log(Level.WARNING, "玩家门户业务执行异常: "
                    + (e.getCause() == null ? e.getMessage() : e.getCause().getMessage()),
                    e.getCause() == null ? e : e.getCause());
        } catch (Throwable t) {
            plugin.getLogger().log(Level.WARNING, "玩家门户请求异常: " + t.getMessage(), t);
        }
        return AjaxResult.error(msg("web.portal.busy", "服务器繁忙或操作超时，请稍后重试"));
    }

    /** 解析当前登录玩家 UUID（主线程内调用：在线玩家取真实 UUID，离线按名解析）。 */
    private UUID resolveUuid(String playerName) {
        if (playerName == null || playerName.trim().isEmpty()) {
            return null;
        }
        Player online = Bukkit.getPlayerExact(playerName);
        if (online != null) {
            return online.getUniqueId();
        }
        return Bukkit.getOfflinePlayer(playerName).getUniqueId();
    }

    /** 要求登录凭证带玩家名（否则返回 null，由调用方给出 401）。 */
    private String requirePlayerName(ApiRequestContext ctx) {
        if (ctx == null) {
            return null;
        }
        String name = ctx.getPlayerName();
        return (name == null || name.trim().isEmpty()) ? null : name;
    }

    /**
     * 要求玩家当前在线（用于创建 / 申请 / 加入 / 审批 / 退队等涉及事件与经济扣费的写操作）。
     */
    private Player requireOnlinePlayer(ApiRequestContext ctx) {
        String name = requirePlayerName(ctx);
        if (name == null) {
            return null;
        }
        return Bukkit.getPlayerExact(name);
    }

    // ================================================================
    //  查询接口
    // ================================================================

    @Override
    public AjaxResult overview(ApiRequestContext ctx) {
        return callOnMain(() -> {
            String name = requirePlayerName(ctx);
            if (name == null) {
                return AjaxResult.unauthorized(msg("web.portal.not-logged-in", "请先登录后再操作"));
            }
            UUID uuid = resolveUuid(name);
            Player online = Bukkit.getPlayerExact(name);

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("playerName", name);
            data.put("uuid", uuid.toString());
            data.put("online", online != null);

            UUID myTeamId = plugin.getTeamManager().getPlayerTeamId(uuid);
            Team team = myTeamId == null ? null : loadTeam(myTeamId);
            if (team != null && team.isDisbanded()) {
                team = null;
            }

            boolean canApprove = false;
            boolean canLeave = false;
            if (team != null && online != null) {
                canApprove = plugin.getPermissionManager().can(online, team, TeamAction.APPROVE);
                canLeave = plugin.getPermissionManager().can(online, team, TeamAction.LEAVE);
            }

            data.put("hasTeam", team != null);
            data.put("teamId", team != null ? team.getId().toString() : "");
            data.put("team", team != null ? buildDetail(team) : null);
            data.put("isLeader", team != null && team.isLeader(uuid));
            data.put("canApprove", canApprove);
            data.put("canLeave", canLeave);
            data.put("canCreate", online != null && online.hasPermission(Permissions.CREATE));
            data.put("canJoin", online != null && online.hasPermission(Permissions.JOIN));
            data.put("teamApplications", canApprove && team != null
                    ? toApplicationList(plugin.getApplicationManager().getApplications(team.getId()))
                    : new ArrayList<ApplicationVO>());
            data.put("myApplications", buildMyApplications(uuid));
            return AjaxResult.success(data);
        });
    }

    @Override
    public AjaxResult teams(String keyword, Integer pageNum, Integer pageSize, ApiRequestContext ctx) {
        return callOnMain(() -> {
            String name = requirePlayerName(ctx);
            UUID uuid = name == null ? null : resolveUuid(name);
            UUID myTeamId = uuid == null ? null : plugin.getTeamManager().getPlayerTeamId(uuid);

            Set<UUID> appliedIds = new HashSet<>();
            if (uuid != null) {
                for (JoinApplication app : plugin.getApplicationManager().getMyApplications(uuid)) {
                    appliedIds.add(app.getTeamId());
                }
            }

            String kw = keyword == null ? "" : keyword.trim().toLowerCase();
            List<PlayerTeamItemVO> all = new ArrayList<>();
            for (Map.Entry<UUID, String> entry : plugin.getTeamManager().getTeamNameIndex().entrySet()) {
                UUID id = entry.getKey();
                String indexName = entry.getValue();
                Team team = loadTeam(id);
                if (team == null || team.isDisbanded()) {
                    continue;
                }
                String teamName = team.getName() != null ? team.getName() : indexName;
                String leaderName = team.getLeaderName();
                if (!kw.isEmpty()) {
                    boolean hitName = teamName != null && teamName.toLowerCase().contains(kw);
                    boolean hitLeader = leaderName != null && leaderName.toLowerCase().contains(kw);
                    if (!hitName && !hitLeader) {
                        continue;
                    }
                }
                PlayerTeamItemVO item = new PlayerTeamItemVO();
                item.setId(team.getId().toString());
                item.setName(teamName);
                item.setLeaderName(leaderName);
                item.setSize(team.getSize());
                item.setOnlineCount(team.getOnlineCount());
                item.setMaxSize(plugin.getTeamManager().getMaxSize(team));
                item.setOpen(team.getSettings().isOpen());
                item.setHasPassword(team.getSettings().hasPassword());
                item.setHasCost(team.getSettings().hasEconomyCost());
                item.setCost(team.getSettings().getEconomyCost());
                item.setTag(team.getSettings().getTag());
                item.setNotice(team.getSettings().getNotice());
                item.setBuffCount(plugin.getTeamBuffManager().getBuffs(team.getId()).size());
                item.setPendingCount(plugin.getApplicationManager().countApplications(team.getId()));
                item.setCreatedAtText(TeamVoAssembler.formatTime(team.getCreatedAt()));
                item.setApplied(appliedIds.contains(team.getId()));
                item.setMine(myTeamId != null && myTeamId.equals(team.getId()));
                all.add(item);
            }

            int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
            int ps = pageSize == null || pageSize < 1 ? 12 : Math.min(pageSize, MAX_PAGE_SIZE);
            int total = all.size();
            int from = Math.min((pn - 1) * ps, total);
            int to = Math.min(from + ps, total);
            List<PlayerTeamItemVO> pageList = new ArrayList<>(all.subList(from, to));

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("list", pageList);
            data.put("total", total);
            data.put("pageNum", pn);
            data.put("pageSize", ps);
            return AjaxResult.success(data);
        });
    }

    @Override
    public AjaxResult teamDetail(String id, ApiRequestContext ctx) {
        return callOnMain(() -> {
            String name = requirePlayerName(ctx);
            UUID uuid = name == null ? null : resolveUuid(name);
            Team team = loadTeam(parseUuid(id));
            if (team == null || team.isDisbanded()) {
                return AjaxResult.error(msg("web.portal.team-not-found", "队伍不存在"));
            }
            Player online = name == null ? null : Bukkit.getPlayerExact(name);
            boolean applied = uuid != null && hasMyApplication(uuid, team.getId());
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("team", buildDetail(team));
            data.put("mine", uuid != null && team.hasMember(uuid));
            data.put("applied", applied);
            data.put("isLeader", uuid != null && team.isLeader(uuid));
            data.put("canApprove", online != null && plugin.getPermissionManager().can(online, team, TeamAction.APPROVE));
            data.put("canLeave", online != null && plugin.getPermissionManager().can(online, team, TeamAction.LEAVE));
            data.put("online", online != null);
            return AjaxResult.success(data);
        });
    }

    @Override
    public AjaxResult myApplications(ApiRequestContext ctx) {
        return callOnMain(() -> {
            String name = requirePlayerName(ctx);
            if (name == null) {
                return AjaxResult.unauthorized(msg("web.portal.not-logged-in", "请先登录后再操作"));
            }
            UUID uuid = resolveUuid(name);
            return AjaxResult.success(buildMyApplications(uuid));
        });
    }

    @Override
    public AjaxResult pendingApplications(ApiRequestContext ctx) {
        return callOnMain(() -> {
            Player player = requireOnlinePlayer(ctx);
            if (player == null) {
                return requirePlayerName(ctx) == null
                        ? AjaxResult.unauthorized(msg("web.portal.not-logged-in", "请先登录后再操作"))
                        : AjaxResult.error(msg("web.portal.online-required", "请先在服务器内上线后再执行此操作"));
            }
            Team team = myTeam(player.getUniqueId());
            if (team == null) {
                return AjaxResult.error(msg("web.portal.not-in-team", "你当前不在任何队伍中"));
            }
            if (!plugin.getPermissionManager().can(player, team, TeamAction.APPROVE)) {
                return AjaxResult.error(msg("web.portal.no-approve-permission", "你没有审批本队申请的权限"));
            }
            return AjaxResult.success(toApplicationList(
                    plugin.getApplicationManager().getApplications(team.getId())));
        });
    }

    // ================================================================
    //  创建 / 加入 / 申请 / 撤回
    // ================================================================

    @Override
    public AjaxResult create(PlayerCreateDTO dto, ApiRequestContext ctx) {
        return callOnMain(() -> {
            Player player = requireOnlinePlayer(ctx);
            if (player == null) {
                return requirePlayerName(ctx) == null
                        ? AjaxResult.unauthorized(msg("web.portal.not-logged-in", "请先登录后再操作"))
                        : AjaxResult.error(msg("web.portal.online-required", "请先在服务器内上线后再执行此操作"));
            }
            if (!player.hasPermission(Permissions.CREATE)) {
                return AjaxResult.error(msg("web.portal.no-action-permission", "你没有创建队伍的权限"));
            }
            String name = dto == null || dto.getName() == null ? "" : dto.getName().trim();
            if (name.isEmpty()) {
                return AjaxResult.error(msg("web.portal.create-name-required", "请输入队伍名称"));
            }
            if (plugin.getTeamManager().hasTeam(player.getUniqueId())) {
                String current = currentTeamName(player.getUniqueId());
                return AjaxResult.error(msg("web.portal.already-in-team", "你已经在队伍「{0}」中", current));
            }
            if (!plugin.getPermissionManager().canBypass(player)) {
                int remaining = plugin.getCooldownManager().getRemaining(CooldownManager.CREATE, player.getUniqueId());
                if (remaining > 0) {
                    return AjaxResult.error(msg("web.portal.create-cooldown", "创建队伍冷却中，请 {0} 秒后再试", remaining));
                }
            }
            NameValidator.Result result = plugin.getNameValidator().validateTeamName(name, null);
            if (!result.isValid()) {
                String detail = plugin.getMessageManager().get(result.getMessageKey(), result.getArgs());
                String cleanDetail = clean(detail);
                return AjaxResult.error(cleanDetail.isEmpty()
                        ? msg("web.team.name-invalid", "队伍名不合法")
                        : cleanDetail);
            }

            Team team = plugin.getTeamManager().createTeam(name, player);
            if (team == null) {
                return AjaxResult.error(msg("web.portal.create-cancelled", "创建队伍被取消（可能被其他插件规则拦截）"));
            }
            plugin.getCooldownManager().set(CooldownManager.CREATE, player.getUniqueId(),
                    plugin.getConfigManager().getCreateCooldown());
            log(player.getName(), "web.portal.log-create", "创建队伍 {0}", ctx, team.getName());
            TeamDetailVO detail = buildDetail(team);
            return AjaxResult.success(
                    msg("web.portal.create-success", "队伍「{0}」创建成功", team.getName()), detail);
        });
    }

    @Override
    public AjaxResult apply(PlayerApplyDTO dto, ApiRequestContext ctx) {
        return callOnMain(() -> {
            Player player = requireOnlinePlayer(ctx);
            if (player == null) {
                return requirePlayerName(ctx) == null
                        ? AjaxResult.unauthorized(msg("web.portal.not-logged-in", "请先登录后再操作"))
                        : AjaxResult.error(msg("web.portal.online-required", "请先在服务器内上线后再执行此操作"));
            }
            if (!player.hasPermission(Permissions.JOIN)) {
                return AjaxResult.error(msg("web.portal.no-action-permission", "你没有加入队伍的权限"));
            }
            Team team = loadTeam(dto == null ? null : parseUuid(dto.getTeamId()));
            if (team == null || team.isDisbanded()) {
                return AjaxResult.error(msg("web.portal.team-not-found", "队伍不存在"));
            }
            if (plugin.getTeamManager().hasTeam(player.getUniqueId())) {
                String current = currentTeamName(player.getUniqueId());
                return AjaxResult.error(msg("web.portal.already-in-team", "你已经在队伍「{0}」中", current));
            }
            if (plugin.getTeamManager().isFull(team)) {
                return AjaxResult.error(msg("web.portal.apply-team-full",
                        "队伍「{0}」人数已满（{1}/{2}）", team.getName(), team.getSize(),
                        plugin.getTeamManager().getMaxSize(team)));
            }
            String message = dto.getMessage() == null ? "" : dto.getMessage().trim();
            if (message.length() > MAX_APPLY_MESSAGE_LEN) {
                message = message.substring(0, MAX_APPLY_MESSAGE_LEN);
            }
            long expireMillis = plugin.getConfigManager().getApplicationExpireSeconds() * 1000L;
            JoinApplication application = plugin.getApplicationManager()
                    .submit(team, player, message, expireMillis);
            if (application == null) {
                return AjaxResult.error(msg("web.portal.apply-already-submitted",
                        "你已提交过该队伍的申请，请勿重复提交"));
            }

            // 与 ApplySub 一致：通知队伍内有审批权限的在线成员
            for (Player member : team.getOnlinePlayers()) {
                if (plugin.getPermissionManager().can(member, team, TeamAction.APPROVE)) {
                    plugin.getMessageManager().send(member, "soyslinkteam.apply.notify-leader",
                            player.getName(), team.getName(), label());
                }
            }
            log(player.getName(), "web.portal.log-apply", "申请加入队伍 {0}", ctx, team.getName());
            return AjaxResult.success(msg("web.portal.apply-success",
                    "已向队伍「{0}」提交入队申请", team.getName()));
        });
    }

    @Override
    public AjaxResult join(PlayerJoinDTO dto, ApiRequestContext ctx) {
        return callOnMain(() -> {
            Player player = requireOnlinePlayer(ctx);
            if (player == null) {
                return requirePlayerName(ctx) == null
                        ? AjaxResult.unauthorized(msg("web.portal.not-logged-in", "请先登录后再操作"))
                        : AjaxResult.error(msg("web.portal.online-required", "请先在服务器内上线后再执行此操作"));
            }
            if (!player.hasPermission(Permissions.JOIN)) {
                return AjaxResult.error(msg("web.portal.no-action-permission", "你没有加入队伍的权限"));
            }
            Team team = loadTeam(dto == null ? null : parseUuid(dto.getTeamId()));
            if (team == null || team.isDisbanded()) {
                return AjaxResult.error(msg("web.portal.team-not-found", "队伍不存在"));
            }
            String password = dto.getPassword();
            JoinContext joinContext = JoinContext.of(player, team,
                    password == null || password.trim().isEmpty() ? null : password.trim(), label());
            JoinResult result = plugin.getJoinMethodRegistry().tryJoin(joinContext);
            if (result.isSuccess()) {
                log(player.getName(), "web.portal.log-join", "加入队伍 {0}", ctx, team.getName());
                return AjaxResult.success(msg("web.portal.join-success",
                        "已成功加入队伍「{0}」", team.getName()));
            }
            if (result.getMessageKey() != null) {
                String reason = clean(plugin.getMessageManager().get(result.getMessageKey(), result.getArgs()));
                if (!reason.isEmpty()) {
                    return AjaxResult.error(reason);
                }
            }
            return AjaxResult.error(msg("web.portal.join-failed", "暂时无法加入该队伍"));
        });
    }

    @Override
    public AjaxResult cancelApplication(String teamId, ApiRequestContext ctx) {
        return callOnMain(() -> {
            String name = requirePlayerName(ctx);
            if (name == null) {
                return AjaxResult.unauthorized(msg("web.portal.not-logged-in", "请先登录后再操作"));
            }
            UUID uuid = resolveUuid(name);
            UUID targetTeam = parseUuid(teamId);
            if (targetTeam == null) {
                return AjaxResult.error(msg("web.portal.bad-params", "参数不完整或格式不正确"));
            }
            boolean ok = plugin.getApplicationManager().cancel(targetTeam, uuid);
            if (!ok) {
                return AjaxResult.error(msg("web.portal.cancel-none", "未找到该申请的待处理记录"));
            }
            String tName = plugin.getTeamManager().getTeamNameIndex().get(targetTeam);
            log(name, "web.portal.log-cancel-apply", "撤回对队伍 {0} 的申请", ctx,
                    tName == null ? targetTeam.toString() : tName);
            return AjaxResult.success(msg("web.portal.cancel-success", "已撤回入队申请"));
        });
    }

    // ================================================================
    //  队长审批与退队
    // ================================================================

    @Override
    public AjaxResult approve(ApproveDTO dto, ApiRequestContext ctx) {
        return callOnMain(() -> {
            Player player = requireOnlinePlayer(ctx);
            if (player == null) {
                return requirePlayerName(ctx) == null
                        ? AjaxResult.unauthorized(msg("web.portal.not-logged-in", "请先登录后再操作"))
                        : AjaxResult.error(msg("web.portal.online-required", "请先在服务器内上线后再执行此操作"));
            }
            UUID myTeamId = plugin.getTeamManager().getPlayerTeamId(player.getUniqueId());
            Team team = myTeamId == null ? null : loadTeam(myTeamId);
            if (team == null) {
                return AjaxResult.error(msg("web.portal.not-in-team", "你当前不在任何队伍中"));
            }
            if (!plugin.getPermissionManager().can(player, team, TeamAction.APPROVE)) {
                return AjaxResult.error(msg("web.portal.no-approve-permission", "你没有审批本队申请的权限"));
            }
            UUID applicantId = dto == null ? null : parseUuid(dto.getPlayerId());
            if (applicantId == null) {
                return AjaxResult.error(msg("web.portal.bad-params", "参数不完整或格式不正确"));
            }
            String applicantName = resolveName(applicantId);

            ApplicationManager.ApproveResult result =
                    plugin.getApplicationManager().approve(myTeamId, applicantId);
            String okMsg;
            switch (result) {
                case SUCCESS:
                    okMsg = msg("web.portal.approve-success", "已批准 {0} 加入队伍", applicantName);
                    log(player.getName(), "web.portal.log-approve", "批准 {0} 加入队伍", ctx, applicantName);
                    return AjaxResult.success(okMsg);
                case NOT_FOUND:
                    return AjaxResult.error(msg("web.portal.approve-not-found", "未找到该玩家的入队申请"));
                case ALREADY_PROCESSED:
                    return AjaxResult.error(msg("web.portal.approve-already", "该申请已被处理"));
                case APPLICANT_OFFLINE:
                    return AjaxResult.error(msg("web.portal.approve-offline", "申请人当前不在线，无法批准入队"));
                case ALREADY_IN_TEAM:
                    return AjaxResult.error(msg("web.portal.approve-in-team", "申请人已加入其它队伍"));
                case TEAM_FULL:
                    return AjaxResult.error(msg("web.portal.approve-full", "队伍人数已满，无法批准新成员"));
                default:
                    return AjaxResult.error(msg("web.portal.approve-error", "审批失败，请稍后重试"));
            }
        });
    }

    @Override
    public AjaxResult reject(DenyDTO dto, ApiRequestContext ctx) {
        return callOnMain(() -> {
            Player player = requireOnlinePlayer(ctx);
            if (player == null) {
                return requirePlayerName(ctx) == null
                        ? AjaxResult.unauthorized(msg("web.portal.not-logged-in", "请先登录后再操作"))
                        : AjaxResult.error(msg("web.portal.online-required", "请先在服务器内上线后再执行此操作"));
            }
            UUID myTeamId = plugin.getTeamManager().getPlayerTeamId(player.getUniqueId());
            Team team = myTeamId == null ? null : loadTeam(myTeamId);
            if (team == null) {
                return AjaxResult.error(msg("web.portal.not-in-team", "你当前不在任何队伍中"));
            }
            if (!plugin.getPermissionManager().can(player, team, TeamAction.APPROVE)) {
                return AjaxResult.error(msg("web.portal.no-approve-permission", "你没有审批本队申请的权限"));
            }
            UUID applicantId = dto == null ? null : parseUuid(dto.getPlayerId());
            if (applicantId == null) {
                return AjaxResult.error(msg("web.portal.bad-params", "参数不完整或格式不正确"));
            }
            String applicantName = resolveName(applicantId);
            String reason = dto.getReason() == null ? "" : dto.getReason().trim();
            if (reason.length() > MAX_APPLY_MESSAGE_LEN) {
                reason = reason.substring(0, MAX_APPLY_MESSAGE_LEN);
            }

            ApplicationManager.ApproveResult result =
                    plugin.getApplicationManager().deny(myTeamId, applicantId, reason);
            switch (result) {
                case SUCCESS:
                    log(player.getName(), "web.portal.log-reject", "拒绝 {0} 的入队申请{1}", ctx,
                            applicantName, reason.isEmpty() ? "" : "：" + reason);
                    return AjaxResult.success(msg("web.portal.reject-success", "已拒绝 {0} 的入队申请", applicantName));
                case NOT_FOUND:
                    return AjaxResult.error(msg("web.portal.approve-not-found", "未找到该玩家的入队申请"));
                case ALREADY_PROCESSED:
                    return AjaxResult.error(msg("web.portal.approve-already", "该申请已被处理"));
                default:
                    return AjaxResult.error(msg("web.portal.approve-error", "审批失败，请稍后重试"));
            }
        });
    }

    /**
     * 退出当前队伍：逻辑严格对齐 LeaveSub（TeamAction.LEAVE 校验、队长退出策略、
     * PlayerLeaveTeamEvent / TeamTransferEvent、继任者转让、重进冷却与队内广播）。
     */
    @Override
    public AjaxResult leave(ApiRequestContext ctx) {
        return callOnMain(() -> {
            Player player = requireOnlinePlayer(ctx);
            if (player == null) {
                return requirePlayerName(ctx) == null
                        ? AjaxResult.unauthorized(msg("web.portal.not-logged-in", "请先登录后再操作"))
                        : AjaxResult.error(msg("web.portal.online-required", "请先在服务器内上线后再执行此操作"));
            }
            UUID teamId = plugin.getTeamManager().getPlayerTeamId(player.getUniqueId());
            Team team = teamId == null ? null : loadTeam(teamId);
            if (team == null) {
                return AjaxResult.error(msg("web.portal.not-in-team", "你当前不在任何队伍中"));
            }
            if (!plugin.getPermissionManager().can(player, team, TeamAction.LEAVE)) {
                return AjaxResult.error(msg("web.portal.leave-no-permission", "你当前没有退出队伍的权限"));
            }

            String teamName = team.getName();
            if (!team.isLeader(player.getUniqueId())) {
                PlayerLeaveTeamEvent leaveEvent = new PlayerLeaveTeamEvent(
                        team, player, PlayerLeaveTeamEvent.Reason.VOLUNTARY, player);
                Bukkit.getPluginManager().callEvent(leaveEvent);
                if (leaveEvent.isCancelled()) {
                    return AjaxResult.error(msg("web.portal.leave-cancelled", "退出队伍操作被取消"));
                }
                plugin.getTeamManager().removeMember(team, player.getUniqueId());
                applyRejoinCooldown(player);
                team.broadcast(plugin.getMessageManager().get("soyslinkteam.member.leave-broadcast",
                        player.getName(), team.getSize(), plugin.getTeamManager().getMaxSize(team)));
                plugin.getMessageManager().send(player, "soyslinkteam.member.leave-success", teamName);
                log(player.getName(), "web.portal.log-leave", "退出队伍 {0}", ctx, teamName);
                return AjaxResult.success(msg("web.portal.leave-success", "你已退出队伍「{0}」", teamName));
            }

            // 队长退出：按配置 DENY / DISBAND / TRANSFER（与 LeaveSub 完全一致）
            String action = plugin.getConfigManager().getLeaderQuitAction();
            if ("DENY".equals(action)) {
                plugin.getMessageManager().send(player, "soyslinkteam.member.leave-leader-denied", label());
                return AjaxResult.error(msg("web.portal.leave-leader-denied",
                        "你是队伍队长，当前规则禁止队长直接退出，请先转让队长或解散队伍"));
            }

            if ("DISBAND".equals(action)) {
                if (!plugin.getTeamManager().disbandTeam(team, player)) {
                    return AjaxResult.error(msg("web.portal.leave-cancelled", "退出队伍操作被取消"));
                }
                team.broadcast(plugin.getMessageManager().get("soyslinkteam.team.disband.broadcast",
                        teamName, player.getName()));
                plugin.getInviteManager().removeByTeam(team.getId());
                applyRejoinCooldown(player);
                plugin.getMessageManager().send(player, "soyslinkteam.member.leave-leader-disbanded");
                log(player.getName(), "web.portal.log-leave", "退出队伍 {0}", ctx, teamName);
                return AjaxResult.success(msg("web.portal.leave-leader-disbanded", "你已退出队伍，队伍随之解散"));
            }

            TeamMember successor = team.pickSuccessor(player.getUniqueId());
            if (successor == null) {
                if (!plugin.getTeamManager().disbandTeam(team, player)) {
                    return AjaxResult.error(msg("web.portal.leave-cancelled", "退出队伍操作被取消"));
                }
                plugin.getInviteManager().removeByTeam(team.getId());
                applyRejoinCooldown(player);
                plugin.getMessageManager().send(player, "soyslinkteam.member.leave-leader-disbanded");
                log(player.getName(), "web.portal.log-leave", "退出队伍 {0}", ctx, teamName);
                return AjaxResult.success(msg("web.portal.leave-leader-disbanded", "你已退出队伍，队伍随之解散"));
            }

            PlayerLeaveTeamEvent leaveEvent = new PlayerLeaveTeamEvent(
                    team, player, PlayerLeaveTeamEvent.Reason.TRANSFER, player);
            Bukkit.getPluginManager().callEvent(leaveEvent);
            if (leaveEvent.isCancelled()) {
                return AjaxResult.error(msg("web.portal.leave-cancelled", "退出队伍操作被取消"));
            }
            TeamTransferEvent transferEvent = new TeamTransferEvent(
                    team, player, successor.getPlayer(), player);
            Bukkit.getPluginManager().callEvent(transferEvent);
            if (transferEvent.isCancelled()) {
                return AjaxResult.error(msg("web.portal.leave-cancelled", "退出队伍操作被取消"));
            }

            plugin.getTeamManager().removeMember(team, player.getUniqueId());
            team.transferLeader(successor.getUuid());
            plugin.getTeamManager().save(team);
            applyRejoinCooldown(player);

            team.broadcast(plugin.getMessageManager().get("soyslinkteam.member.leave-broadcast",
                    player.getName(), team.getSize(), plugin.getTeamManager().getMaxSize(team)));
            team.broadcast(plugin.getMessageManager().get("soyslinkteam.member.transfer.broadcast",
                    successor.getName()));
            Player newLeader = successor.getPlayer();
            if (newLeader != null && newLeader.isOnline()) {
                plugin.getMessageManager().send(newLeader, "soyslinkteam.member.transfer.received", teamName);
            }
            plugin.getMessageManager().send(player, "soyslinkteam.member.leave-leader-transferred", successor.getName());
            log(player.getName(), "web.portal.log-leave", "退出队伍 {0}", ctx, teamName);
            return AjaxResult.success(msg("web.portal.leave-leader-transferred",
                    "你已退出队伍，队长已移交给 {0}", successor.getName()));
        });
    }

    // ================================================================
    //  内部辅助
    // ================================================================

    private Team loadTeam(UUID teamId) {
        if (teamId == null) {
            return null;
        }
        Team loaded = plugin.getTeamManager().getLoadedTeam(teamId);
        if (loaded != null) {
            return loaded;
        }
        try {
            Team team = plugin.getStorageManager().loadTeam(teamId);
            if (team != null) {
                plugin.getTeamManager().activate(team);
            }
            return team;
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "加载队伍失败 " + teamId + ": " + e.getMessage(), e);
            return null;
        }
    }

    private Team myTeam(UUID playerUuid) {
        UUID teamId = plugin.getTeamManager().getPlayerTeamId(playerUuid);
        return teamId == null ? null : loadTeam(teamId);
    }

    private String currentTeamName(UUID playerUuid) {
        UUID teamId = plugin.getTeamManager().getPlayerTeamId(playerUuid);
        String name = teamId == null ? null : plugin.getTeamManager().getTeamNameIndex().get(teamId);
        return name == null ? msg("web.portal.unknown-team", "当前队伍") : name;
    }

    private String resolveName(UUID uuid) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null && online.getName() != null) {
            return online.getName();
        }
        String offline = Bukkit.getOfflinePlayer(uuid).getName();
        return offline == null ? uuid.toString().substring(0, 8) : offline;
    }

    private TeamDetailVO buildDetail(Team team) {
        int maxSize = plugin.getTeamManager().getMaxSize(team);
        List<TeamBuff> buffs = new ArrayList<>(plugin.getTeamBuffManager().getBuffs(team.getId()));
        return TeamVoAssembler.toDetail(team, maxSize, buffs);
    }

    private List<ApplicationVO> toApplicationList(List<JoinApplication> apps) {
        List<ApplicationVO> out = new ArrayList<>();
        if (apps != null) {
            for (JoinApplication app : apps) {
                out.add(TeamVoAssembler.toApplication(app));
            }
        }
        return out;
    }

    private List<ApplicationVO> buildMyApplications(UUID uuid) {
        if (uuid == null) {
            return new ArrayList<>();
        }
        return toApplicationList(plugin.getApplicationManager().getMyApplications(uuid));
    }

    private boolean hasMyApplication(UUID uuid, UUID teamId) {
        for (JoinApplication app : plugin.getApplicationManager().getMyApplications(uuid)) {
            if (teamId.equals(app.getTeamId())) {
                return true;
            }
        }
        return false;
    }

    private void applyRejoinCooldown(Player player) {
        if (plugin.getPermissionManager().canBypass(player)) {
            return;
        }
        plugin.getCooldownManager().set(CooldownManager.REJOIN, player.getUniqueId(),
                plugin.getConfigManager().getRejoinCooldown());
    }

    private void log(String operator, String detailKey, String detailFallback,
                     ApiRequestContext ctx, Object... args) {
        if (integration == null || integration.getLogManager() == null) {
            return;
        }
        String action = msg("web.portal.log-action", "玩家门户");
        String detail = msg(detailKey, detailFallback, args);
        integration.getLogManager().info(operator, action, detail, ctx == null ? null : ctx.getIp());
    }

    private static UUID parseUuid(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(text.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
