package soys.soyslinkteam.web;

import soys.soyslinkteam.util.Constants;
import com.github.cocosoys.mc.soyshttpovermc.HttpOverMcPlugin;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import soys.soyslinkteam.SOYSLinkTeam;

/**
 * SOYSHTTPOverMC / MCERP 接入器（两套注册分开挂载）。
 *
 * <ul>
 *   <li>{@link TeamWebExpansion}：只要服务器装有 SOYSHTTPOverMC 就注册——端点
 *       {@code /api/plugins/SOYSLinkTeam/*} + 前端 dist {@code /web/plugins/SOYSLinkTeam/*}，
 *       <b>不依赖 MCERP</b>；</li>
 *   <li>{@link TeamErpExpansion}：仅当 MCERP 已启用时额外注册，只登记门户模块与菜单
 *       （identifier {@code SOYSLinkTeam-ERP}），不注册端点、不托管页面。</li>
 * </ul>
 *
 * <p>两者都必须在禁用时显式反注册：宿主的 {@code ApiLifecycleListener} 只会按 owner 清理
 * 端点与页面，不会清理 {@code SoysExpansion.REGISTERED} 与 MCERP 的 {@code ErpRegistry}——
 * 遗漏会在门户里留下指向 404 页面的死菜单。</p>
 *
 * <p>SOYSHTTPOverMC 未安装时仅初始化操作日志缓冲，网页功能静默停用，
 * 不影响游戏内队伍功能。</p>
 */
public class WebIntegration {

    private final SOYSLinkTeam plugin;
    private WebLogManager logManager;
    private TeamWebExpansion webExpansion;
    private TeamErpExpansion erpExpansion;
    private boolean hooked;

    public WebIntegration(SOYSLinkTeam plugin) {
        this.plugin = plugin;
    }

    /**
     * 初始化日志缓冲并挂载网页管理（先 Web，后 ERP）。应在队伍 / 存储等核心管理器就绪后调用。
     */
    public void hook() {
        this.logManager = new WebLogManager();
        this.logManager.setCapacity(plugin.getConfigManager().getWebLogCapacity());

        Plugin httpPlugin = Bukkit.getPluginManager().getPlugin(Constants.HOST_PLUGIN);
        if (!(httpPlugin instanceof HttpOverMcPlugin) || !httpPlugin.isEnabled()) {
            plugin.getLogger().info("未检测到 " + Constants.HOST_PLUGIN + "，网页管理功能停用。");
            return;
        }
        try {
            TeamWebExpansion expansion = new TeamWebExpansion(this);
            if (!expansion.register()) {
                plugin.getLogger().warning("网页扩展注册失败（identifier 冲突 / bootstrap 未就绪）");
                return;
            }
            this.webExpansion = expansion;
            this.hooked = true;
            plugin.getLogger().info("已挂载队伍网页：/web/plugins/" + plugin.getName() + "/");
        } catch (Throwable t) {
            plugin.getLogger().warning("挂载网页管理失败: " + t.getMessage());
            return;
        }
        registerErpExpansion();
    }

    /**
     * 注册 MCERP 门户模块（未装 MCERP 时静默跳过；网页功能不受影响）。
     *
     * <p>注意：本方法内对 {@link TeamErpExpansion} 的首次主动引用才会触发其父类
     * {@code McerpExpansion} 的类解析，故 {@code isPluginEnabled("MCERP")} 前置守卫
     * 可保证未安装 MCERP 时不出现 {@code NoClassDefFoundError}。</p>
     */
    private void registerErpExpansion() {
        if (erpExpansion != null) {
            return;
        }
        if (!Bukkit.getPluginManager().isPluginEnabled(Constants.ERP_PLUGIN)) {
            plugin.getLogger().info("未检测到 " + Constants.ERP_PLUGIN + "，ERP 门户模块未登记（网页功能照常）。");
            return;
        }
        try {
            TeamErpExpansion expansion = new TeamErpExpansion(this);
            if (!expansion.register()) {
                plugin.getLogger().warning("ERP 门户模块注册失败（identifier 冲突 / bootstrap 未就绪）");
                return;
            }
            this.erpExpansion = expansion;
            plugin.getLogger().info("已登记 ERP 门户模块: " + TeamErpExpansion.IDENTIFIER);
        } catch (Throwable t) {
            plugin.getLogger().warning("登记 ERP 门户模块失败: " + t.getMessage());
        }
    }

    /**
     * 关闭集成：先摘 ERP 门户（避免残留死菜单），再摘 Web 端点与页面。
     */
    public void shutdown() {
        unregisterErpExpansion();
        if (webExpansion != null) {
            try {
                webExpansion.unregister();
            } catch (Throwable t) {
                plugin.getLogger().warning("反注册网页扩展失败: " + t.getMessage());
            }
            webExpansion = null;
        }
        hooked = false;
    }

    private void unregisterErpExpansion() {
        if (erpExpansion == null) {
            return;
        }
        try {
            erpExpansion.unregister();
        } catch (Throwable t) {
            plugin.getLogger().warning("反注册 ERP 门户模块失败: " + t.getMessage());
        }
        erpExpansion = null;
    }

    public boolean isHooked() {
        return hooked;
    }

    public WebLogManager getLogManager() {
        return logManager;
    }

    public SOYSLinkTeam getPlugin() {
        return plugin;
    }

    /** 网页扩展实例（未挂载时为 null）。 */
    public TeamWebExpansion getWebExpansion() {
        return webExpansion;
    }

    /** ERP 门户扩展实例（未挂载 / 未装 MCERP 时为 null）。 */
    public TeamErpExpansion getErpExpansion() {
        return erpExpansion;
    }
}
