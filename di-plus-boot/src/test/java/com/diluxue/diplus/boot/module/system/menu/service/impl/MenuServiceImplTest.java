package com.diluxue.diplus.boot.module.system.menu.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.boot.module.system.menu.constant.MenuTypeEnum;
import com.diluxue.diplus.boot.module.system.menu.dao.MenuDao;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuAddDTO;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuUpdateDTO;
import com.diluxue.diplus.boot.module.system.menu.domain.entity.MenuEntity;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.domain.EnableStatusUpdateDTO;
import com.diluxue.diplus.base.common.enumeration.EnableStatusEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 菜单编号规则的 Service 单元测试。
 *
 * @author lzl
 * @since 2026/09/02
 */
class MenuServiceImplTest {

    /**
     * 用于模拟已有菜单和更新请求的固定菜单标识。
     */
    private static final Long MENU_ID = 100L;

    /**
     * 用于模拟顶级菜单的父菜单标识。
     */
    private static final Long ROOT_MENU_ID = 0L;

    /**
     * 目录或菜单可通过校验的标准菜单编号。
     */
    private static final String MENU_NO = "SYSTEM_MENU";

    /**
     * 用于覆盖去除首尾空白规则的带空白菜单编号。
     */
    private static final String PADDED_MENU_NO = " SYSTEM_MENU ";

    /**
     * 用于模拟功能点客户端非法提交编号的文本。
     */
    private static final String POINT_SUBMITTED_MENU_NO = "POINT_SHOULD_BE_CLEARED";

    /**
     * 菜单编号数据库字段允许的最大字符数。
     */
    private static final int MENU_NO_MAX_LENGTH = 50;

    /**
     * 用于验证长度越界的菜单编号字符数。
     */
    private static final int MENU_NO_OVER_LIMIT_LENGTH = MENU_NO_MAX_LENGTH + 1;

    /**
     * 被测菜单服务，用于执行新增和更新业务规则。
     */
    private MenuServiceImpl menuService;

    /**
     * 模拟菜单数据访问对象，用于验证持久化条件和写入结果。
     */
    private MenuDao menuDao;

    /**
     * 初始化菜单服务及其模拟数据访问对象。
     *
     * <p>执行流程：步骤一 -> 创建菜单数据访问对象 Mock ->
     * 步骤二 -> 创建待测菜单服务 -> 步骤三 -> 注入 Mock 并设置默认不存在重复编号。</p>
     */
    @BeforeEach
    void setUp() {
        // 初始化实体字段映射，使无 Spring 容器的单测也能解析 Lambda 查询条件。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), MenuEntity.class);
        // 创建菜单数据访问 Mock，使每个用例可独立控制数据库查询结果。
        menuDao = mock(MenuDao.class);
        // 创建不依赖 Spring 容器的菜单服务实例。
        menuService = new MenuServiceImpl();
        // 注入 Mock 数据访问对象，复用生产 ServiceImpl 的 MyBatis-Plus 调用链。
        ReflectionTestUtils.setField(menuService, "baseMapper", menuDao);
        // 设置默认编号查询结果为零，模拟不存在未删除的同编号目录或菜单。
        when(menuDao.selectCount(any())).thenReturn(0L);
    }

    /**
     * 验证启用状态与禁用标识方向、未删除限定及未命中处理。
     * 执行流程：步骤一 -> 模拟禁用成功 -> 步骤二 -> 验证写入字段和条件 -> 步骤三 -> 模拟记录不存在。
     */
    @Test
    void updatesOnlyMenuStatusAndRejectsMissingMenu() {
        // 采用列表确认后的禁用目标状态。
        EnableStatusUpdateDTO dto = new EnableStatusUpdateDTO();
        // 将目标定位到单个菜单并要求禁用。
        dto.setId(MENU_ID);
        dto.setStatus(EnableStatusEnum.DISABLED.getValue());
        // 首次写入命中，第二次模拟目标已被删除。
        when(menuDao.update(any(MenuEntity.class), any())).thenReturn(1, 0);
        // 提交列表状态变更。
        menuService.updateStatus(dto);
        // 捕获局部实体，检查禁用标识与菜单其他属性。
        ArgumentCaptor<MenuEntity> entity = ArgumentCaptor.forClass(MenuEntity.class);
        // 捕获条件，确保未按菜单树批量更新。
        ArgumentCaptor<Wrapper> filter = ArgumentCaptor.forClass(Wrapper.class);
        // 核对实际执行的更新内容与范围。
        verify(menuDao).update(entity.capture(), filter.capture());
        assertTrue(entity.getValue().getDisabledFlag());
        assertNull(entity.getValue().getMenuName());
        assertNull(entity.getValue().getWebPerms());
        assertTrue(filter.getValue().getSqlSegment().contains("id ="));
        assertTrue(filter.getValue().getSqlSegment().contains("deleted ="));
        // 目标已被删除时不能报告更新成功。
        assertThrows(BusinessException.class, () -> menuService.updateStatus(dto));
    }

