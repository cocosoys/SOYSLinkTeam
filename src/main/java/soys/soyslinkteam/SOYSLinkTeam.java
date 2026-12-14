package soys.soyslinkteam;

import soys.soyslinkteam.util.Messages;
import soys.soyslinkteam.util.Constants;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import soys.soyslinkteam.command.AdminCommand;
import soys.soyslinkteam.command.CommandDispatcher;
import soys.soyslinkteam.command.TeamCommand;
import soys.soyslinkteam.config.ConfigManager;
import soys.soyslinkteam.config.MessageManager;
import soys.soyslinkteam.join.InviteManager;
import soys.soyslinkteam.join.JoinMethodRegistry;
import soys.soyslinkteam.chat.ChatListener;
import soys.soyslinkteam.chat.TeamChannelManager;
import soys.soyslinkteam.application.ApplicationManager;
import soys.soyslinkteam.buff.TeamBuffManager;
import soys.soyslinkteam.web.WebIntegration;
import soys.soyslinkteam.voice.VoiceRelayServer;
import soys.soyslinkteam.voice.VoiceTicket;
import soys.soyslinkteam.nametag.NametagManager;
import soys.soyslinkteam.permission.PermissionManager;
import soys.soyslinkteam.storage.StorageManager;
import soys.soyslinkteam.team.TeamManager;
import soys.soyslinkteam.util.CooldownManager;
import soys.soyslinkteam.util.NameValidator;

import java.util.logging.Level;

/**
 * SOYSLinkTeam 主类。
 * <p>负责编排各模块的生命周期：配置、存储、内存激活池、权限、入队方式、指令与 PAPI 扩展。</p>
 */
public final class SOYSLinkTeam extends JavaPlugin {

    private static SOYSLinkTeam instance;

    private ConfigManager configManager;
    private MessageManager messageManager;
    private NameValidator nameValidator;
    private CooldownManager cooldownManager;
    private StorageManager storageManager;
    private TeamManager teamManager;
    private PermissionManager permissionManager;
    private JoinMethodRegistry joinMethodRegistry;
    private InviteManager inviteManager;
    private PlaceholderHook placeholderHook;
    private TeamChannelManager teamChannelManager;
    private NametagManager nametagManager;
    private TeamBuffManager teamBuffManager;
    private ApplicationManager applicationManager;
    private WebIntegration webIntegration;
    private soys.soyslinkteam.luckperms.LuckPermsContextHook luckPermsContextHook;

    // 队伍语音中继（独立端口 WS，控制面在 Phase 2 接入）
    private VoiceRelayServer voiceRelayServer;
    private VoiceTicket voiceTicket;
    private soys.soyslinkteam.voice.VoiceSessionManager voiceSessionManager;

    public static SOYSLinkTeam getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        try {
            configManager = new ConfigManager(this);
            messageManager = new MessageManager(this);
            // 静态工具类（TeamVoAssembler / SltConfigFile 等）的文案读取门面
            Messages.init(messageManager);
            nameValidator = new NameValidator(this);
            cooldownManager = new CooldownManager();

            storageManager = new StorageManager(this);
            storageManager.initialize();

            teamManager = new TeamManager(this);
            teamManager.initialize();

            permissionManager = new PermissionManager(this);
            permissionManager.initialize();

            joinMethodRegistry = new JoinMethodRegistry(this);
            joinMethodRegistry.initialize();

            inviteManager = new InviteManager(this);
            inviteManager.start();

            teamChannelManager = new TeamChannelManager(this);
            nametagManager = new NametagManager(this);
            nametagManager.initialize();

            registerCommands();
            registerListeners();
            registerPlaceholders();

            // LuckPerms 上下文注入（软依赖：未安装时仅停用队伍上下文变量，不影响插件启用）
            try {
                luckPermsContextHook = new soys.soyslinkteam.luckperms.LuckPermsContextHook(this);
                luckPermsContextHook.initialize();
            } catch (Throwable t) {
                // 兜底：任何链接/初始化错误都不允许中断 onEnable
                luckPermsContextHook = null;
                getLogger().info("LuckPerms 上下文注入不可用，已跳过（" + t.getMessage() + "）。");
            }

            // 队伍增幅（药水 / 属性）与入队申请
            teamBuffManager = new TeamBuffManager(this);
            teamBuffManager.initialize();

            applicationManager = new ApplicationManager(this);
            applicationManager.start();

            // 网页管理（ERP 后台 / TIM 用户端），需在全部核心管理器就绪后挂载
            webIntegration = new WebIntegration(this);
            webIntegration.hook();

            // 队伍语音中继：在独立端口启动 WS 服务；会话编排器与控制面（VoiceController）协同
            if (configManager.isVoiceEnabled()) {
                try {
                    voiceTicket = new VoiceTicket(configManager.getVoiceTicketTtlMillis());
                    voiceSessionManager = new soys.soyslinkteam.voice.VoiceSessionManager(this);
                    voiceRelayServer = new VoiceRelayServer(this, voiceTicket,
                            configManager.getVoiceBindHost(), configManager.getVoicePort(),
                            configManager.getVoiceMaxFrameBytes());
                    voiceRelayServer.setSessionManager(voiceSessionManager);
                    voiceSessionManager.setRelayServer(voiceRelayServer);
                    voiceRelayServer.start();
                } catch (Exception e) {
                    getLogger().log(Level.SEVERE, "队伍语音中继启动失败: " + e.getMessage(), e);
                }
            } else {
                getLogger().info("队伍语音功能已禁用（config.yml voice.enabled=false）。");
            }

            getLogger().info("SOYSLinkTeam 已启用，共加载 "
                    + teamManager.getTotalCount() + " 支队伍。");
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "SOYSLinkTeam 启用失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void onDisable() {
        if (voiceRelayServer != null) {
            try {
                voiceRelayServer.stop();
            } catch (Throwable ignored) {
                // 卸载阶段忽略异常
            }
            voiceRelayServer = null;
        }
        if (voiceSessionManager != null) {
            try {
                voiceSessionManager.shutdown();
            } catch (Throwable ignored) {
                // 卸载阶段忽略异常
            }
            voiceSessionManager = null;
        }
        voiceTicket = null;
        if (webIntegration != null) {
            webIntegration.shutdown();
        }
        if (applicationManager != null) {
            applicationManager.stop();
        }
        if (teamBuffManager != null) {
            teamBuffManager.shutdown();
        }
        if (nametagManager != null) {
            nametagManager.shutdown();
        }
        if (teamManager != null) {
            teamManager.shutdown();
        }
        if (inviteManager != null) {
            inviteManager.stop();
        }
        if (storageManager != null) {
            storageManager.shutdown();
        }
        if (placeholderHook != null) {
            try {
                placeholderHook.unregister();
            } catch (Throwable ignored) {
                // 卸载阶段忽略异常
            }
        }
        if (luckPermsContextHook != null) {
            luckPermsContextHook.shutdown();
        }
        getLogger().info("SOYSLinkTeam 已停用。");
    }

