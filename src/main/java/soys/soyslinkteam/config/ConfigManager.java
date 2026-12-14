package soys.soyslinkteam.config;

import soys.soyslinkteam.util.Permissions;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import soys.soyslinkteam.SOYSLinkTeam;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * 主配置文件访问器。
 * <p>集中收敛所有配置读取，避免各模块散落硬编码的配置路径。</p>
 * <p>配置被拆分到两个文件：
 *   - config.yml  : 通用设置 / 数据存储 / PAPI / 指令
 *   - teams.yml   : 队伍规则(team) / 入队方式(join) / 权限体系(permission)</p>
 */
public class ConfigManager {

    /** 当前配置版本，旧配置会被自动迁移/补齐到该版本 */
    public static final int CURRENT_CONFIG_VERSION = 4;

    private final SOYSLinkTeam plugin;
    /** 主配置文件（config.yml） */
    private FileConfiguration config;
    /** 队伍规则/入队方式/权限体系（teams.yml） */
    private FileConfiguration rulesConfig;
    /** 队伍增幅配置（buff.yml） */
    private FileConfiguration buffConfig;

    public ConfigManager(SOYSLinkTeam plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        // ---- config.yml ----
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        this.config = plugin.getConfig();
        upgradeConfig();

        // ---- teams.yml ----
        File rulesFile = new File(plugin.getDataFolder(), "teams.yml");
        if (!rulesFile.exists()) {
            plugin.saveResource("teams.yml", false);
        }
        this.rulesConfig = YamlConfiguration.loadConfiguration(rulesFile);
        FileConfiguration rulesDefaults = loadRulesDefaults();
        if (rulesDefaults != null) {
            rulesConfig.setDefaults(rulesDefaults);
        }

        // ---- buff.yml ----
        File buffFile = new File(plugin.getDataFolder(), "buff.yml");
        if (!buffFile.exists()) {
            plugin.saveResource("buff.yml", false);
        }
        this.buffConfig = YamlConfiguration.loadConfiguration(buffFile);
        FileConfiguration buffDefaults = loadBuffDefaults();
        if (buffDefaults != null) {
            buffConfig.setDefaults(buffDefaults);
        }
    }

    // ================================================================
    //  配置自动升级
    // ================================================================

    /**
     * 检测并执行配置自动升级。
     *
     * <p>两条路径：</p>
     * <ul>
     *   <li><b>结构性迁移</b>（v1/v2 时代）：缺失段较多，沿用 Bukkit 序列化整文件重写，
     *       原注释会丢失（历史机制，无法回避）；</li>
     *   <li><b>v3 → v4</b>：仅新增一个独立的 {@code runtime} 顶层段，改为「文本追加 + 原子替换」，
     *       原文件按行原样保留，注释零丢失。若文本写入失败则回退整文件重写并告警。</li>
     * </ul>
     */
    private void upgradeConfig() {
        int version = config.getInt("config-version", 1);
        if (version >= CURRENT_CONFIG_VERSION) {
            return;
        }
        plugin.getLogger().info("检测到旧版本配置文件 (v" + version + ")，正在自动升级到 v"
                + CURRENT_CONFIG_VERSION + "...");

        // ---- 路径一：v1/v2 结构性迁移（沿用历史机制）----
        boolean legacy = false;
        if (version < 2) {
            legacy |= migrateTo2();
        }
        if (version < 3) {
            legacy |= migrateTo3();
        }
        if (legacy) {
            config.set("config-version", CURRENT_CONFIG_VERSION);
            plugin.saveConfig();
            plugin.getLogger().info("配置升级完成（v" + version + " → v" + CURRENT_CONFIG_VERSION
                    + "）：本次为结构性迁移，原文件注释未能保留。");
            return;
        }

        // ---- 路径二：v3 → v4，文本追加保留注释 ----
        File file = new File(plugin.getDataFolder(), "config.yml");
        backupOnce(file, version);
        if (appendRuntimeSection(file)) {
            plugin.reloadConfig();
            this.config = plugin.getConfig();
            plugin.getLogger().info("配置升级完成（v" + version + " → v" + CURRENT_CONFIG_VERSION
                    + "）：已追加 runtime 段，原注释完整保留。");
            return;
        }

        // ---- 兜底：文本写入失败，退回整文件重写 ----
        FileConfiguration defaults = loadConfigDefaults();
        if (defaults != null) {
            supplementMissing(config, defaults, "");
        }
        config.set("config-version", CURRENT_CONFIG_VERSION);
        plugin.saveConfig();
        plugin.getLogger().warning("配置升级未能以文本方式写入，已回退整文件重写（原注释丢失）。"
                + "如需恢复注释，可参考同目录下的 config.yml.v" + version + ".bak");
    }