    /**
     * 验证目录缺少菜单编号时新增失败。
     *
     * <p>执行流程：步骤一 -> 构造编号为空的目录新增参数 ->
     * 步骤二 -> 调用新增服务 -> 步骤三 -> 断言返回参数错误且未插入菜单。</p>
     */
    @Test
    void rejectsBlankMenuNoForCatalog() {
        // 构造缺失编号的目录新增参数，模拟前端未填写必填编号。
        MenuAddDTO addDTO = buildAddDTO(MenuTypeEnum.CATALOG, "   ");

        // 调用新增服务并捕获菜单编号为空导致的业务异常。
        BusinessException exception = assertThrows(BusinessException.class, () -> menuService.addMenu(addDTO));

        // 断言目录缺少编号时返回明确的参数错误消息。
        assertEquals("菜单编码不能为空", exception.getMessage());
        // 验证编号为空时不会将非法目录写入数据库。
        verify(menuDao, never()).insert(any(MenuEntity.class));
    }

    /**
     * 验证目录或菜单编号超过五十个字符时新增失败。
     *
     * <p>执行流程：步骤一 -> 构造超过数据库字段长度的菜单编号 ->
     * 步骤二 -> 调用新增服务 -> 步骤三 -> 断言返回长度错误且未插入菜单。</p>
     */
    @Test
    void rejectsOverlongMenuNoForMenu() {
        // 生成长度为字段上限加一的菜单编号，覆盖 Service 的防御性长度校验。
        String overlongMenuNo = "A".repeat(MENU_NO_OVER_LIMIT_LENGTH);
        // 构造携带超长编号的菜单新增参数。
        MenuAddDTO addDTO = buildAddDTO(MenuTypeEnum.MENU, overlongMenuNo);

        // 调用新增服务并捕获菜单编号超长导致的业务异常。
        BusinessException exception = assertThrows(BusinessException.class, () -> menuService.addMenu(addDTO));

        // 断言超长编号返回数据库字段长度对应的参数错误消息。
        assertEquals("菜单编码最多50个字符", exception.getMessage());
        // 验证超长编号不会写入数据库。
        verify(menuDao, never()).insert(any(MenuEntity.class));
    }

    /**
     * 验证未删除目录或菜单已有相同编号时新增失败。
     *
     * <p>执行流程：步骤一 -> 模拟数据库返回一个同编号匹配记录 ->
     * 步骤二 -> 调用新增服务 -> 步骤三 -> 断言返回重复错误且未插入菜单。</p>
     */
    @Test
    void rejectsDuplicateMenuNoForActiveCatalogOrMenu() {
        // 模拟未删除目录或菜单已占用相同编号的查询结果。
        when(menuDao.selectCount(any())).thenReturn(1L);
        // 构造使用已占用编号的目录新增参数。
        MenuAddDTO addDTO = buildAddDTO(MenuTypeEnum.CATALOG, MENU_NO);

        // 调用新增服务并捕获菜单编号重复导致的业务异常。
        BusinessException exception = assertThrows(BusinessException.class, () -> menuService.addMenu(addDTO));

        // 断言未删除目录或菜单占用编号时返回重复错误消息。
        assertEquals("菜单编码已存在", exception.getMessage());
        // 验证重复编号不会写入数据库。
        verify(menuDao, never()).insert(any(MenuEntity.class));
    }

