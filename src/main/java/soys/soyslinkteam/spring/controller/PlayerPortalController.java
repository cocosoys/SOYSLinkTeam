package soys.soyslinkteam.spring.controller;

import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiName;
import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiPermission;
import com.github.cocosoys.mc.soyshttpovermc.annotations.GetMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PathVariable;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PostMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestBody;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestParam;
import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.web.ApiRequestContext;
import soys.soyslinkteam.spring.entity.dto.ApproveDTO;
import soys.soyslinkteam.spring.entity.dto.DenyDTO;
import soys.soyslinkteam.spring.entity.dto.PlayerApplyDTO;
import soys.soyslinkteam.spring.entity.dto.PlayerCreateDTO;
import soys.soyslinkteam.spring.entity.dto.PlayerJoinDTO;
import soys.soyslinkteam.spring.service.PlayerPortalService;
import soys.soyslinkteam.util.Permissions;

/**
 * 玩家层门户控制器（与 ERP 管理端 {@link TeamController} 等 8 个 ADMIN 控制器完全分离）。
 *
 * <p>端点前缀：{@code /api/plugins/SOYSLinkTeam/user/*}，不依赖 MCERP 权限体系。
 * 类级 {@code @ApiPermission(Permissions.USE)} 作为基础准入（默认所有玩家 true，
 * 网关层对非 OP 离线玩家直接拒绝以防离线冒名）；创建 / 申请加入按游戏内同名指令
 * 覆盖为 {@code CREATE} / {@code JOIN} 权限节点，归属与角色校验在 service 内完成。</p>
 */
@RequestMapping("/user")
@ApiPermission(Permissions.USE)
public class PlayerPortalController {

    private final PlayerPortalService portalService;

    public PlayerPortalController(PlayerPortalService portalService) {
        this.portalService = portalService;
    }

    @ApiName("玩家门户总览")
    @GetMapping("/overview")
    public AjaxResult overview(ApiRequestContext ctx) {
        return portalService.overview(ctx);
    }

    @ApiName("浏览队伍列表")
    @GetMapping("/teams")
    public AjaxResult teams(@RequestParam(name = "keyword", required = false, defaultValue = "") String keyword,
                            @RequestParam(name = "pageNum", required = false, defaultValue = "1") Integer pageNum,
                            @RequestParam(name = "pageSize", required = false, defaultValue = "12") Integer pageSize,
                            ApiRequestContext ctx) {
        return portalService.teams(keyword, pageNum, pageSize, ctx);
    }

    @ApiName("队伍公开详情")
    @GetMapping("/teams/{id}")
    public AjaxResult teamDetail(@PathVariable(name = "id") String id, ApiRequestContext ctx) {
        return portalService.teamDetail(id, ctx);
    }

    @ApiName("创建队伍")
    @PostMapping("/create")
    @ApiPermission(Permissions.CREATE)
    public AjaxResult create(@RequestBody PlayerCreateDTO dto, ApiRequestContext ctx) {
        return portalService.create(dto, ctx);
    }

    @ApiName("申请入队")
    @PostMapping("/apply")
    @ApiPermission(Permissions.JOIN)
    public AjaxResult apply(@RequestBody PlayerApplyDTO dto, ApiRequestContext ctx) {
        return portalService.apply(dto, ctx);
    }

    @ApiName("直接加入队伍")
    @PostMapping("/join")
    @ApiPermission(Permissions.JOIN)
    public AjaxResult join(@RequestBody PlayerJoinDTO dto, ApiRequestContext ctx) {
        return portalService.join(dto, ctx);
    }

    @ApiName("撤我的申请")
    @PostMapping("/application/cancel")
    public AjaxResult cancelApplication(@RequestParam(name = "teamId") String teamId, ApiRequestContext ctx) {
        return portalService.cancelApplication(teamId, ctx);
    }

    @ApiName("我的申请列表")
    @GetMapping("/application/mine")
    public AjaxResult myApplications(ApiRequestContext ctx) {
        return portalService.myApplications(ctx);
    }

    @ApiName("本队待审列表")
    @GetMapping("/application/pending")
    public AjaxResult pendingApplications(ApiRequestContext ctx) {
        return portalService.pendingApplications(ctx);
    }

    @ApiName("批准本队申请")
    @PostMapping("/application/approve")
    public AjaxResult approve(@RequestBody ApproveDTO dto, ApiRequestContext ctx) {
        return portalService.approve(dto, ctx);
    }

    @ApiName("拒绝本队申请")
    @PostMapping("/application/reject")
    public AjaxResult reject(@RequestBody DenyDTO dto, ApiRequestContext ctx) {
        return portalService.reject(dto, ctx);
    }

    @ApiName("退出当前队伍")
    @PostMapping("/leave")
    public AjaxResult leave(ApiRequestContext ctx) {
        return portalService.leave(ctx);
    }
}
