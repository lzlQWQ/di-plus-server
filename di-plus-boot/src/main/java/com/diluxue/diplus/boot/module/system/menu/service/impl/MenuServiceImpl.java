package com.diluxue.diplus.boot.module.system.menu.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.google.common.collect.Lists;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.system.menu.constant.MenuTypeEnum;
import com.diluxue.diplus.boot.module.system.menu.dao.MenuDao;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuAddDTO;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuUpdateDTO;
import com.diluxue.diplus.boot.module.system.menu.domain.entity.MenuEntity;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuTreeVO;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuVO;
import com.diluxue.diplus.base.common.code.SystemErrorCode;
import com.diluxue.diplus.base.common.domain.EnableStatusUpdateDTO;
import com.diluxue.diplus.base.common.enumeration.EnableStatusEnum;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUrlVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.StringUtil;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.boot.module.system.menu.service.MenuService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.util.CollectionUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 菜单
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
@Slf4j
public class MenuServiceImpl extends ServiceImpl<MenuDao, MenuEntity> implements MenuService {

    /**
     * 菜单编码的最大字符数，与数据库 varchar(50) 和接口参数校验保持一致。
     */
    private static final int MENU_NO_MAX_LENGTH = 50;

    @Resource
    private List<RequestUrlVO> authUrl;