    /** 升级前保留一份原始文件副本，仅首次生成，不覆盖已有备份。 */
    private void backupOnce(File file, int version) {
        if (!file.exists()) {
            return;
        }
        File backup = new File(file.getParentFile(), "config.yml.v" + version + ".bak");
        if (backup.exists()) {
            return;
        }
        try {
            Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.COPY_ATTRIBUTES);
        } catch (IOException e) {
            plugin.getLogger().warning("备份旧配置失败（不影响升级）: " + e.getMessage());
        }
    }

    /**
     * v3 → v4：把 jar 内置 config.yml 的 {@code runtime} 段追加到用户文件末尾，
     * 并把 {@code config-version} 就地改为 4。
     *
     * <p>之所以能安全「追加」：{@code runtime} 是全新顶层段，旧文件中必然不存在，
     * 因此不会出现 YAML 重复键覆盖问题，也无需逐行解析缩进。</p>
     *
     * @return 是否成功写入
     */
    private boolean appendRuntimeSection(File file) {
        if (!file.exists()) {
            return false;
        }
        try {
            List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
            List<String> out = new ArrayList<>(lines.size() + 40);
            boolean versionRewritten = false;
            for (String line : lines) {
                if (!versionRewritten && line.matches("^config-version\\s*:.*")) {
                    out.add("config-version: " + CURRENT_CONFIG_VERSION);
                    versionRewritten = true;
                } else {
                    out.add(line);
                }
            }
            if (!versionRewritten) {
                out.add(0, "config-version: " + CURRENT_CONFIG_VERSION);
            }
            if (config.isConfigurationSection("runtime")) {
                // 已有 runtime 段：只改写版本号即可
            } else {
                List<String> block = loadRuntimeSectionTemplate();
                if (block.isEmpty()) {
                    return false;
                }
                if (!out.isEmpty() && !out.get(out.size() - 1).trim().isEmpty()) {
                    out.add("");
                }
                out.addAll(block);
            }
            writeAtomically(file, out);
            return true;
        } catch (IOException e) {
            plugin.getLogger().warning("写入 config.yml 失败: " + e.getMessage());
            return false;
        }
    }

    /** 先写临时文件再原子替换，避免写一半断电留下损坏的 config.yml。 */
    private void writeAtomically(File file, List<String> lines) throws IOException {
        Path target = file.toPath();
        Path tmp = target.resolveSibling(file.getName() + ".tmp");
        Files.write(tmp, lines, StandardCharsets.UTF_8);
        try {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicFailed) {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * 从 jar 内置 config.yml 中截取 {@code runtime} 段（含段首注释块），用于文本追加。
     */
    private List<String> loadRuntimeSectionTemplate() {
        List<String> block = new ArrayList<>();
        try (InputStream stream = plugin.getResource("config.yml")) {
            if (stream == null) {
                return block;
            }
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8));
            List<String> all = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                all.add(line);
            }
            int start = -1;
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).startsWith("runtime:")) {
                    start = i;
                    break;
                }
            }
            if (start < 0) {
                return block;
            }
            // 向前收集紧邻的注释 / 空行，作为段首视觉分隔
            int head = start;
            while (head > 0) {
                String prev = all.get(head - 1);
                if (prev.trim().isEmpty() || prev.startsWith("#")) {
                    head--;
                } else {
                    break;
                }
            }
            // 向后收集直到下一个顶层键
            int end = start + 1;
            while (end < all.size()) {
                String cur = all.get(end);
                if (!cur.isEmpty() && !cur.startsWith(" ") && !cur.startsWith("\t")
                        && !cur.startsWith("#")) {
                    break;
                }
                end++;
            }
            while (end > start + 1 && all.get(end - 1).trim().isEmpty()) {
                end--;
            }
            return new ArrayList<>(all.subList(head, end));
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().warning("读取内置 config.yml 模板失败: " + e.getMessage());
            return block;
        }
    }

    /** v1 -&gt; v2：新增 storage.backup 定时备份段，从 jar 默认配置补齐所有缺失键。 */
    private boolean migrateTo2() {
        FileConfiguration defaults = loadConfigDefaults();
        if (defaults == null) {
            return false;
        }
        return supplementMissing(config, defaults, "");
    }

    /** v2 -&gt; v3：新增 voice 语音中继段，从 jar 默认配置补齐所有缺失键。 */
    private boolean migrateTo3() {
        FileConfiguration defaults = loadConfigDefaults();
        if (defaults == null) {
            return false;
        }
        return supplementMissing(config, defaults, "");
    }

    /**
     * 递归地把 defaults 中缺失的键补写到 target，已存在的键保持用户值不变。
     *
     * @return 是否发生了补写
     */
    private boolean supplementMissing(ConfigurationSection target,
                                      ConfigurationSection defaults, String path) {
        boolean changed = false;
        for (String key : defaults.getKeys(false)) {
            if (defaults.isConfigurationSection(key)) {
                ConfigurationSection defaultSection = defaults.getConfigurationSection(key);
                if (defaultSection == null) {
                    continue;
                }
                if (!target.isConfigurationSection(key)) {
                    if (!target.contains(key)) {
                        // 整节缺失：深拷贝默认节
                        target.createSection(key, defaultSection.getValues(true));
                        changed = true;
                    }
                } else {
                    changed |= supplementMissing(target.getConfigurationSection(key),
                            defaultSection, path.isEmpty() ? key : path + "." + key);
                }
            } else if (!target.contains(key)) {
                target.set(key, defaults.get(key));
                changed = true;
            }
        }
        return changed;
    }

    /** 从 jar 内资源读取 config.yml 默认值（用于升级补齐）。 */
    private FileConfiguration loadConfigDefaults() {
        try (InputStream stream = plugin.getResource("config.yml")) {
            if (stream == null) {
                return null;
            }
            return YamlConfiguration.loadConfiguration(
                    new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException e) {
            return null;
        }
    }

    /** 从 jar 内资源读取 buff.yml 默认值。 */
    private FileConfiguration loadBuffDefaults() {
        try (InputStream stream = plugin.getResource("buff.yml")) {
            if (stream == null) {
                return null;
            }
            return YamlConfiguration.loadConfiguration(
                    new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException e) {
            return null;
        }
    }

    /** 从 jar 内资源读取 teams.yml 默认值（缺失键时回退）。 */
    private FileConfiguration loadRulesDefaults() {
        try (InputStream stream = plugin.getResource("teams.yml")) {
            if (stream == null) {
                return null;
            }
            return YamlConfiguration.loadConfiguration(
                    new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException e) {
            return null;
        }
    }

    public FileConfiguration raw() {
        return config;
    }

    /** teams.yml 的原始配置对象（队伍规则/入队方式/权限体系）。 */
    public FileConfiguration rawRules() {
        return rulesConfig;
    }

    /** buff.yml 的原始配置对象（队伍增幅 / 属性映射）。 */
    public FileConfiguration rawBuff() {
        return buffConfig;
    }

    /** 获取增幅配置根节（buff.yml），未加载时返回 null。 */
    public ConfigurationSection getBuffSection() {
        return buffConfig;
    }

    /** 增幅默认持续秒数。 */
    public int getBuffDefaultDuration() {
        return buffConfig == null ? 60 : buffConfig.getInt("default-duration-seconds", 60);
    }

    /** 增幅最大持续秒数，0 表示不限制。 */
    public int getBuffMaxDuration() {
        return buffConfig == null ? 0 : buffConfig.getInt("max-duration-seconds", 0);
    }

    /** 申请有效期秒数。 */
    public int getApplicationExpireSeconds() {
        return buffConfig == null ? 86400 : buffConfig.getInt("application-expire-seconds", 86400);
    }

    /** Web 日志缓冲容量。 */
    public int getWebLogCapacity() {
        return buffConfig == null ? 1000 : buffConfig.getInt("web-log-capacity", 1000);
    }

    // ================================================================
    //  通用
    // ================================================================

    public String getLanguage() {
        return config.getString("general.language", "zh_CN");
    }

    public boolean isDebug() {
        return config.getBoolean("general.debug", false);
    }

    // ================================================================
    //  内存激活策略
    // ================================================================

    /** 队伍活跃超时（毫秒） */
    public long getActiveTimeoutMillis() {
        return Math.max(1L, config.getLong("storage.memory.active-timeout", 30L)) * 60L * 1000L;
    }

    /** 活跃检测间隔（tick） */
    public long getCheckIntervalTicks() {
        return Math.max(5L, config.getLong("storage.memory.check-interval", 60L)) * 20L;
    }

    /** 自动保存间隔（tick），0 表示关闭 */
    public long getAutoSaveIntervalTicks() {
        long seconds = config.getLong("storage.memory.auto-save-interval", 300L);
        return seconds <= 0 ? 0L : seconds * 20L;
    }

    public boolean isLoadOnJoin() {
        return config.getBoolean("storage.memory.load-on-join", true);
    }

    public boolean isKeepLoadedWhileOnline() {
        return config.getBoolean("storage.memory.keep-loaded-while-online", true);
    }

    // ================================================================
    //  存储后端
    // ================================================================

    public boolean isBackendEnabled(String backendId) {
        return config.getBoolean("storage.backends." + backendId + ".enabled", false);
    }

    public ConfigurationSection getBackendSection(String backendId) {
        return config.getConfigurationSection("storage.backends." + backendId);
    }

    public boolean isMirrorEnabled() {
        return config.getBoolean("storage.mirror.enabled", true);
    }

    public boolean isMirrorAsync() {
        return config.getBoolean("storage.mirror.async", true);
    }

    public boolean isSyncOnStartup() {
        return config.getBoolean("storage.mirror.sync-on-startup", false);
    }

    // ================================================================
    //  定时备份
    // ================================================================

    /** 定时快照备份是否启用。 */
    public boolean isBackupEnabled() {
        return config.getBoolean("storage.backup.enabled", false);
    }

    /** 定时备份间隔（tick），0 表示关闭。 */
    public long getBackupIntervalTicks() {
        long minutes = config.getLong("storage.backup.interval", 60L);
        return minutes <= 0 ? 0L : Math.max(1L, minutes) * 60L * 20L;
    }

    /** 保留的最近备份份数。 */
    public int getBackupKeepLast() {
        return Math.max(1, config.getInt("storage.backup.keep-last", 5));
    }

    /** 备份文件存放目录（相对于 plugins/SOYSLinkTeam/）。 */
    public String getBackupDirectory() {
        return config.getString("storage.backup.directory", "backups");
    }

    /**
     * 增幅「运行态」文件（相对于 plugins/SOYSLinkTeam/）。
     *
     * <p>与增幅定义文件 {@code buff.yml} 区分：后者是管理员写的增幅配方，
     * 本文件是当前正在生效的增幅倒计时/剩余时间，由插件自动读写。
     * 默认保持 {@code buffs.yml} 以兼容旧数据；改名会导致当前运行态丢失。</p>
     */
    public String getBuffStateFile() {
        return config.getString("storage.buff-state-file", "buffs.yml");
    }

    // ================================================================
    //  队伍规则 - 人数（来源: teams.yml）
    // ================================================================

    public int getDefaultMaxSize() {
        return Math.max(1, rulesConfig.getInt("team.size.default-max", 5));
    }

    public int getHardMaxSize() {
        return Math.max(getDefaultMaxSize(), rulesConfig.getInt("team.size.hard-max", 30));
    }

    public boolean isFollowLeaderPermission() {
        return rulesConfig.getBoolean("team.size.follow-leader-permission", true);
    }

    // ================================================================
    //  队伍规则 - 名称（来源: teams.yml）
    // ================================================================

    public int getNameMinLength() {
        return rulesConfig.getInt("team.name.min-length", 2);
    }

    public int getNameMaxLength() {
        return rulesConfig.getInt("team.name.max-length", 16);
    }

    public String getNamePattern() {
        return rulesConfig.getString("team.name.pattern", "^[\\u4e00-\\u9fa5A-Za-z0-9_]+$");
    }

    public boolean isAllowDuplicateName() {
        return rulesConfig.getBoolean("team.name.allow-duplicate", false);
    }

    public boolean isNameCaseSensitive() {
        return rulesConfig.getBoolean("team.name.case-sensitive", false);
    }

    public List<String> getNameBlacklist() {
        return rulesConfig.getStringList("team.name.blacklist");
    }

    // ================================================================
    //  队伍规则 - 简称 / 公告（来源: teams.yml）
    // ================================================================

    public boolean isTagEnabled() {
        return rulesConfig.getBoolean("team.tag.enabled", true);
    }

    public int getTagMinLength() {
        return rulesConfig.getInt("team.tag.min-length", 1);
    }

    public int getTagMaxLength() {
        return rulesConfig.getInt("team.tag.max-length", 6);
    }

    public String getTagPattern() {
        return rulesConfig.getString("team.tag.pattern", "^[\\u4e00-\\u9fa5A-Za-z0-9]+$");
    }

    public String getTagFallback() {
        return rulesConfig.getString("team.tag.fallback", "{name}");
    }

    // ================================================================
    //  队伍规则 - 头顶名称 / 计分板（来源: teams.yml，需 ProtocolLib）
    // ================================================================

    /** 头顶名称（数据包方案）是否启用 */
    public boolean isNametagEnabled() {
        return rulesConfig.getBoolean("team.tag.nametag.enabled", true);
    }

    /** 是否按角色着色玩家名（队长金 / 副队长蓝 / 队员默认） */
    public boolean isNametagUseRoleColor() {
        return rulesConfig.getBoolean("team.tag.nametag.use-role-color", true);
    }

    /** 简称与玩家名之间的分隔符 */
    public String getNametagSeparator() {
        return rulesConfig.getString("team.tag.nametag.separator", " ");
    }

    /**
     * 碰撞规则，返回 SCOREBOARD_TEAM 数据包可用的小写驼峰格式。
     * 合法值: always / pushOtherTeams / pushOwnTeam / never
     */
    public String getNametagCollisionRule() {
        String raw = rulesConfig.getString("team.tag.nametag.collision-rule", "NEVER");
        return normalizePacketEnum(raw, "never");
    }

    /**
     * 名称可见性，返回 SCOREBOARD_TEAM 数据包可用的小写驼峰格式。
     * 合法值: always / hideForOtherTeams / hideForOwnTeam / never
     */
    public String getNametagVisibility() {
        String raw = rulesConfig.getString("team.tag.nametag.visibility", "ALWAYS");
        return normalizePacketEnum(raw, "always");
    }

    /**
     * 将配置中的大写下划线/大写枚举值转换为数据包要求的小写驼峰格式。
     * 例: NEVER→never, HIDE_FOR_OTHER_TEAMS→hideForOtherTeams
     */
    private String normalizePacketEnum(String raw, String fallback) {
        if (raw == null || raw.isEmpty()) {
            return fallback;
        }
        String lower = raw.trim().toLowerCase();
        // 已经是小写驼峰，直接返回
        if (lower.equals("always") || lower.equals("never")
                || lower.equals("pushotherteams") || lower.equals("pushownteam")
                || lower.equals("hideforotherteams") || lower.equals("hideforownteam")) {
            // 还原正确的驼峰大小写
            switch (lower) {
                case "pushotherteams": return "pushOtherTeams";
                case "pushownteam": return "pushOwnTeam";
                case "hideforotherteams": return "hideForOtherTeams";
                case "hideforownteam": return "hideForOwnTeam";
                default: return lower;
            }
        }
        return fallback;
    }

    public boolean isNoticeEnabled() {
        return rulesConfig.getBoolean("team.notice.enabled", true);
    }

    public int getNoticeMaxLength() {
        return rulesConfig.getInt("team.notice.max-length", 64);
    }

    public boolean isNoticeShowOnJoin() {
        return rulesConfig.getBoolean("team.notice.show-on-join", true);
    }

    // ================================================================
    //  队伍规则 - 行为（来源: teams.yml）
    // ================================================================

    public int getCreateCooldown() {
        return rulesConfig.getInt("team.behavior.create-cooldown", 60);
    }

    public int getRejoinCooldown() {
        return rulesConfig.getInt("team.behavior.rejoin-cooldown", 30);
    }

    public boolean isDisbandConfirm() {
        return rulesConfig.getBoolean("team.behavior.disband-confirm", true);
    }

    public int getConfirmTimeout() {
        return rulesConfig.getInt("team.behavior.confirm-timeout", 15);
    }

    public String getLeaderQuitAction() {
        return rulesConfig.getString("team.behavior.leader-quit-action", "TRANSFER").toUpperCase();
    }

    public int getAutoTransferOfflineMinutes() {
        return rulesConfig.getInt("team.behavior.auto-transfer-offline", 0);
    }

    public boolean isDisbandWhenEmpty() {
        return rulesConfig.getBoolean("team.behavior.disband-when-empty", true);
    }

    public boolean isLeaderCanKickAdmin() {
        return rulesConfig.getBoolean("team.behavior.leader-can-kick-admin", true);
    }

    /** 队伍频道聊天是否开启（/steam chat） */
    public boolean isTeamChatEnabled() {
        return rulesConfig.getBoolean("team.behavior.team-chat.enabled", true);
    }

    /** 队伍频道消息格式，可用占位 {player} {message} */
    public String getTeamChatFormat() {
        return rulesConfig.getString("team.behavior.team-chat.format",
                "&8[&e队伍&8] &f{player}&8: &7{message}");
    }

    // ================================================================
    //  入队方式（来源: teams.yml）
    // ================================================================

    /**
     * 玩家同时最多可加入的队伍数量。
     * <p>当前版本数据模型固定为 1 队（playerIndex 为 UUID→UUID 一对一映射），
     * 配置值 >1 时会在启动时给出警告，多队支持将在未来版本实现。</p>
     */
    public int getMaxTeamsPerPlayer() {
        return Math.max(1, rulesConfig.getInt("join.max-teams-per-player", 1));
    }

    public boolean isJoinMethodEnabled(String methodId) {
        return rulesConfig.getBoolean("join.methods." + methodId + ".enabled", false);
    }

    public int getJoinMethodOrder(String methodId) {
        return rulesConfig.getInt("join.methods." + methodId + ".order", 100);
    }

    public ConfigurationSection getJoinMethodSection(String methodId) {
        return rulesConfig.getConfigurationSection("join.methods." + methodId);
    }

    public int getPasswordMinLength() {
        return rulesConfig.getInt("join.methods.password.min-length", 3);
    }

    public int getPasswordMaxLength() {
        return rulesConfig.getInt("join.methods.password.max-length", 16);
    }

    /**
     * 口令是否区分大小写（影响哈希计算与验证）。
     */
    public boolean isPasswordCaseSensitive() {
        return rulesConfig.getBoolean("join.methods.password.case-sensitive", true);
    }

    /**
     * 经济消耗入队的单队费用上限，0 表示不限制。
     */
    public double getEconomyMaxCost() {
        ConfigurationSection section = getJoinMethodSection("economy");
        return section == null ? 0 : section.getDouble("max-cost", 0);
    }

    // ================================================================
    //  权限（来源: teams.yml）
    // ================================================================

    public List<String> getPermissionProviderOrder() {
        List<String> list = rulesConfig.getStringList("permission.providers");
        if (list.isEmpty()) {
            list = new ArrayList<>();
            list.add("admin");
            list.add("role");
        }
        return list;
    }

    public String getPermissionDefaultResult() {
        return rulesConfig.getString("permission.default-result", "DENY").toUpperCase();
    }

    public List<String> getRoleActions(String roleName) {
        return rulesConfig.getStringList("permission.roles." + roleName);
    }

    public int getMaxTeamAdmins() {
        return rulesConfig.getInt("permission.max-team-admins", 2);
    }

    /**
     * 获取 VIP 权限配置节（permission.vip），未配置时返回 null。
     */
    public ConfigurationSection getVipSection() {
        return rulesConfig.getConfigurationSection("permission.vip");
    }

    // ================================================================
    //  PAPI（来源: config.yml）
    // ================================================================

    public String getPlaceholderNoTeam() {
        return config.getString("placeholder.no-team", "&7无队伍");
    }

    public String getPlaceholderTrue() {
        return config.getString("placeholder.boolean.true-text", "&a是");
    }

    public String getPlaceholderFalse() {
        return config.getString("placeholder.boolean.false-text", "&c否");
    }

    public String getPlaceholderListSeparator() {
        return config.getString("placeholder.list-separator", "&7, ");
    }

    public int getPlaceholderListLimit() {
        return config.getInt("placeholder.list-limit", 10);
    }

    public String getDateFormat() {
        return config.getString("placeholder.date-format", "yyyy-MM-dd HH:mm");
    }

    public String getRoleDisplay(String roleName, String fallback) {
        return config.getString("placeholder.role-display." + roleName, fallback);
    }

    // ================================================================
    //  指令（来源: config.yml）
    // ================================================================

    public int getListPageSize() {
        return Math.max(1, config.getInt("command.list-page-size", 8));
    }

    public boolean isTabComplete() {
        return config.getBoolean("command.tab-complete", true);
    }

    public boolean isTabCompletePlayers() {
        return config.getBoolean("command.tab-complete-players", true);
    }

    // ================================================================
    //  语音（来源: config.yml）
    // ================================================================

    /** 语音中继是否启用。 */
    public boolean isVoiceEnabled() {
        return config.getBoolean("voice.enabled", true);
    }

    /** 语音中继监听端口（独立于 HTTP 端口）。 */
    public int getVoicePort() {
        return config.getInt("voice.port", 25566);
    }

    /** 语音中继监听地址。 */
    public String getVoiceBindHost() {
        return config.getString("voice.bind-host", "0.0.0.0");
    }

    /**
     * 公网 / 反向代理场景下的外部可达 WS 地址（wss://host:port）。
     * 留空则由前端根据 SOYS_CONTEXT 同主机 + 本端口自动推断。
     */
    public String getVoicePublicUrl() {
        return config.getString("voice.public-url", "");
    }

    /** 服务端处理模式：relay = 透明转发（默认，CPU 极低）。 */
    public String getVoiceMode() {
        return config.getString("voice.mode", "relay");
    }

    /** 目标码率（kbps），仅作前端编码参考。 */
    public int getVoiceBitrateKbps() {
        return config.getInt("voice.bitrate-kbps", 32);
    }

    /** 单个房间（队伍）最大成员数。 */
    public int getVoiceMaxMembers() {
        return Math.max(2, config.getInt("voice.max-members", 16));
    }

    /** 加入语音所需权限节点（网关层拦截）。 */
    public String getVoiceRequirePermission() {
        return config.getString("voice.require-permission", Permissions.VOICE_USE);
    }

    /**
     * 由 voice.public-url 推导浏览器应使用的 WS scheme。
     *
     * <p>中继恒为明文 ws，公网 wss 由反向代理终止，故服务端不再提供 TLS 开关。
     * public-url 以 {@code wss://} 开头返回 {@code wss}，以 {@code ws://} 开头返回
     * {@code ws}；留空或不带 scheme 时返回空串，由前端按当前页面协议推断。</p>
     */
    public String getVoiceWsScheme() {
        String pub = getVoicePublicUrl();
        if (pub == null || pub.trim().isEmpty()) {
            return "";
        }
        String lower = pub.trim().toLowerCase();
        if (lower.startsWith("wss://")) {
            return "wss";
        }
        if (lower.startsWith("ws://")) {
            return "ws";
        }
        return "";
    }

    // ================================================================
    //  运行时参数（来源: config.yml 的 runtime 段，v4 新增）
    // ----------------------------------------------------------------
    //  默认值均等于 v3 及更早版本中的代码常量，未配置时行为完全不变。
    // ================================================================

    /** 语音票据有效期（毫秒），默认 300 秒。 */
    public long getVoiceTicketTtlMillis() {
        long seconds = config.getLong("runtime.voice.ticket-ttl-seconds", 300L);
        return Math.max(1L, seconds) * 1000L;
    }

    /** 「正在讲话」判定窗口（毫秒），默认 1500 毫秒。 */
    public long getVoiceSpeakingWindowMillis() {
        return Math.max(200L, config.getLong("runtime.voice.speaking-window-millis", 1500L));
    }

    /** 语音单帧最大字节数，默认 1,000,000。 */
    public long getVoiceMaxFrameBytes() {
        return Math.max(1024L, config.getLong("runtime.voice.max-frame-bytes", 1_000_000L));
    }

    /** 关服时等待写入队列排空的秒数，默认 15 秒。 */
    public long getStorageShutdownAwaitSeconds() {
        return Math.max(1L, config.getLong("runtime.storage.shutdown-await-seconds", 15L));
    }

    /** 关服时等待镜像队列排空的秒数，默认 10 秒。 */
    public long getStorageMirrorAwaitSeconds() {
        return Math.max(1L, config.getLong("runtime.storage.mirror-await-seconds", 10L));
    }
}
