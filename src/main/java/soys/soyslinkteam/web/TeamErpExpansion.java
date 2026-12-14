package soys.soyslinkteam.web;

import soys.soyslinkteam.util.Constants;
import com.github.cocosoys.mc.mcerp.ErpMenus;
import com.github.cocosoys.mc.mcerp.McerpExpansion;
import com.github.cocosoys.mc.soyshttpovermc.api.SoysHttpOverMcApi;
import soys.soyslinkteam.SOYSLinkTeam;
import soys.soyslinkteam.spring.controller.TeamApplicationController;
import soys.soyslinkteam.spring.controller.TeamBuffController;
import soys.soyslinkteam.spring.controller.TeamController;
import soys.soyslinkteam.spring.controller.TeamLogController;
import soys.soyslinkteam.spring.controller.TeamSettingController;
import soys.soyslinkteam.spring.controller.TeamConfigController;
import soys.soyslinkteam.spring.controller.VoiceController;
import soys.soyslinkteam.spring.service.SltConfigService;
import soys.soyslinkteam.spring.impl.SltConfigServiceImpl;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * SOYSLinkTeam 的 MCERP 门户模块（<b>只做门户登记，不注册端点、不托管页面</b>）。
 *
 * <p>本类只回答两个问题：门户侧边栏叫什么、每个菜单点开落在哪个前端地址。</p>
 *
 * <ul>
 *   <li><b>模块标识</b>：{@code SOYSLinkTeam-ERP}（遵循 {@code xxx-ERP} 命名约定，
 *       与插件名 {@code SOYSLinkTeam} 区分开）；</li>
 *   <li><b>页面前缀</b>：前端 dist 由 {@link TeamWebExpansion} 托管在
 *       {@code /web/plugins/SOYSLinkTeam}（owner 插件名）。因此 {@link #pageRoot()} 必须按
 *       <b>owner 插件名</b> 求值，不能沿用父类默认的 identifier 求值——否则会算出一个
 *       没有任何插件挂载的小写命名空间 {@code /web/plugins/soyslinkteam}，菜单点开必然 404；</li>
 *   <li><b>页面目录段</b>：前端 vue-router 的顶层分组固定为 {@code /soyslinkteam}
 *       （见 {@code web/src/router/index.js}），故 {@link #pageDirRoot()} 显式拼接该段，
 *       不依赖 {@code NameSafe(identifier)}（它会得到 {@code soyslinkteamerp}）。</li>
 * </ul>
 *
 * <p>端点仍主要由 {@link TeamWebExpansion} 注册在 {@code /api/plugins/SOYSLinkTeam/*}；
 * 本类 {@link #buildControllers()} 额外登记「插件配置」可视化编辑端点
 * （{@link TeamConfigController}，路径 {@code /erp/config/*}，落在 owner 命名空间下），
 * 菜单里的按钮权限经 {@code ControllerPermScanner} 反射 controller 类得到，不需要重复注册。</p>
 */
public class TeamErpExpansion extends McerpExpansion {

    /** ERP 模块标识（文档约定：依赖 MCERP 注册的模块名带 {@code -ERP} 后缀）。 */
    public static final String IDENTIFIER = Constants.ERP_MODULE_ID;

    /** owner 插件名兜底（API 未就绪时用；正常情况下经 {@link #getOwner()} 取真实插件名）。 */
    private static final String FALLBACK_PLUGIN = "SOYSLinkTeam";

    /** 前端 SPA 的顶层路由分组段（与 web/src/router/index.js 的 /soyslinkteam 分组对齐）。 */
    private static final String ROUTE_SEGMENT = Constants.WEB_ROUTE_SEGMENT;

    private final WebIntegration integration;

    public TeamErpExpansion(WebIntegration integration) {
        this.integration = integration;
    }

    private SOYSLinkTeam plugin() {
        return integration.getPlugin();
    }

    // ================================================================
    //  元信息
    // ================================================================

    @Override
    public String getIdentifier() {
        return IDENTIFIER;
    }

    @Override
    public String getAuthor() {
        return "SOYS";
    }

    @Override
    public String getVersion() {
        return plugin().getDescription().getVersion();
    }

    @Override
    protected String displayName() {
        return "队伍管理";
    }

    @Override
    protected String icon() {
        return "team";
    }

    @Override
    protected int sortOrder() {
        return 20;
    }

    @Override
    protected String permission() {
        return TeamWebExpansion.PERM_ADMIN;
    }

    // ================================================================
    //  页面归属（按 owner 插件名求值，与 identifier 解耦）
    // ================================================================

    /**
     * 页面前缀：前端 dist 的实际挂载命名空间 {@code /web/plugins/<owner 插件名>}。
     *
     * <p>父类默认实现把 identifier 当插件名传给 {@code pageFullPrefix()}，在
     * identifier ≠ 插件名时会得到不存在的命名空间，故此处覆写。</p>
     */
    @Override
    public String pageRoot() {
        String ownerName = getOwner() == null ? FALLBACK_PLUGIN : getOwner().getName();
        SoysHttpOverMcApi api = getApi();
        if (api == null) {
            return "/web/plugins/" + ownerName;
        }
        String prefix = api.getToolkit().pageFullPrefix(ownerName);
        if (prefix == null || prefix.isEmpty()) {
            return "/web/plugins/" + ownerName;
        }
        return prefix;
    }

    /**
     * 菜单 component 前缀 = 页面前缀 + 前端路由分组段
     * （{@code /web/plugins/SOYSLinkTeam/soyslinkteam}）。
     *
     * <p>不追加 {@code NameSafe(identifier)}：{@code SOYSLinkTeam-ERP} 会被安全化成
     * {@code soyslinkteamerp}，与前端分组段 {@code /soyslinkteam} 不一致。</p>
     */
    @Override
    public String pageDirRoot() {
        return pageRoot() + "/" + ROUTE_SEGMENT;
    }

    /** 无子菜单时的默认落地页。 */
    @Override
    protected String homeUrl() {
        return pageDirRoot() + "/overview";
    }

    // ================================================================
    //  ERP 菜单（多入口，按钮权限由 controller 自动投影）
    // ================================================================

    @Override
    protected ErpMenus menus() {
        return ErpMenus.create()
                .menu("overview", "管理概览", "dashboard")
                .menu("team", "队伍管理", "peoples", TeamController.class)
                .menu("buff", "队伍增幅", "flag", TeamBuffController.class)
                .menu("application", "申请审批", "time", TeamApplicationController.class)
                .menu("settings", "系统设置", "setting", TeamSettingController.class)
                .menu("log", "操作日志", "log", TeamLogController.class)
                .menu("voice", "队伍语音", "phone", VoiceController.class)
                .menu("config", "插件配置", "edit", TeamConfigController.class);
    }

    // ================================================================
    //  端点：不重复注册（由 TeamWebExpansion 统一登记）
    // ================================================================

    @Override
    protected List<Object> buildControllers() {
        SOYSLinkTeam p = plugin();
        return Arrays.asList(
                new TeamConfigController(new SltConfigServiceImpl(p))
        );
    }
}