    /**
     * 仅更新菜单启用状态，保留并发修改的其他字段。
     * 执行流程：步骤一 -> 将目标状态转成菜单禁用标识 -> 步骤二 -> 按主键更新未删除的菜单 ->
     * 步骤三 -> 未命中记录时抛出异常，否则记录成功日志。
     *
     * @param dto 记录标识和目标启用状态
     * @throws BusinessException 菜单不存在或已删除时抛出
     */
    @Override
    public void updateStatus(EnableStatusUpdateDTO dto) {
        // 菜单表使用反向的禁用标识，不修改路由、父子关系和权限配置。
        MenuEntity entity = MenuEntity.builder().disabledFlag(EnableStatusEnum.DISABLED.equalsValue(dto.getStatus())).build();
        // 菜单实体未配置逻辑删除注解，更新时显式排除已删除记录。
        if (!super.update(entity, Wrappers.lambdaUpdate(MenuEntity.class)
                .eq(MenuEntity::getId, dto.getId())
                .eq(MenuEntity::getDeleted, DeletedEnum.NOT_DELETED.getValue()))) {
            // 将未命中的更新转换成明确的业务错误。
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "菜单不存在");
            // 记录操作对象，便于定位失效的列表项。
            log.error("#菜单管理 - #修改启用状态失败, #id: {}", dto.getId(), exception);
            throw exception;
        }
        // 按主键追踪启停操作。
        log.info("#菜单管理 - #修改启用状态成功, #id: {}", dto.getId());
    }

    /**
     * 新增菜单，并根据菜单类型规范化菜单编码。
     *
     * <p>执行流程：步骤一 -> 记录新增菜单日志并校验名称、前端权限字符串 ->
     * 步骤二 -> 目录或菜单校验并规范化菜单编码，功能点强制清空编码 ->
     * 步骤三 -> 复制请求字段为实体并插入数据库 -> 步骤四 -> 返回新菜单标识。</p>
     *
     * @param menuAddDTO 菜单新增参数
     * @return 新增菜单标识
     * @throws BusinessException 菜单名称、前端权限字符串或菜单编码不满足约束时抛出
     */
    public synchronized String addMenu(MenuAddDTO menuAddDTO) {
        // 记录新增菜单的业务入口，便于根据菜单名称追踪新增请求。
        log.info("菜单管理 - 新增菜单, menuName: {}", menuAddDTO.getMenuName());
        // 校验同级菜单名称，防止同一父菜单下出现重复名称。
        if (this.isMenuNameDuplicated(menuAddDTO.getMenuName(), menuAddDTO.getParentId(), null)) {
            // 构造名称重复异常，向调用方返回可修正的参数错误。
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "菜单名称已存在");
            // 记录名称校验失败，保留定位重复菜单所需的名称。
            log.error("菜单管理 - 校验菜单名称失败, menuName: {}", menuAddDTO.getMenuName(), exception);
            throw exception;
        }
        // 校验前端权限字符串，避免多个菜单关联同一前端权限标识。
        if (this.isWebPermsDuplicated(menuAddDTO.getWebPerms(), null)) {
            // 构造前端权限字符串重复异常，阻断冲突菜单落库。
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "前端权限字符串已存在");
            // 记录权限字符串校验失败，保留排查冲突所需的权限标识。
            log.error("菜单管理 - 校验前端权限字符串失败, webPerms: {}", menuAddDTO.getWebPerms(), exception);
            throw exception;
        }
        // 根据菜单类型规范化并校验编号，功能点会得到固定空字符串。
        String menuNo = this.normalizeAndValidateMenuNo(menuAddDTO.getMenuType(), menuAddDTO.getMenuNo(), null);
        // 将规范化后的编号回写请求对象，确保实体复制使用已校验值。
        menuAddDTO.setMenuNo(menuNo);
        // 复制经过全部校验的请求字段，构造待插入的菜单实体。
        MenuEntity menuEntity = BeanUtil.copy(menuAddDTO, MenuEntity.class);
        // 插入菜单实体，并由 MyBatis-Plus 回填新分配的主键。
        super.baseMapper.insert(menuEntity);
        return String.valueOf(menuEntity.getId());
    }

    /**
     * 更新菜单，并按照新菜单类型维护菜单编码。
     *
     * <p>执行流程：步骤一 -> 记录更新日志并查询目标菜单，校验其存在且未删除 ->
     * 步骤二 -> 校验名称、前端权限字符串、父子关系与菜单编码约束 ->
     * 步骤三 -> 复制规范化参数并按主键更新数据库 -> 步骤四 -> 返回空结果表示更新完成。</p>
     *
     * @param menuUpdateDTO 菜单更新参数
     * @return 更新完成后返回空结果
     * @throws BusinessException 菜单不存在、已删除或更新参数不满足约束时抛出
     */
    public synchronized String updateMenu(MenuUpdateDTO menuUpdateDTO) {
        // 记录更新菜单的业务入口，便于根据菜单标识追踪更新请求。
        log.info("菜单管理 - 更新菜单, menuId: {}", menuUpdateDTO.getId());
        // 查询目标菜单，用于拦截不存在或已经逻辑删除的更新。
        MenuEntity selectMenu = super.getById(menuUpdateDTO.getId());
        if (selectMenu == null) {
            // 构造菜单不存在异常，避免对无效菜单执行更新。
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "菜单不存在");
            // 记录菜单不存在错误，保留无法更新的菜单标识。
            log.error("菜单管理 - 查询菜单失败, menuId: {}", menuUpdateDTO.getId(), exception);
            throw exception;
        }
        // 拦截已逻辑删除的菜单，保证删除后的编号可以被新记录复用。
        if (DeletedEnum.DELETED.getValue().equals(selectMenu.getDeleted())) {
            // 构造菜单已删除异常，避免修改失效历史记录。
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "菜单已被删除");
            // 记录菜单已删除错误，保留无法更新的菜单标识。
            log.error("菜单管理 - 更新已删除菜单失败, menuId: {}", menuUpdateDTO.getId(), exception);
            throw exception;
        }
        // 校验同级菜单名称，排除当前菜单自身后防止名称冲突。
        if (this.isMenuNameDuplicated(menuUpdateDTO.getMenuName(), menuUpdateDTO.getParentId(), menuUpdateDTO.getId())) {
            // 构造名称重复异常，向调用方返回可修正的参数错误。
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "菜单名称已存在");
            // 记录名称校验失败，保留定位重复菜单所需的名称。
            log.error("菜单管理 - 校验菜单名称失败, menuName: {}", menuUpdateDTO.getMenuName(), exception);
            throw exception;
        }
        // 校验前端权限字符串，排除当前菜单自身后防止权限标识冲突。
        if (this.isWebPermsDuplicated(menuUpdateDTO.getWebPerms(), menuUpdateDTO.getId())) {
            // 构造前端权限字符串重复异常，阻断冲突菜单落库。
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "前端权限字符串已存在");
            // 记录权限字符串校验失败，保留排查冲突所需的权限标识。
            log.error("菜单管理 - 校验前端权限字符串失败, webPerms: {}", menuUpdateDTO.getWebPerms(), exception);
            throw exception;
        }
        // 校验父菜单不是当前菜单自身，防止菜单树出现自循环。
        if (menuUpdateDTO.getId().equals(menuUpdateDTO.getParentId())) {
            // 构造菜单树自循环异常，阻断非法父子关系。
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "上级菜单不能为自己");
            // 记录父菜单校验失败，保留当前菜单标识。
            log.error("菜单管理 - 校验父菜单失败, menuId: {}", menuUpdateDTO.getId(), exception);
            throw exception;
        }
        // 根据新菜单类型规范化并校验编号，功能点会得到固定空字符串。
        String menuNo = this.normalizeAndValidateMenuNo(menuUpdateDTO.getMenuType(), menuUpdateDTO.getMenuNo(), menuUpdateDTO.getId());
        // 将规范化后的编号回写请求对象，确保实体复制使用已校验值。
        menuUpdateDTO.setMenuNo(menuNo);
        // 复制经过全部校验的请求字段，构造待更新的菜单实体。
        MenuEntity menuEntity = BeanUtil.copy(menuUpdateDTO, MenuEntity.class);
        // 按菜单主键更新实体，完成菜单类型与编号的同步变更。
        super.baseMapper.updateById(menuEntity);
        return null;
    }

    /**
     * 根据菜单类型规范化并校验菜单编码。
     *
     * <p>执行流程：步骤一 -> 功能点直接返回空字符串，避免保存任何客户端传入编号 ->
     * 步骤二 -> 目录或菜单去除编号首尾空白并校验非空、长度 ->
     * 步骤三 -> 查询未删除目录和菜单中的同编号记录，更新时排除自身 -> 步骤四 -> 无冲突时返回规范化编号。</p>
     *
     * @param menuType 菜单类型
     * @param rawMenuNo 客户端提交的原始菜单编码
     * @param excludeMenuId 更新场景需要排除的当前菜单标识，新增场景传空
     * @return 功能点对应空字符串，目录或菜单对应去除首尾空白的编号
     * @throws BusinessException 菜单编码为空、超长或重复时抛出
     */
    private String normalizeAndValidateMenuNo(Integer menuType, String rawMenuNo, Long excludeMenuId) {
        // 判断当前菜单是否为功能点，功能点不允许保存菜单编码。
        boolean pointMenu = MenuTypeEnum.POINTS.getValue().equals(menuType);
        if (pointMenu) {
            return StringUtils.EMPTY;
        }
        // 去除目录或菜单编码首尾空白，统一后续唯一性比较的输入值。
        String menuNo = StringUtils.trim(rawMenuNo);
        // 校验目录或菜单的编号非空，避免默认空字符串参与唯一性约束。
        if (StringUtils.isBlank(menuNo)) {
            // 记录并抛出菜单编码为空异常，要求调用方补充业务编码。
            this.throwMenuNoValidationException("菜单编码不能为空", menuNo);
        }
        // 校验规范化编号长度，保护数据库 varchar(50) 字段约束。
        if (menuNo.length() > MENU_NO_MAX_LENGTH) {
            // 记录并抛出菜单编码超长异常，要求调用方缩短业务编码。
            this.throwMenuNoValidationException("菜单编码最多50个字符", menuNo);
        }
        // 查询未删除目录和菜单中的同编号记录，更新时会排除当前菜单自身。
        if (this.isMenuNoDuplicated(menuNo, excludeMenuId)) {
            // 记录并抛出菜单编码重复异常，阻断全局编码冲突。
            this.throwMenuNoValidationException("菜单编码已存在", menuNo);
        }
        return menuNo;
    }

    /**
     * 判断目录或菜单的菜单编码是否已被未删除记录使用。
     *
     * <p>执行流程：步骤一 -> 按数据库默认排序规则匹配菜单编码、未删除状态和目录/菜单类型 ->
     * 步骤二 -> 更新场景排除当前菜单标识 -> 步骤三 -> 根据匹配数量返回是否重复。</p>
     *
     * @param menuNo 已去除首尾空白的菜单编码
     * @param excludeMenuId 更新场景需要排除的当前菜单标识，新增场景传空
     * @return 存在相同编号的未删除目录或菜单时返回 true，否则返回 false
     */
    private boolean isMenuNoDuplicated(String menuNo, Long excludeMenuId) {
        // 使用 MyBatis-Plus 单表条件查询，复用数据库 utf8mb4_general_ci 的大小写不敏感比较规则。
        LambdaQueryWrapper<MenuEntity> queryWrapper = new LambdaQueryWrapper<MenuEntity>()
                .eq(MenuEntity::getMenuNo, menuNo)
                .in(MenuEntity::getMenuType, MenuTypeEnum.CATALOG.getValue(), MenuTypeEnum.MENU.getValue())
                .ne(excludeMenuId != null, MenuEntity::getId, excludeMenuId);
        Long duplicatedCount = getBaseMapper().selectCount(queryWrapper);
        return duplicatedCount != null && duplicatedCount > 0;
    }

    /**
     * 记录菜单编码参数错误并抛出业务异常。
     *
     * <p>执行流程：步骤一 -> 根据校验失败原因构造参数异常 ->
     * 步骤二 -> 记录包含菜单编码的错误日志 -> 步骤三 -> 抛出异常以终止当前新增或更新操作。</p>
     *
     * @param message 菜单编码校验失败原因
     * @param menuNo 导致校验失败的菜单编码
     * @throws BusinessException 始终抛出菜单编码参数异常
     */
    private void throwMenuNoValidationException(String message, String menuNo) {
        // 构造菜单编码参数异常，向调用方反馈可修正的具体原因。
        BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, message);
        // 记录菜单编码校验失败，保留排查重复或非法编码所需的业务编码。
        log.error("菜单管理 - 校验菜单编码失败, menuNo: {}", menuNo, exception);
        throw exception;
    }


    /**
     * 批量删除菜单
     *
     */
    public synchronized String batchDeleteMenu(List<Long> menuIdList, Long userId) {
        if (CollectionUtils.isEmpty(menuIdList)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "所选菜单不能为空");
        }
        super.baseMapper.deleteByMenuIdList(menuIdList, userId, DeletedEnum.DELETED.getValue());
        //孩子节点也需要删除
        this.recursiveDeleteChildren(menuIdList, userId);
        return null;
    }

    private void recursiveDeleteChildren(List<Long> menuIdList, Long userId) {
        List<Long> childrenMenuIdList = super.baseMapper.selectMenuIdByParentIdList(menuIdList);
        if (CollectionUtil.isEmpty(childrenMenuIdList)) {
            return;
        }
        super.baseMapper.deleteByMenuIdList(childrenMenuIdList, userId, DeletedEnum.DELETED.getValue());
        recursiveDeleteChildren(childrenMenuIdList, userId);
    }

    /**
     * 判断菜单名称是否重复
     *
     * <p>执行流程：</p>
     * 步骤一 -> 根据菜单名称与父菜单ID查询未被删除的菜单记录；<br>
     * 步骤二 -> 若 excludeMenuId 为 null 表示新增场景，存在记录即重复；<br>
     * 步骤三 -> 若 excludeMenuId 不为 null 表示更新场景，存在记录且其ID与 excludeMenuId 不同即重复。
     *
     * @param menuName      菜单名称
     * @param parentId      父菜单ID
     * @param excludeMenuId 需要排除的菜单ID，新增场景传 null，更新场景传当前菜单ID
     * @return true 重复 false 未重复
     */
    private boolean isMenuNameDuplicated(String menuName, Long parentId, Long excludeMenuId) {
        // 根据菜单名称与父菜单ID查询未被删除的菜单
        MenuEntity menu = super.baseMapper.getByMenuName(menuName, parentId, DeletedEnum.NOT_DELETED.getValue());
        if (excludeMenuId == null) {
            return menu != null;
        }
        return menu != null && menu.getId().longValue() != excludeMenuId.longValue();
    }

    /**
     * 判断前端权限字符串是否重复
     *
     * <p>执行流程：</p>
     * 步骤一 -> 若 webPerms 为空则直接返回未重复；<br>
     * 步骤二 -> 根据前端权限字符串查询未被删除的菜单记录；<br>
     * 步骤三 -> 若 excludeMenuId 为 null 表示新增场景，存在记录即重复；<br>
     * 步骤四 -> 若 excludeMenuId 不为 null 表示更新场景，存在记录且其ID与 excludeMenuId 不同即重复。
     *
     * @param webPerms      前端权限字符串
     * @param excludeMenuId 需要排除的菜单ID，新增场景传 null，更新场景传当前菜单ID
     * @return true 重复 false 未重复
     */
    private boolean isWebPermsDuplicated(String webPerms, Long excludeMenuId) {
        if (StringUtil.isEmpty(webPerms)) {
            return false;
        }

        // 根据前端权限字符串查询未被删除的菜单
        MenuEntity menu = super.baseMapper.getByWebPerms(webPerms, DeletedEnum.NOT_DELETED.getValue());
        if (excludeMenuId == null) {
            return menu != null;
        }
        return menu != null && menu.getId().longValue() != excludeMenuId.longValue();
    }

    /**
     * 查询菜单列表
     *
     */
    public List<MenuVO> queryMenuList(Boolean disabledFlag) {
        List<MenuVO> menuVOList = super.baseMapper.queryMenuList(0, disabledFlag, null);
        //根据ParentId进行分组
        Map<Long, List<MenuVO>> parentMap = menuVOList.stream().collect(Collectors.groupingBy(MenuVO::getParentId, Collectors.toList()));
        return this.filterNoParentMenu(parentMap, NumberUtils.LONG_ZERO);
    }

    /**
     * 过滤没有上级菜单的菜单列表
     *
     */
    private List<MenuVO> filterNoParentMenu(Map<Long, List<MenuVO>> parentMap, Long parentId) {
        // 获取本级菜单树List
        List<MenuVO> res = parentMap.getOrDefault(parentId, Lists.newArrayList());
        List<MenuVO> childMenu = Lists.newArrayList();
        // 循环遍历下级菜单
        res.forEach(e -> {
            List<MenuVO> menuList = this.filterNoParentMenu(parentMap, e.getId());
            childMenu.addAll(menuList);
        });
        res.addAll(childMenu);
        return res;
    }

    /**
     * 查询菜单树
     *
     * @param onlyMenu 不查询功能点
     */
    public List<MenuTreeVO> queryMenuTree(Boolean onlyMenu) {
        List<Integer> menuTypeList = Lists.newArrayList();
        if (onlyMenu) {
            menuTypeList = Lists.newArrayList(MenuTypeEnum.CATALOG.getValue(), MenuTypeEnum.MENU.getValue());
        }
        List<MenuVO> menuVOList = super.baseMapper.queryMenuList(0, null, menuTypeList);
        //根据ParentId进行分组
        Map<Long, List<MenuVO>> parentMap = menuVOList.stream().collect(Collectors.groupingBy(MenuVO::getParentId, Collectors.toList()));
        List<MenuTreeVO> menuTreeVOList = this.buildMenuTree(parentMap, NumberUtils.LONG_ZERO);
        return menuTreeVOList;
    }

    /**
     * 构建菜单树
     *
     */
    List<MenuTreeVO> buildMenuTree(Map<Long, List<MenuVO>> parentMap, Long parentId) {
        // 获取本级菜单树List
        List<MenuTreeVO> res = parentMap.getOrDefault(parentId, Lists.newArrayList()).stream()
                .map(e -> BeanUtil.copy(e, MenuTreeVO.class)).collect(Collectors.toList());
        // 循环遍历下级菜单
        res.forEach(e -> {
            e.setChildren(this.buildMenuTree(parentMap, e.getId()));
        });
        return res;
    }

    /**
     * 查询菜单详情
     *
     */
    public MenuVO getMenuDetail(Long menuId) {
        //校验菜单是否存在
        MenuEntity selectMenu = super.baseMapper.selectById(menuId);
        if (selectMenu == null) {
            throw new BusinessException(SystemErrorCode.SYSTEM_ERROR, "菜单不存在");
        }
        if (DeletedEnum.DELETED.getValue().equals(selectMenu.getDeleted())) {
            throw new BusinessException(SystemErrorCode.SYSTEM_ERROR, "菜单已被删除");
        }
        MenuVO menuVO = BeanUtil.copy(selectMenu, MenuVO.class);
        return menuVO;
    }

    /**
     * 获取系统所有请求路径
     */
    public List<RequestUrlVO> getAuthUrl() {
        return authUrl;
    }

}
