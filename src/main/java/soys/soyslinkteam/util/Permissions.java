package soys.soyslinkteam.util;

/**
 * 权限节点常量。
 *
 * <p>所有节点必须与 {@code plugin.yml} 的 permissions 声明逐字一致；
 * 由于权限字符串同时被指令子类、网页注解 {@code @ApiPermission}
 * 与管理员判定逻辑引用，散落成字面量时极易漂移，故统一在此维护。</p>
 *
 * <p><b>不做成配置项</b>：权限节点属于服主在 LuckPerms 等权限插件里已固化的契约，
 * 允许配置改名会造成既有授权静默失效。</p>
 */
public final class Permissions {

    private Permissions() {
    }

    // ---- 玩家基础 ----
    public static final String USE = "soyslinkteam.use";
    public static final String CREATE = "soyslinkteam.create";
    public static final String JOIN = "soyslinkteam.join";
    public static final String CHAT = "soyslinkteam.chat";
    /** 旁听任意队伍频道。 */
    public static final String CHAT_SPY = "soyslinkteam.chat.spy";
    /** 语音网关层准入。 */
    public static final String VOICE_USE = "soyslinkteam.voice.use";

    /** 队伍人数动态节点前缀，完整形式为 {@code soyslinkteam.size.<n>}。 */
    public static final String SIZE_PREFIX = "soyslinkteam.size.";

    // ---- 管理员 ----
    public static final String ADMIN = "soyslinkteam.admin";
    public static final String ADMIN_RELOAD = "soyslinkteam.admin.reload";
    public static final String ADMIN_MIGRATE = "soyslinkteam.admin.migrate";
    public static final String ADMIN_MANAGE = "soyslinkteam.admin.manage";
    public static final String ADMIN_INSPECT = "soyslinkteam.admin.inspect";
    public static final String ADMIN_BYPASS = "soyslinkteam.admin.bypass";
}