    /**
     * 验证更新菜单时可保留自身编号，并将首尾空白规范化后落库。
     *
     * <p>执行流程：步骤一 -> 模拟当前未删除目录存在 ->
     * 步骤二 -> 构造同一编号且带首尾空白的更新参数 ->
     * 步骤三 -> 调用更新服务并断言更新实体使用规范化编号。</p>
     */
    @Test
    void updatesMenuWithItsOwnMenuNo() {
        // 模拟当前目录记录存在且未被逻辑删除。
        MenuEntity existingMenu = buildExistingMenu(MenuTypeEnum.CATALOG, MENU_NO, DeletedEnum.NOT_DELETED.getValue());
        // 设置查询结果，使更新流程能够校验目标菜单状态。
        when(menuDao.selectById(MENU_ID)).thenReturn(existingMenu);
        // 构造与当前目录同编号的更新参数，覆盖更新排除自身后的成功场景。
        MenuUpdateDTO updateDTO = buildUpdateDTO(MenuTypeEnum.CATALOG, PADDED_MENU_NO);

        // 调用更新服务，验证当前菜单不会被误判为重复记录。
        String result = menuService.updateMenu(updateDTO);
        // 捕获更新实体，验证已去除菜单编号的首尾空白。
        ArgumentCaptor<MenuEntity> entityCaptor = ArgumentCaptor.forClass(MenuEntity.class);
        // 验证服务按主键执行更新并取得待更新实体。
        verify(menuDao).updateById(entityCaptor.capture());
        // 读取最终更新实体，检查菜单编号与请求标识。
        MenuEntity updatedMenu = entityCaptor.getValue();

        // 断言更新完成并且菜单标识、规范化编号均符合预期。
        assertNull(result);
        assertEquals(MENU_ID, updatedMenu.getId());
        assertEquals(MENU_NO, updatedMenu.getMenuNo());
    }

    /**
     * 验证逻辑删除记录的编号可被目录或菜单复用。
     *
     * <p>执行流程：步骤一 -> 模拟同编号逻辑删除记录不参与重复查询 ->
     * 步骤二 -> 新增使用该编号的目录 -> 步骤三 -> 断言新增实体保留该编号且查询条件未重复设置删除状态。</p>
     */
    @Test
    void reusesMenuNoAfterLogicalDeletion() {
        // 构造使用历史已删除编号的目录新增参数。
        MenuAddDTO addDTO = buildAddDTO(MenuTypeEnum.CATALOG, MENU_NO);

        // 调用新增服务，模拟数据库仅统计未删除记录后允许编号复用。
        menuService.addMenu(addDTO);
        // 捕获 MyBatis-Plus 编号重复查询条件，检查业务包装器未重复添加逻辑删除过滤。
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<MenuEntity>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        // 验证服务执行了单表重复查询并取得其条件包装器。
        verify(menuDao).selectCount(wrapperCaptor.capture());
        // 读取生成的 SQL 条件片段，验证其只包含当前方法负责的业务条件。
        String sqlSegment = wrapperCaptor.getValue().getExpression().getNormal().getSqlSegment();
        // 捕获新增实体，验证历史删除编号可由新目录使用。
        ArgumentCaptor<MenuEntity> entityCaptor = ArgumentCaptor.forClass(MenuEntity.class);
        // 验证目录通过校验后写入数据库。
        verify(menuDao).insert(entityCaptor.capture());

        // 断言业务查询包含菜单编号且未手动设置逻辑删除条件，删除状态由 MyBatis-Plus 自动处理。
        assertTrue(sqlSegment.contains("menu_no"));
        assertFalse(sqlSegment.contains("deleted"));
        assertEquals(MENU_NO, entityCaptor.getValue().getMenuNo());
    }

