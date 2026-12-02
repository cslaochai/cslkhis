package com.his.platform.service;

import com.his.platform.dto.BoardAuthSaveDTO;
import com.his.platform.vo.BoardAuthMatrixVO;

/**
 * 大屏授权：按岗位（角色）配置可见的墙屏。
 *
 * <p>数据落在 sys_role_menu，与角色管理里的菜单授权是同一份事实——这里只是把
 * 「大屏目录下 11 块屏」这一小段菜单单独拉出来做成矩阵，避免管理员在几百行菜单树里翻。
 */
public interface BoardAuthService {

    /** 矩阵：屏列表 + 每个角色当前勾选（管理员固定全选） */
    BoardAuthMatrixVO matrix();

    /** 保存某个角色的屏勾选：只动大屏目录这一段授权，不碰该角色其他菜单 */
    void save(BoardAuthSaveDTO saveDTO);
}
