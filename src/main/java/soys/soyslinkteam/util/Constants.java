package soys.soyslinkteam.util;

/**
 * 契约常量：与外部系统绑定的固定标识。
 *
 * <p><b>为什么不做成配置项</b>：这些值分别与 {@code plugin.yml} 的权限声明、
 * 前端请求路径、第三方插件的注册名、Minecraft 协议字段上限绑定。
 * 一旦允许运维在 config.yml 里改动，就会与上述外部约定脱节，
 * 表现为「权限失效 / 网页 404 / 头顶名称错位」这类极难定位的故障。
 * 因此统一收敛到本类，改动必须同步修改对应的外部约定。</p>
 */
public final class Constants {

    private Constants() {
    }

    // ================================================================
    //  插件标识
    // ================================================================

    /** PlaceholderAPI 占位符标识符：%soyslinkteam_xxx%。 */
    public static final String PAPI_IDENTIFIER = "soyslinkteam";

    /** 网页宿主插件名（软依赖，缺失时网页管理停用）。 */
    public static final String HOST_PLUGIN = "SOYSHTTPOverMC";

    /** ERP 宿主插件名（软依赖，缺失时仅跳过门户菜单）。 */
    public static final String ERP_PLUGIN = "MCERP";

    /** 在 ERP 门户注册的模块 ID。 */
    public static final String ERP_MODULE_ID = "SOYSLinkTeam-ERP";

    /** 网页扩展的路由段（/api/plugins/<segment>/…）。 */
    public static final String WEB_ROUTE_SEGMENT = "soyslinkteam";

    // ================================================================
    //  指令名（必须与 plugin.yml 的 commands 节点一致）
    // ================================================================

    public static final String COMMAND_PLAYER = "steam";
    public static final String COMMAND_ADMIN = "teamadmin";

    // ================================================================
    //  协议 / 客户端限制（不可通过配置放大）
    // ================================================================

    /**
     * 1.12.2 客户端对 SCOREBOARD_TEAM 名称与前缀的长度上限（16 字符）。
     * 超出会被客户端截断，因此这是硬约束而非可调参数。
     */
    public static final int NAMETAG_NAME_LIMIT = 16;

    public static final int NAMETAG_PREFIX_LIMIT = 16;

    // ================================================================
    //  存储快照命名（与 pruneBackups 的清理正则强耦合，不可单方面改动）
    // ================================================================

    public static final String BACKUP_TIMESTAMP_FORMAT = "yyyyMMdd_HHmmss";

    /** 生成备份文件名：{@code <backend>_<timestamp>.yml}。 */
    public static String backupFileName(String backendId, String timestamp) {
        return backendId + "_" + timestamp + ".yml";
    }

    /**
     * 清理时只匹配本插件生成的备份名，避免误删用户自己放进备份目录的文件。
     * 与 {@link #BACKUP_TIMESTAMP_FORMAT} 必须保持同步。
     */
    public static final String BACKUP_FILE_REGEX = "(yaml|sqlite|mysql)_\\d{8}_\\d{6}\\.yml";
}
