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
                new VoiceController(p)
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
}