    /**
     * 验证功能点提交任意菜单编号时会强制保存为空字符串。
     *
     * <p>执行流程：步骤一 -> 构造携带非法编号的功能点新增参数 ->
     * 步骤二 -> 调用新增服务 -> 步骤三 -> 断言写入实体编号为空且不执行目录/菜单重复查询。</p>
     */
    @Test
    void clearsSubmittedMenuNoForPoints() {
        // 构造携带客户端非法编号的功能点新增参数。
        MenuAddDTO addDTO = buildAddDTO(MenuTypeEnum.POINTS, POINT_SUBMITTED_MENU_NO);

        // 调用新增服务，使功能点编号在保存前统一清空。
        menuService.addMenu(addDTO);
        // 捕获新增实体，验证最终写入值不信任客户端提交内容。
        ArgumentCaptor<MenuEntity> entityCaptor = ArgumentCaptor.forClass(MenuEntity.class);
        // 验证功能点写入数据库。
        verify(menuDao).insert(entityCaptor.capture());

        // 断言功能点写入的菜单编号固定为空字符串。
        assertEquals("", entityCaptor.getValue().getMenuNo());
        // 验证功能点不参与目录或菜单的菜单编号唯一性查询。
        verify(menuDao, never()).selectCount(any());
    }

    /**
     * 验证功能点切换为目录时必须补填菜单编号。
     *
     * <p>执行流程：步骤一 -> 模拟当前功能点存在 ->
     * 步骤二 -> 构造菜单类型切换为目录但编号为空的更新参数 ->
     * 步骤三 -> 调用更新服务并断言参数错误且不更新数据库。</p>
     */
    @Test
    void requiresMenuNoWhenPointChangesToCatalog() {
        // 模拟当前功能点记录存在且未被逻辑删除。
        MenuEntity existingMenu = buildExistingMenu(MenuTypeEnum.POINTS, "", DeletedEnum.NOT_DELETED.getValue());
        // 设置查询结果，使更新流程进入类型切换校验。
        when(menuDao.selectById(MENU_ID)).thenReturn(existingMenu);
        // 构造缺失编号的目录更新参数，模拟功能点切换后未补填编号。
        MenuUpdateDTO updateDTO = buildUpdateDTO(MenuTypeEnum.CATALOG, " ");

        // 调用更新服务并捕获目录缺少菜单编号导致的业务异常。
        BusinessException exception = assertThrows(BusinessException.class, () -> menuService.updateMenu(updateDTO));

        // 断言功能点切换为目录时缺少编号返回明确的参数错误消息。
        assertEquals("菜单编码不能为空", exception.getMessage());
        // 验证类型切换参数不完整时不会更新数据库。
        verify(menuDao, never()).updateById(any(MenuEntity.class));
    }

    /**
     * 验证目录或菜单切换为功能点时清空原菜单编号。
     *
     * <p>执行流程：步骤一 -> 模拟当前目录存在 ->
     * 步骤二 -> 构造切换为功能点且携带任意编号的更新参数 ->
     * 步骤三 -> 调用更新服务并断言写入实体编号为空。</p>
     */
    @Test
    void clearsMenuNoWhenCatalogChangesToPoint() {
        // 模拟当前目录记录存在且未被逻辑删除。
        MenuEntity existingMenu = buildExistingMenu(MenuTypeEnum.CATALOG, MENU_NO, DeletedEnum.NOT_DELETED.getValue());
        // 设置查询结果，使更新流程能够校验当前目录状态。
        when(menuDao.selectById(MENU_ID)).thenReturn(existingMenu);
        // 构造切换为功能点且携带客户端编号的更新参数。
        MenuUpdateDTO updateDTO = buildUpdateDTO(MenuTypeEnum.POINTS, POINT_SUBMITTED_MENU_NO);

        // 调用更新服务，使类型切换时的旧编号被统一清空。
        menuService.updateMenu(updateDTO);
        // 捕获更新实体，验证功能点不会保留原目录编号。
        ArgumentCaptor<MenuEntity> entityCaptor = ArgumentCaptor.forClass(MenuEntity.class);
        // 验证切换后的功能点已执行数据库更新。
        verify(menuDao).updateById(entityCaptor.capture());

        // 断言切换为功能点后数据库写入的菜单编号固定为空字符串。
        assertEquals("", entityCaptor.getValue().getMenuNo());
        // 验证功能点切换不参与目录或菜单的菜单编号唯一性查询。
        verify(menuDao, never()).selectCount(any());
    }