    private void registerCommands() {
        registerCommand(Constants.COMMAND_PLAYER, new TeamCommand(this));
        registerCommand(Constants.COMMAND_ADMIN, new AdminCommand(this));
    }

    private void registerCommand(String name, CommandDispatcher dispatcher) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().warning("未在 plugin.yml 中找到指令定义: " + name);
            return;
        }
        command.setExecutor(dispatcher);
        command.setTabCompleter(dispatcher);
    }

    private void registerListeners() {
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(new ChatListener(this), this);
        getServer().getPluginManager().registerEvents(nametagManager, this);
        // teamBuffManager 的监听器在其 initialize() 中自行注册，此处不重复登记。
    }

    private void registerPlaceholders() {
        try {
            placeholderHook = new PlaceholderHook(this);
            placeholderHook.register();
            getLogger().info("PlaceholderAPI 变量已注册。");
        } catch (Throwable t) {
            getLogger().warning("PlaceholderAPI 变量注册失败: " + t.getMessage());
        }
    }

    /**
     * 热重载配置与全部模块，供 /teamadmin reload 调用。
     * <p>会重建存储连接并刷新内存索引，建议在无人在线时执行。</p>
     */
    public void reloadConfiguration() {
        configManager.reload();
        messageManager.reload();
        permissionManager.reload();
        joinMethodRegistry.reload();
        storageManager.initialize();
        teamManager.reloadIndexes();
        if (nametagManager != null) {
            nametagManager.refreshAll();
        }
    }

    // ================================================================
    //  模块访问器
    // ================================================================

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public MessageManager getMessageManager() {
        return messageManager;
    }

    public NameValidator getNameValidator() {
        return nameValidator;
    }

    public CooldownManager getCooldownManager() {
        return cooldownManager;
    }

    public StorageManager getStorageManager() {
        return storageManager;
    }

    public TeamManager getTeamManager() {
        return teamManager;
    }

    public PermissionManager getPermissionManager() {
        return permissionManager;
    }

    public JoinMethodRegistry getJoinMethodRegistry() {
        return joinMethodRegistry;
    }

    public InviteManager getInviteManager() {
        return inviteManager;
    }

    public TeamChannelManager getTeamChannelManager() {
        return teamChannelManager;
    }

    public NametagManager getNametagManager() {
        return nametagManager;
    }

    public TeamBuffManager getTeamBuffManager() {
        return teamBuffManager;
    }

    public ApplicationManager getApplicationManager() {
        return applicationManager;
    }

    public WebIntegration getWebIntegration() {
        return webIntegration;
    }

    public soys.soyslinkteam.luckperms.LuckPermsContextHook getLuckPermsContextHook() {
        return luckPermsContextHook;
    }

    public VoiceRelayServer getVoiceRelayServer() {
        return voiceRelayServer;
    }

    public VoiceTicket getVoiceTicket() {
        return voiceTicket;
    }

    public soys.soyslinkteam.voice.VoiceSessionManager getVoiceSessionManager() {
        return voiceSessionManager;
    }
}
