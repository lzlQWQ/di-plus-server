package com.diluxue.diplus.boot.module.system.role.service.impl;

import com.diluxue.diplus.boot.module.system.role.service.RoleService;
import com.google.common.collect.Lists;
import jakarta.annotation.Resource;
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
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import org.springframework.context.annotation.Lazy;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.boot.module.system.role.service.RoleMenuService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.diluxue.diplus.boot.module.system.role.dao.UserRoleDao;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import org.springframework.context.annotation.Lazy;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.stream.Collectors;

/**
 * 角色-菜单
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
@Slf4j
public class RoleMenuServiceImpl extends ServiceImpl<RoleMenuDao, RoleMenuEntity> implements RoleMenuService {
    @Resource @Lazy private UserService userService;
    @Resource @Lazy private DataScopeResolver dataScopeResolver;
    @Resource private SessionRevocationService sessionRevocationService;

    @Resource
    private RoleDao roleDao;
    @Resource
    private MenuDao menuDao;
    @Resource
    private UserRoleDao userRoleDao;
    @Resource
    @Lazy
    private LoginManager loginManager;

    /**
     * 替换角色菜单授权，机构专属菜单由系统维护。
     * 执行流程：核验平台身份和目标角色；缺失或机构专属角色记录安全错误并拒绝 ->
     * 组装菜单关系并冻结受影响ADMIN账号 -> 删除旧关系，非空时保存新关系 ->
     * 事务提交后撤销旧授权会话；无事务时立即撤销，回滚不撤销。
     * @param roleMenuUpdateDTO 目标角色和完整菜单集合
     * @return 固定为空，保留原响应
     * @throws BusinessException 角色不存在或为机构专属角色
     */
    @Transactional(rollbackFor = Exception.class)
    public String updateRoleMenu(RoleMenuUpdateDTO roleMenuUpdateDTO) {
        dataScopeResolver.requireAdmin();
        Long roleId = roleMenuUpdateDTO.getRoleId();
        log.info("#角色菜单 - #更新授权开始, #roleId: {}", roleId);
        RoleEntity roleEntity = roleDao.selectById(roleId);
        if (roleEntity == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST);
        }
        List<RoleMenuEntity> roleMenuEntityList = Lists.newArrayList();
        for (Long menuId : roleMenuUpdateDTO.getMenuIdList()) {
            // 每个菜单建立独立关系，统一由现有批量保存分配主键。
            RoleMenuEntity relation = new RoleMenuEntity();
            // 固定目标角色，不能由菜单行覆盖。
            relation.setRoleId(roleId);
            // 当前菜单来自入口校验后的完整集合。
            relation.setMenuId(menuId);
            // 收集到同一事务批量写入。
            roleMenuEntityList.add(relation);
        }
        // 修改前冻结真实ADMIN目标，不能替换成操作者或USER。
        Set<Long> affectedIds = Set.copyOf(userRoleDao.selectAdminUserIdsByRoleId(roleId));
        // 无目标时不读账号，非空时批量固定提交后需要撤销的实体。
        List<UserEntity> affectedUsers = affectedIds.isEmpty() ? List.of() : userService.listByIds(affectedIds);
        // 清理旧授权后按完整新集合写入，空集合表示清空。
        super.baseMapper.deleteByRoleId(roleId);
        if (!roleMenuEntityList.isEmpty()) {
            // 所有新关系加入当前事务。
            this.saveBatch(roleMenuEntityList);
        }
        // 只在数据库提交成功后清授权；回滚保留原会话快照。
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            // 回调持有冻结目标，不依赖异步请求上下文。
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                /**
                 * 提交后撤销真实受影响账号的旧授权。
                 * 执行流程：关系提交 -> 调用统一会话撤销服务。
                 */
                @Override
                public void afterCommit() {
                    // 使用统一撤销能力同步清会话和权限缓存。
                    sessionRevocationService.revokeAuthorization(affectedUsers);
                }
            });
        } else {
            // 无事务调用的授权已写入，立即撤销旧会话和缓存。
            sessionRevocationService.revokeAuthorization(affectedUsers);
        }
        return null;
    }

    /**
     * 根据角色id集合，查询其所有的菜单权限
     *
     */
    public List<MenuVO> getMenuList(List<Long> roleIdList, Boolean administratorFlag) {
        //管理员返回所有菜单
        if(administratorFlag){
            List<MenuEntity> menuEntityList = super.baseMapper.selectMenuListByRoleIdList(Lists.newArrayList(), DeletedEnum.NOT_DELETED.getValue());
            return BeanUtil.copyList(menuEntityList, MenuVO.class);
        }
        //非管理员 无角色 返回空菜单
        if (CollectionUtils.isEmpty(roleIdList)) {
            return new ArrayList<>();
        }
        List<MenuEntity> menuEntityList = super.baseMapper.selectMenuListByRoleIdList(roleIdList, DeletedEnum.NOT_DELETED.getValue());
        return BeanUtil.copyList(menuEntityList, MenuVO.class);
    }


    /**
     * 获取角色关联菜单权限
     *
     */
    public RoleMenuTreeVO getRoleSelectedMenu(Long roleId) {
        RoleMenuTreeVO res = new RoleMenuTreeVO();
        res.setRoleId(roleId);
        //查询角色ID选择的菜单权限
        List<Long> selectedMenuId = super.baseMapper.queryMenuIdByRoleId(roleId);
        res.setSelectedMenuId(selectedMenuId);
        //查询菜单权限
        List<MenuVO> menuVOList = menuDao.queryMenuList(0, Boolean.FALSE, null);
        Map<Long, List<MenuVO>> parentMap = menuVOList.stream().collect(Collectors.groupingBy(MenuVO::getParentId, Collectors.toList()));
        List<MenuSimpleTreeVO> menuTreeList = this.buildMenuTree(parentMap, NumberUtils.LONG_ZERO);
        res.setMenuTreeList(menuTreeList);
        return res;
    }

    /**
     * 构建菜单树
     *
     */
    private List<MenuSimpleTreeVO> buildMenuTree(Map<Long, List<MenuVO>> parentMap, Long parentId) {
        // 获取本级菜单树List
        List<MenuSimpleTreeVO> res = parentMap.getOrDefault(parentId, Lists.newArrayList()).stream()
                .map(e -> BeanUtil.copy(e, MenuSimpleTreeVO.class)).collect(Collectors.toList());
        // 循环遍历下级菜单
        res.forEach(e -> {
            e.setChildren(this.buildMenuTree(parentMap, e.getId()));
        });
        return res;
    }
}