    /**
     * 构造包含静态必填字段的菜单新增参数。
     *
     * <p>执行流程：步骤一 -> 创建新增参数对象 -> 步骤二 -> 设置类型、编号和所有静态必填字段 ->
     * 步骤三 -> 返回可直接调用 Service 的新增参数。</p>
     *
     * @param menuType 需要构造的菜单类型
     * @param menuNo 需要构造的菜单编号
     * @return 满足非编号静态参数约束的菜单新增参数
     */
    private MenuAddDTO buildAddDTO(MenuTypeEnum menuType, String menuNo) {
        // 创建菜单新增参数对象，承载待测新增请求。
        MenuAddDTO addDTO = new MenuAddDTO();
        // 设置用于通过既有名称校验的菜单名称。
        addDTO.setMenuName("菜单编号测试");
        // 将枚举转换为接口使用的菜单类型值。
        addDTO.setMenuType(menuType.getValue());
        // 设置待验证的原始菜单编号。
        addDTO.setMenuNo(menuNo);
        // 集中设置非编号的静态必填字段，避免干扰菜单编号规则验证。
        addDTO.setParentId(ROOT_MENU_ID);
        addDTO.setFrameFlag(Boolean.FALSE);
        addDTO.setCacheFlag(Boolean.FALSE);
        addDTO.setVisibleFlag(Boolean.TRUE);
        addDTO.setDisabledFlag(Boolean.FALSE);
        return addDTO;
    }

    /**
     * 构造包含静态必填字段的菜单更新参数。
     *
     * <p>执行流程：步骤一 -> 创建更新参数对象 -> 步骤二 -> 设置菜单标识、类型、编号和静态必填字段 ->
     * 步骤三 -> 返回可直接调用 Service 的更新参数。</p>
     *
     * @param menuType 需要更新为的菜单类型
     * @param menuNo 需要更新的菜单编号
     * @return 满足非编号静态参数约束的菜单更新参数
     */
    private MenuUpdateDTO buildUpdateDTO(MenuTypeEnum menuType, String menuNo) {
        // 创建菜单更新参数对象，承载待测更新请求。
        MenuUpdateDTO updateDTO = new MenuUpdateDTO();
        // 设置需要更新的菜单标识。
        updateDTO.setId(MENU_ID);
        // 设置用于通过既有名称校验的菜单名称。
        updateDTO.setMenuName("菜单编号测试");
        // 将枚举转换为接口使用的菜单类型值。
        updateDTO.setMenuType(menuType.getValue());
        // 设置待验证的原始菜单编号。
        updateDTO.setMenuNo(menuNo);
        // 集中设置非编号的静态必填字段，避免干扰菜单编号规则验证。
        updateDTO.setParentId(ROOT_MENU_ID);
        updateDTO.setFrameFlag(Boolean.FALSE);
        updateDTO.setCacheFlag(Boolean.FALSE);
        updateDTO.setVisibleFlag(Boolean.TRUE);
        updateDTO.setDisabledFlag(Boolean.FALSE);
        return updateDTO;
    }

    /**
     * 构造模拟数据库中已存在菜单的实体。
     *
     * <p>执行流程：步骤一 -> 创建菜单实体 -> 步骤二 -> 设置标识、类型、编号和删除状态 ->
     * 步骤三 -> 返回用于更新前置状态校验的菜单实体。</p>
     *
     * @param menuType 数据库中现有的菜单类型
     * @param menuNo 数据库中现有的菜单编号
     * @param deleted 数据库中现有的逻辑删除状态
     * @return 用于模拟数据库查询结果的菜单实体
     */
    private MenuEntity buildExistingMenu(MenuTypeEnum menuType, String menuNo, Integer deleted) {
        // 创建模拟数据库查询结果的菜单实体。
        MenuEntity menuEntity = new MenuEntity();
        // 集中设置更新前置校验所需的菜单标识、类型、编号和逻辑删除状态。
        menuEntity.setId(MENU_ID);
        menuEntity.setMenuType(menuType.getValue());
        menuEntity.setMenuNo(menuNo);
        menuEntity.setDeleted(deleted);
        return menuEntity;
    }
}
