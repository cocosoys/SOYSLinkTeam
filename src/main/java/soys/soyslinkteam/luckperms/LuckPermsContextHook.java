package soys.soyslinkteam.luckperms;

import org.bukkit.entity.Player;
import soys.soyslinkteam.SOYSLinkTeam;
import soys.soyslinkteam.team.Team;
import soys.soyslinkteam.team.TeamMember;

/**
 * LuckPerms 上下文注入钩子（软依赖）。
 * <p>向 LuckPerms 注入两个上下文变量，使权限节点可以按队伍/角色生效：</p>
 * <ul>
 *   <li>{@code soyslinkteam_team} - 玩家所在队伍名称（无队伍时不注入）</li>
 *   <li>{@code soyslinkteam_role} - 玩家在队伍中的角色（leader / admin / member）</li>
 * </ul>
 * <p>使用示例（LuckPerms 权限）：</p>
 * <pre>
 *   lp group vip permission set essentials.fly true context=soyslinkteam_role:leader
 * </pre>
 * <p>LuckPerms 未安装时本钩子自动停用，不影响插件其它功能。</p>
 *
 * <p><b>实现约束</b>：本类自身（含字段与方法签名）不得出现任何 {@code net.luckperms.*} 类型。
 * 所有 LuckPerms API 引用都隔离在内部类 {@link ContextBridge} 中，只在 try 块内实例化。
 * 否则缺少 LuckPerms 时，JVM 在 {@code new} 阶段的链接校验就会抛
 * {@code NoClassDefFoundError}，导致整个 onEnable 中断——这不是"降级"，而是"插件起不来"。</p>
 */
public class LuckPermsContextHook {

    private final SOYSLinkTeam plugin;
    private ContextBridge bridge;
    private boolean active = false;

    public LuckPermsContextHook(SOYSLinkTeam plugin) {
        this.plugin = plugin;
    }

    /**
     * 检测 LuckPerms 并注册上下文计算器。
     * @return true 表示成功注册，false 表示 LuckPerms 不可用（功能停用）
     */
    public boolean initialize() {
        ContextBridge created;
        try {
            created = new ContextBridge(plugin);
        } catch (Throwable t) {
            // 含 NoClassDefFoundError：LuckPerms 未安装或版本不兼容
            plugin.getLogger().info("未检测到 LuckPerms，队伍上下文注入功能已停用（不影响其它功能）。");
            return false;
        }
        try {
            if (!created.register()) {
                return false;
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("注册 LuckPerms 上下文计算器失败: " + t.getMessage());
            return false;
        }
        this.bridge = created;
        this.active = true;
        return true;
    }

    /**
     * 注销上下文计算器。
     */
    public void shutdown() {
        if (bridge != null) {
            bridge.unregister();
            bridge = null;
        }
        this.active = false;
    }

    public boolean isActive() {
        return active;
    }

    /**
     * LuckPerms API 隔离层：唯一允许出现 {@code net.luckperms.*} 类型的地方。
     */
    private static final class ContextBridge {

        private final SOYSLinkTeam plugin;
        private final net.luckperms.api.LuckPerms luckPerms;
        private final net.luckperms.api.context.ContextCalculator<Player> calculator;

        ContextBridge(SOYSLinkTeam plugin) {
            this.plugin = plugin;
            // LuckPermsProvider.get() 在插件未安装时抛 IllegalStateException
            this.luckPerms = net.luckperms.api.LuckPermsProvider.get();
            this.calculator = new net.luckperms.api.context.ContextCalculator<Player>() {
                @Override
                public void calculate(Player target, net.luckperms.api.context.ContextConsumer consumer) {
                    if (target == null || !target.isOnline()) {
                        return;
                    }
                    Team team = plugin.getTeamManager().getLoadedPlayerTeam(target.getUniqueId());
                    if (team == null) {
                        return;
                    }
                    // 注入队伍名称上下文
                    consumer.accept("soyslinkteam_team", team.getName().toLowerCase());

                    // 注入角色上下文
                    TeamMember member = team.getMember(target.getUniqueId());
                    if (member != null && member.getRole() != null) {
                        consumer.accept("soyslinkteam_role", member.getRole().name().toLowerCase());
                    }
                }
            };
        }

        boolean register() {
            luckPerms.getContextManager().registerCalculator(calculator);
            plugin.getLogger().info("LuckPerms 上下文注入已启用（soyslinkteam_team / soyslinkteam_role）。");
            return true;
        }

        void unregister() {
            try {
                luckPerms.getContextManager().unregisterCalculator(calculator);
            } catch (Throwable ignored) {
                // 关闭时忽略异常
            }
        }
    }
}
