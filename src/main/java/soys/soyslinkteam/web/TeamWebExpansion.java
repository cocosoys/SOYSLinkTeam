package soys.soyslinkteam.web;

import soys.soyslinkteam.util.Constants;
import soys.soyslinkteam.util.Permissions;
import com.github.cocosoys.mc.soyshttpovermc.api.SoysExpansion;
import soys.soyslinkteam.SOYSLinkTeam;
import soys.soyslinkteam.spring.controller.TeamApplicationController;
import soys.soyslinkteam.spring.controller.TeamBuffController;
import soys.soyslinkteam.spring.controller.TeamController;
import soys.soyslinkteam.spring.controller.TeamLogController;
import soys.soyslinkteam.spring.controller.TeamOverviewController;
import soys.soyslinkteam.spring.controller.TeamSettingController;
import soys.soyslinkteam.spring.controller.VoiceController;
import soys.soyslinkteam.spring.controller.PlayerPortalController;
import soys.soyslinkteam.spring.impl.PlayerPortalServiceImpl;
import soys.soyslinkteam.spring.impl.TeamApplicationServiceImpl;
import soys.soyslinkteam.spring.impl.TeamBuffServiceImpl;
import soys.soyslinkteam.spring.impl.TeamLogServiceImpl;
import soys.soyslinkteam.spring.impl.TeamOverviewServiceImpl;
import soys.soyslinkteam.spring.impl.TeamServiceImpl;
import soys.soyslinkteam.spring.impl.TeamSettingServiceImpl;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * SOYSLinkTeam 的 SOYSHTTPOverMC 扩展（插件自身命名空间，<b>不依赖 MCERP</b>）。
 *
 * <p>职责只有两件，均由宿主按 owner（插件名 {@code SOYSLinkTeam}）定位，与 identifier 无关：</p>
 * <ul>
 *   <li>端点：{@code /api/plugins/SOYSLinkTeam/*} 下的全部 spring 分层 controller；</li>
 *   <li>页面：托管前端 dist 于 {@code /web/plugins/SOYSLinkTeam/*}。</li>
 * </ul>
 *
 * <p><b>与 ERP 侧的分工</b>：门户模块登记（菜单 / 模块 id）在 {@link TeamErpExpansion}，
 * 其 identifier 为 {@code SOYSLinkTeam-ERP}。本类的 identifier 只作为宿主
 * {@code SoysExpansion.REGISTERED} 的索引键与页面 tag，不会出现在任何 URL 里。</p>
 */
public class TeamWebExpansion extends SoysExpansion {

    /** 宿主注册表索引键 / 页面 tag（不参与 URL 拼接）。 */
    public static final String IDENTIFIER = Constants.WEB_ROUTE_SEGMENT;

    /** 管理后台权限节点（与 controller 类级 @ApiPermission 一致）。 */
    public static final String PERM_ADMIN = Permissions.ADMIN;

    /** 前端 SPA 的顶层路由分组段（与 {@link TeamErpExpansion} 的 pageDirRoot 及 web/src/router/index.js 对齐）。 */
    private static final String ROUTE_SEGMENT = Constants.WEB_ROUTE_SEGMENT;

    private final WebIntegration integration;

    public TeamWebExpansion(WebIntegration integration) {
        this.integration = integration;
    }

    private SOYSLinkTeam plugin() {
        return integration.getPlugin();
    }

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

    // ================================================================
    //  端点登记（标准命名空间，薄层 controller → service → impl）
    // ================================================================

    @Override
    protected List<Object> buildControllers() {
        SOYSLinkTeam p = plugin();
        return Arrays.asList(
                new TeamOverviewController(new TeamOverviewServiceImpl(p, integration)),
                new TeamController(new TeamServiceImpl(p, integration)),
                new TeamBuffController(new TeamBuffServiceImpl(p, integration)),
                new TeamApplicationController(new TeamApplicationServiceImpl(p, integration)),
                new TeamSettingController(new TeamSettingServiceImpl(p)),
                new TeamLogController(new TeamLogServiceImpl(integration)),
                new VoiceController(p),
                new PlayerPortalController(new PlayerPortalServiceImpl(p, integration))
        );
    }

    /** 不使用代理路径，统一走标准命名空间。 */
    @Override
    protected List<Object> buildProxyControllers() {
        return Collections.emptyList();
    }

    /** 前端 dist 目录（wujie 子应用构建产物）。 */
    @Override
    protected String resourceRoot() {
        return "dist";
    }

    // ================================================================
    //  扩展声明页（SOYSHTTPOverMC 1.5.2+：插件自声明可打开的 SPA 页面）
    // ================================================================

    /**
     * 自声明本扩展的可打开页面（{@code /soyshttp pages} 默认视图只列各扩展声明的页面）。
     *
     * <p>本插件的前端是 Vue SPA，下列页面是 dist 内 vue-router 的 history 路由（非物理文件），
     * 由 {@code SoysExpansion.spaFallback()}（默认 true）兜底回退到 index.html。
     * {@link #declarePage(String, String)} 会自动补 {@code /web/plugins/SOYSLinkTeam} 前缀。</p>
     *
     * <p>入口分离约定（与 {@code web/src/router/index.js} 对齐）：
     * <ul>
     *   <li>玩家门户正式入口 {@code /portal} → {@code /web/plugins/SOYSLinkTeam/portal}，
     *       另外插件根地址 {@code /web/plugins/SOYSLinkTeam/} 与 {@code /web/plugins/SOYSLinkTeam/soyslinkteam}
     *       在前端路由中同样直接渲染玩家门户（不套 RuoYi 管理外壳）；</li>
     *   <li>8 个管理页保留在 {@code /soyslinkteam/<menu>}，描述中明确标注「管理员专用」用途，
     *       管理员也可从 MCERP「队伍管理」菜单直接进入。</li>
     * </ul>
     */
    @Override
    protected void registerDeclaredPages() {
        // 玩家侧主入口（独立玻璃版单页门户，与 ERP 完全分离）
        declarePage("/portal", "玩家入口 · 队伍门户（我的队伍 / 浏览队伍 / 创建队伍 / 我的申请；游戏内 /steam 可点击直达）");
        // 管理侧：MCERP 菜单对应的管理后台 SPA 页面（标注管理用途）
        declarePage("/" + ROUTE_SEGMENT + "/overview", "队伍管理后台（管理员专用）· 管理概览");
        declarePage("/" + ROUTE_SEGMENT + "/team", "队伍管理后台（管理员专用）· 队伍管理");
        declarePage("/" + ROUTE_SEGMENT + "/buff", "队伍管理后台（管理员专用）· 队伍增幅");
        declarePage("/" + ROUTE_SEGMENT + "/application", "队伍管理后台（管理员专用）· 申请审批");
        declarePage("/" + ROUTE_SEGMENT + "/settings", "队伍管理后台（管理员专用）· 系统设置");
        declarePage("/" + ROUTE_SEGMENT + "/log", "队伍管理后台（管理员专用）· 操作日志");
        declarePage("/" + ROUTE_SEGMENT + "/voice", "队伍管理后台（管理员专用）· 队伍语音");
        declarePage("/" + ROUTE_SEGMENT + "/config", "队伍管理后台（管理员专用）· 插件配置");
    }
}
