package soys.soyslinkteam.spring.service;

import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.web.ApiRequestContext;
import soys.soyslinkteam.spring.entity.dto.ApproveDTO;
import soys.soyslinkteam.spring.entity.dto.DenyDTO;
import soys.soyslinkteam.spring.entity.dto.PlayerApplyDTO;
import soys.soyslinkteam.spring.entity.dto.PlayerCreateDTO;
import soys.soyslinkteam.spring.entity.dto.PlayerJoinDTO;

/**
 * 玩家层门户服务（与 ERP 管理端 {@code TeamService} 等完全分离）。
 *
 * <p>所有玩家身份只取自 {@link ApiRequestContext#getPlayerName()}（登录凭证主体），
 * 绝不信任前端传入的操作者名称；队伍归属与角色权限在服务端二次校验。</p>
 */
public interface PlayerPortalService {

    /** 当前玩家总览：身份 + 我的队伍详情/成员/增幅 + 队长待审列表 + 我的申请列表 + 可用动作标志。 */
    AjaxResult overview(ApiRequestContext ctx);

    /** 浏览全部队伍（关键字匹配队名/队长名 + 分页，附带当前玩家是否已申请/是否本队标记）。 */
    AjaxResult teams(String keyword, Integer pageNum, Integer pageSize, ApiRequestContext ctx);

    /** 指定队伍公开详情（含成员、公告、标签、增幅只读与当前玩家对该队的操作权限标志）。 */
    AjaxResult teamDetail(String id, ApiRequestContext ctx);

    /** 创建队伍（与 CreateSub 同一套权限/冷却/名称/事件规则）。 */
    AjaxResult create(PlayerCreateDTO dto, ApiRequestContext ctx);

    /** 申请加入队伍（与 ApplySub 同一套 ApplicationManager.submit 规则）。 */
    AjaxResult apply(PlayerApplyDTO dto, ApiRequestContext ctx);

    /** 直接加入队伍（与 JoinSub 统一走 JoinMethodRegistry.tryJoin，支持公开/口令/经济/物品等方式）。 */
    AjaxResult join(PlayerJoinDTO dto, ApiRequestContext ctx);

    /** 撤回自己的入队申请（按当前登录玩家 UUID 定位，只能撤自己的）。 */
    AjaxResult cancelApplication(String teamId, ApiRequestContext ctx);

    /** 我的待处理入队申请列表。 */
    AjaxResult myApplications(ApiRequestContext ctx);

    /** 本队待审批申请列表（服务端按当前玩家所在队伍定位 + TeamAction.APPROVE 校验）。 */
    AjaxResult pendingApplications(ApiRequestContext ctx);

    /** 批准本队某申请人的入队申请（teamId 强制取当前玩家所在队伍，忽略前端越权传入值）。 */
    AjaxResult approve(ApproveDTO dto, ApiRequestContext ctx);

    /** 拒绝本队某申请人的入队申请（teamId 强制取当前玩家所在队伍）。 */
    AjaxResult reject(DenyDTO dto, ApiRequestContext ctx);

    /** 退出当前队伍（与 LeaveSub 同一套 TeamAction.LEAVE / 队长退出策略 / 事件与冷却规则）。 */
    AjaxResult leave(ApiRequestContext ctx);
}
