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
     * 检测并执行配置自动升级与缺键自愈。
     *
     * <p>两条路径：</p>
     * <ul>
     *   <li><b>结构性迁移</b>（v1/v2 时代）：沿用 Bukkit 序列化整文件重写（注释丢失为历史已知行为），
     *       随后再跑一次下方文本补齐兜底；</li>
     *   <li><b>v3 → v4 与「已标 v4 但磁盘漏键」自愈</b>：一律基于磁盘文本（不读带 defaults 的内存 config）
     *       做幂等补齐——追加缺失的顶层 {@code runtime} 段，并在 {@code storage} 段内部插入缺失的
     *       {@code buff-state-file} 与 {@code storage.backends.mysql.allow-empty-password} 子键，
     *       原文件其余行与注释原样保留。仅当父段结构异常无法安全文本插入时才回退 YAML 重写兜底。</li>
     * </ul>
     */
    private void upgradeConfig() {
        File file = new File(plugin.getDataFolder(), "config.yml");
        if (!file.exists()) {
            return;
        }
        int version = config.getInt("config-version", 1);

        // ---- 1. v1/v2 结构性迁移（历史机制）----
        if (version < 3) {
            plugin.getLogger().info("检测到旧版本配置文件 (v" + version + ")，正在执行结构性迁移...");
            backupOnce(file, version);
            if (version < 2) {
                migrateTo2();
            }
            migrateTo3();
            config.set("config-version", CURRENT_CONFIG_VERSION);
            plugin.saveConfig();
            plugin.reloadConfig();
            this.config = plugin.getConfig();
            plugin.getLogger().info("结构迁移完成：原文件注释未能保留。");
        }

        // ---- 2. 幂等文本补齐（v3→v4 升级 + 已标 v4 残缺文件自愈共用）----
        List<String> template = loadTemplateLines();
        if (template.isEmpty()) {
            fallbackYamlUpgrade(file, version, "无法读取内置 config.yml 模板");
            return;
        }
        try {
            List<String> diskLines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
            V4PatchResult patch = patchV4Text(diskLines, template);
            if (patch.applied.isEmpty() && !patch.needsFallback) {
                return; // 文件已齐全，零写入
            }
            backupOnce(file, version);
            if (patch.needsFallback) {
                fallbackYamlUpgrade(file, version, "部分父级配置段缺失，无法安全按文本定位子键");
                return;
            }
            writeAtomically(file, patch.lines);
            plugin.reloadConfig();
            this.config = plugin.getConfig();
            plugin.getLogger().info("配置补齐完成（v" + version + " → v" + CURRENT_CONFIG_VERSION
                    + "），已写入缺失项 " + patch.applied + "，原配置与注释保持不变。");
        } catch (IOException e) {
            fallbackYamlUpgrade(file, version, "文本方式写入失败: " + e.getMessage());
        }
    }

    /** 文本补齐无法安全定位时的兜底：按忽略 defaults 的真实存在性补键并重写文件。 */
    private void fallbackYamlUpgrade(File file, int version, String reason) {
        backupOnce(file, version);
        FileConfiguration defaults = loadConfigDefaults();
        if (defaults != null) {
            supplementMissing(config, defaults, "");
        }
        config.set("config-version", CURRENT_CONFIG_VERSION);
        plugin.saveConfig();
        plugin.reloadConfig();
        this.config = plugin.getConfig();
        plugin.getLogger().warning("配置升级回退为整文件重写（" + reason + "），原注释未保留；"
                + "原文件已备份为 config.yml.v" + version + ".bak。");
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

    /** 先写临时文件再原子替换，避免写一半断电留下损坏的 config.yml。 */
    private static void writeAtomically(File file, List<String> lines) throws IOException {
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

    private List<String> loadTemplateLines() {
        List<String> all = new ArrayList<>();
        try (InputStream stream = plugin.getResource("config.yml")) {
            if (stream == null) {
                return all;
            }
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                all.add(line);
            }
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().warning("读取内置 config.yml 模板失败: " + e.getMessage());
        }
        return all;
    }

    // ================================================================
    //  v4 缺键纯文本补齐引擎（不依赖 Bukkit 实例，可离线单测与复用）
    // ================================================================

    /** v4 文本补齐结果：lines 为新文本，applied 为本次补齐的键路径，needsFallback 为是否需 YAML 兜底。 */
    static final class V4PatchResult {
        final List<String> lines;
        final List<String> applied;
        final boolean needsFallback;

        V4PatchResult(List<String> lines, List<String> applied, boolean needsFallback) {
            this.lines = lines;
            this.applied = applied;
            this.needsFallback = needsFallback;
        }
    }

    /**
     * 对磁盘 config.yml 文本做幂等补齐：只添加 v4 新增且文件自身缺失的键，绝不覆盖用户已有值，不改写注释。
     * 注意：本方法绝不依据带 defaults 的 {@link ConfigurationSection} 判断键是否存在（defaults 会导致「假存在」）。
     */
    static V4PatchResult patchV4Text(List<String> fileLines, List<String> templateLines) {
        List<String> out = new ArrayList<>(fileLines);
        List<String> applied = new ArrayList<>();
        boolean needsFallback = false;

        // 1. config-version
        int versionLine = findTopLevelKey(out, "config-version");
        if (versionLine >= 0) {
            String desired = "config-version: " + CURRENT_CONFIG_VERSION;
            if (!out.get(versionLine).trim().equals(desired)) {
                out.set(versionLine, desired);
                applied.add("config-version");
            }
        } else {
            out.add(0, "config-version: " + CURRENT_CONFIG_VERSION);
            applied.add("config-version");
        }

        // 2. 顶层 runtime 段（整段追加，不会覆盖已有段）
        if (findTopLevelKey(out, "runtime") < 0) {
            int rtKey = findTopLevelKey(templateLines, "runtime");
            if (rtKey < 0) {
                needsFallback = true;
            } else {
                List<String> block = extractSectionWithHeader(templateLines, rtKey, 0, templateLines.size());
                appendTopLevelBlock(out, block);
                applied.add("runtime");
            }
        }

        // 3. storage 段内子键（绝不往文件末尾追加重复顶层 storage 段，必须在段内插入）
        int[] storageRange = findKeyRange(out, "storage", 0, out.size(), 0);
        if (storageRange == null) {
            needsFallback = true;
        } else {
            // 3a. storage.buff-state-file
            int buffIndent = childIndentOf(out, storageRange);
            int buffKey = findDirectChildKey(out, storageRange, "buff-state-file", buffIndent);
            if (buffKey < 0) {
                int[] tplStorage = findKeyRange(templateLines, "storage", 0, templateLines.size(), 0);
                if (tplStorage == null) {
                    needsFallback = true;
                } else {
                    int tplIndent = childIndentOf(templateLines, tplStorage);
                    int tplBuff = findDirectChildKey(templateLines, tplStorage, "buff-state-file", tplIndent);
                    if (tplBuff < 0) {
                        needsFallback = true;
                    } else {
                        List<String> block = extractLeafBlockWithComments(templateLines, tplBuff, tplStorage[0]);
                        int targetIndent = buffIndent;
                        List<String> placed = shiftIndent(block, tplIndent, targetIndent);
                        int insertAt = firstChildInsertPos(out, storageRange);
                        insertIndentedBlock(out, insertAt, placed);
                        applied.add("storage.buff-state-file");
                    }
                }
            }

            // 重新计算 storage 范围（上面可能插入过行）
            storageRange = findKeyRange(out, "storage", 0, out.size(), 0);
            int storageChildIndent = childIndentOf(out, storageRange);
            int[] backendsRange = findKeyRange(out, "backends", storageRange[0] + 1, storageRange[1], storageChildIndent);
            if (backendsRange == null) {
                needsFallback = true;
            } else {
                int backendsChildIndent = childIndentOf(out, backendsRange);
                int[] mysqlRange = findKeyRange(out, "mysql", backendsRange[0] + 1, backendsRange[1], backendsChildIndent);
                if (mysqlRange == null) {
                    needsFallback = true;
                } else {
                    int mysqlChildIndent = childIndentOf(out, mysqlRange);
                    int aepKey = findDirectChildKey(out, mysqlRange, "allow-empty-password", mysqlChildIndent);
                    if (aepKey < 0) {
                        int[] tplStorage = findKeyRange(templateLines, "storage", 0, templateLines.size(), 0);
                        int[] tplBackends = tplStorage == null ? null
                                : findKeyRange(templateLines, "backends", tplStorage[0] + 1, tplStorage[1], childIndentOf(templateLines, tplStorage));
                        int[] tplMysql = tplBackends == null ? null
                                : findKeyRange(templateLines, "mysql", tplBackends[0] + 1, tplBackends[1], childIndentOf(templateLines, tplBackends));
                        if (tplMysql == null) {
                            needsFallback = true;
                        } else {
                            int tplMysqlIndent = childIndentOf(templateLines, tplMysql);
                            int tplAep = findDirectChildKey(templateLines, tplMysql, "allow-empty-password", tplMysqlIndent);
                            if (tplAep < 0) {
                                needsFallback = true;
                            } else {
                                List<String> block = extractLeafBlockWithComments(templateLines, tplAep, tplMysql[0]);
                                List<String> placed = shiftIndent(block, tplMysqlIndent, mysqlChildIndent);
                                // 优先插在 password 行紧后方（语义连贯）；找不到则插到 mysql 第一个子键前
                                int passwordLine = findDirectChildKey(out, mysqlRange, "password", mysqlChildIndent);
                                int insertAt = passwordLine >= 0 ? passwordLine + 1 : firstChildInsertPos(out, mysqlRange);
                                insertAfterLine(out, insertAt, placed);
                                applied.add("storage.backends.mysql.allow-empty-password");
                            }
                        }
                    }
                }
            }
        }

        return new V4PatchResult(out, applied, needsFallback);
    }

    private static void appendTopLevelBlock(List<String> out, List<String> block) {
        while (!out.isEmpty() && out.get(out.size() - 1).trim().isEmpty()) {
            out.remove(out.size() - 1);
        }
        if (!out.isEmpty()) {
            out.add("");
        }
        out.addAll(block);
    }

    /** 在父段第一个子键的注释块之前插入（保持块内部缩进一致，按需补分隔空行）。 */
    private static void insertIndentedBlock(List<String> out, int insertAt, List<String> placed) {
        List<String> block = new ArrayList<>(placed);
        // 清理调用方传入块首尾空行，统一由下方控制分隔
        while (!block.isEmpty() && block.get(0).trim().isEmpty()) {
            block.remove(0);
        }
        while (!block.isEmpty() && block.get(block.size() - 1).trim().isEmpty()) {
            block.remove(block.size() - 1);
        }
        List<String> toInsert = new ArrayList<>();
        if (insertAt > 0) {
            String before = out.get(insertAt - 1).trim();
            if (!before.isEmpty() && !before.startsWith("#")) {
                toInsert.add("");
            }
        }
        toInsert.addAll(block);
        out.addAll(insertAt, toInsert);
    }

    /** 在指定行之后紧接插入注释+键块（不额外插空行，紧挨 password 行）。 */
    private static void insertAfterLine(List<String> out, int insertAt, List<String> placed) {
        List<String> block = new ArrayList<>(placed);
        while (!block.isEmpty() && block.get(0).trim().isEmpty()) {
            block.remove(0);
        }
        while (!block.isEmpty() && block.get(block.size() - 1).trim().isEmpty()) {
            block.remove(block.size() - 1);
        }
        out.addAll(insertAt, block);
    }

    /** 把块整体从模板缩进平移到目标缩进。 */
    private static List<String> shiftIndent(List<String> block, int fromIndent, int toIndent) {
        int delta = toIndent - fromIndent;
        List<String> out = new ArrayList<>(block.size());
        for (String line : block) {
            if (delta == 0 || line.trim().isEmpty()) {
                out.add(line);
            } else {
                int indent = indentOf(line);
                if (indent == 0) {
                    out.add(line); // 顶格分隔注释保持原样
                } else if (delta > 0) {
                    StringBuilder sb = new StringBuilder(line.length() + delta);
                    for (int i = 0; i < delta; i++) sb.append(' ');
                    out.add(sb.append(line).toString());
                } else {
                    int remove = Math.min(-delta, indent);
                    out.add(line.substring(remove));
                }
            }
        }
        return out;
    }

    /** 截取某一行标量子键及其上方紧邻注释块（不越过父段键所在行）。 */
    private static List<String> extractLeafBlockWithComments(List<String> lines, int keyLine, int parentKeyLine) {
        int head = keyLine;
        while (head - 1 > parentKeyLine) {
            String prev = lines.get(head - 1).trim();
            if (prev.isEmpty() || prev.startsWith("#")) {
                head--;
            } else {
                break;
            }
        }
        List<String> block = new ArrayList<>(lines.subList(head, keyLine + 1));
        while (!block.isEmpty() && block.get(0).trim().isEmpty()) {
            block.remove(0);
        }
        return block;
    }

    /** 截取完整配置段（含段首注释块与段内全部行，去掉段尾多余空行）。 */
    private static List<String> extractSectionWithHeader(List<String> lines, int keyLine, int lowerBound, int upperBound) {
        int head = keyLine;
        while (head - 1 >= lowerBound) {
            String prev = lines.get(head - 1).trim();
            if (prev.isEmpty() || prev.startsWith("#")) {
                head--;
            } else {
                break;
            }
        }
        // 限制段首注释不越过上一个顶层键的内容边界（lowerBound 为 0 时由空行自然分隔，最多多带一个空行）
        int end = keyLine + 1;
        int baseIndent = indentOf(lines.get(keyLine));
        while (end < upperBound) {
            String raw = lines.get(end);
            String t = raw.trim();
            if (t.isEmpty() || t.startsWith("#")) {
                end++;
                continue;
            }
            boolean listItem = t.startsWith("- ") || t.equals("-");
            int ind = indentOf(raw);
            if (listItem ? ind < baseIndent : ind <= baseIndent) {
                break;
            }
            end++;
        }
        List<String> block = new ArrayList<>(lines.subList(head, end));
        while (!block.isEmpty() && block.get(0).trim().isEmpty()) {
            block.remove(0);
        }
        while (!block.isEmpty() && block.get(block.size() - 1).trim().isEmpty()) {
            block.remove(block.size() - 1);
        }
        return block;
    }

    /** 父段内插入点：若父段下已有内容，返回第一个子键「含其紧邻注释块」的起始行；否则返回父段键的下一行。 */
    private static int firstChildInsertPos(List<String> lines, int[] parentRange) {
        int parentKeyLine = parentRange[0];
        int childIndent = parentRange[2];
        int child = findFirstChildLine(lines, parentKeyLine + 1, parentRange[1], parentRange[0] + 1, childIndent);
        if (child < 0) {
            return parentKeyLine + 1;
        }
        int head = child;
        while (head - 1 > parentKeyLine) {
            String prev = lines.get(head - 1).trim();
            if (prev.startsWith("#")) {
                head--;
            } else {
                break;
            }
        }
        return head;
    }

    private static int findFirstChildLine(List<String> lines, int from, int toExclusive, int minIndentExclusive, int childIndent) {
        for (int i = from; i < toExclusive; i++) {
            String raw = lines.get(i);
            String t = raw.trim();
            if (t.isEmpty() || t.startsWith("#")) continue;
            if (t.startsWith("- ") || t.equals("-")) continue;
            if (indentOf(raw) == childIndent) {
                return i;
            }
        }
        return -1;
    }

    private static int findTopLevelKey(List<String> lines, String key) {
        int[] r = findKeyRange(lines, key, 0, lines.size(), 0);
        return r == null ? -1 : r[0];
    }

    /**
     * 在 [from, toExclusive) 内查找缩进恰好等于 expectedIndent 的指定键。
     *
     * @return int[]{键所在行, 段范围结束行（不含）, 子键期望缩进}，未找到返回 null
     */
    private static int[] findKeyRange(List<String> lines, String key, int from, int toExclusive, int expectedIndent) {
        for (int i = from; i < toExclusive; i++) {
            String raw = lines.get(i);
            String t = raw.trim();
            if (t.isEmpty() || t.startsWith("#") || t.startsWith("- ") || t.equals("-")) continue;
            int ind = indentOf(raw);
            if (ind < expectedIndent) {
                // 已退出上层段范围
                if (expectedIndent == 0) {
                    continue;
                }
                return null;
            }
            if (ind != expectedIndent) continue;
            if (key.equals(keyNameOf(raw))) {
                int end = sectionEnd(lines, i, toExclusive, ind);
                return new int[]{i, end, expectedIndent};
            }
        }
        return null;
    }

    private static int findDirectChildKey(List<String> lines, int[] parentRange, String key, int childIndent) {
        int[] r = findKeyRange(lines, key, parentRange[0] + 1, parentRange[1], childIndent);
        return r == null ? -1 : r[0];
    }

    /** 计算段的结束行：遇到「非列表普通行缩进 <= 段键缩进」即结束（跳过中间的空行与注释）。 */
    private static int sectionEnd(List<String> lines, int keyLine, int limit, int baseIndent) {
        for (int i = keyLine + 1; i < limit; i++) {
            String raw = lines.get(i);
            String t = raw.trim();
            if (t.isEmpty() || t.startsWith("#")) continue;
            boolean listItem = t.startsWith("- ") || t.equals("-");
            int ind = indentOf(raw);
            if (listItem ? ind < baseIndent : ind <= baseIndent) {
                return i;
            }
        }
        return limit;
    }

    private static int childIndentOf(List<String> lines, int[] range) {
        int baseIndent = range[2];
        for (int i = range[0] + 1; i < range[1]; i++) {
            String raw = lines.get(i);
            String t = raw.trim();
            if (t.isEmpty() || t.startsWith("#") || t.startsWith("- ") || t.equals("-")) continue;
            int ind = indentOf(raw);
            if (ind > baseIndent) return ind;
        }
        return baseIndent + 2;
    }

    private static int indentOf(String line) {
        int n = 0;
        while (n < line.length() && line.charAt(n) == ' ') n++;
        return n;
    }

    private static String keyNameOf(String line) {
        String t = line.trim();
        int colon = t.indexOf(':');
        if (colon < 0) return t;
        String k = t.substring(0, colon).trim();
        if (k.length() >= 2 && ((k.startsWith("'") && k.endsWith("'")) || (k.startsWith("\"") && k.endsWith("\"")))) {
            return k.substring(1, k.length() - 1);
        }
        return k;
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
            ConfigurationSection defaultSection = defaults.isConfigurationSection(key)
                    ? defaults.getConfigurationSection(key) : null;
            // contains(key, true)：忽略 defaults，只认 target 自身文件里真实存在的键，避免「假存在」漏补
            if (!target.contains(key, true)) {
                if (defaultSection != null) {
                    target.createSection(key, defaultSection.getValues(true));
                } else {
                    target.set(key, defaults.get(key));
                }
                changed = true;
            } else if (defaultSection != null) {
                ConfigurationSection targetSection = target.getConfigurationSection(key);
                if (targetSection != null) {
                    changed |= supplementMissing(targetSection, defaultSection,
                            path.isEmpty() ? key : path + "." + key);
                }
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
