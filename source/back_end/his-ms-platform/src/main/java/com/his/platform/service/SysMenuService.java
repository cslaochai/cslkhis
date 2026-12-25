package com.his.platform.service;

import com.his.platform.dto.MenuUpsertDTO;
import com.his.platform.vo.MenuVO;

import java.util.List;

/** 菜单服务：菜单树取数、当前岗位可见范围解析与菜单节点维护的业务收口。 */
public interface SysMenuService {

    /**
     * 全量菜单树。
     *
     * <p>顺序必须确定：显式按排序字段升序，且排序字段允许并列，必须再补主键作兜底键，
     * 否则并列行的先后取决于执行计划 → 同角色两次登录侧栏可能不同。
     */
    List<MenuVO> tree();

    /**
     * 单个菜单节点详情（名称、路由、图标、排序、按钮权限码等完整字段）。
     * 用于菜单管理页修改弹框的回显取数。
     */
    MenuVO getInfo(Long menuId);

    /**
     * 当前登录人**当前角色**的菜单树（token 里的 currentRole，不是员工全部角色的并集）。
     *
     * <p>员工没挂角色（或 token 未带角色）时退回按员工取全部角色菜单，避免直接登录变成空菜单。
     */
    List<MenuVO> userMenus();

    /**
     * 当前登录人**当前角色**拿到的全部权限码（含 is_visible=0 的按钮行）。
     *
     * <p>与 {@link #userMenus()} 的差别只有一个：不过滤 is_visible。侧栏只该出现可见菜单，
     * 但「能不能点这个按钮」跟菜单是否显示无关——按钮行绝大多数是隐藏的（252/488），
     * 用可见菜单树算出来的权限集必然缺按钮码，前端就会把权限内能做的事判成无权。
     */
    List<String> userPerms();

    /**
     * @return 面向用户的操作结果文案（新增/修改两条路文案不同）
     */
    String upsert(MenuUpsertDTO upsertDTO);

    /**
     * 删除菜单节点：名下还有子节点时拒绝删除，删除后全量失效角色权限与账号身份缓存。
     * 用于菜单管理页树表格行的删除操作。
     */
    void delete(Long menuId);
}
