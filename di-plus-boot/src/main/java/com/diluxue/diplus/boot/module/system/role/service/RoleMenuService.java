package com.diluxue.diplus.boot.module.system.role.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.google.common.collect.Lists;
import com.diluxue.diplus.boot.module.system.menu.dao.MenuDao;
import com.diluxue.diplus.boot.module.system.menu.domain.entity.MenuEntity;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuSimpleTreeVO;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuVO;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDao;
import com.diluxue.diplus.boot.module.system.role.dao.RoleMenuDao;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleMenuEntity;
import com.diluxue.diplus.boot.module.system.role.domain.dto.RoleMenuUpdateDTO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleMenuTreeVO;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.util.BeanUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.math.NumberUtils;

/**
 * 角色-菜单
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface RoleMenuService extends IService<RoleMenuEntity> {

    String updateRoleMenu(RoleMenuUpdateDTO roleMenuUpdateDTO);

    List<MenuVO> getMenuList(List<Long> roleIdList, Boolean administratorFlag);

    RoleMenuTreeVO getRoleSelectedMenu(Long roleId);

    /**
     * 查询当前全部有效未停用菜单并构建完整导航树，供角色功能授权与个人授权目录共用。
     *
     * @return 按原菜单排序构建的精简菜单树列表
     */
    List<MenuSimpleTreeVO> getMenuTree();
}
