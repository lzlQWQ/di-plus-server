package com.diluxue.diplus.boot.module.business.material.development.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.development.dao.DevelopmentDao;
import com.diluxue.diplus.boot.module.business.material.development.dao.DevelopmentLineDao;
import com.diluxue.diplus.boot.module.business.material.development.dao.DevelopmentTemporaryDao;
import com.diluxue.diplus.boot.module.business.material.development.domain.dto.*;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.*;
import com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentLineVO;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemService;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemAddDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import java.util.Map;
import org.mockito.ArgumentCaptor;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemVO;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialColorTypeHandler;
import com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentVO;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemSpecDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemSpecEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.ArrayList;
import java.util.Set;
import org.springframework.dao.DuplicateKeyException;
import jakarta.validation.Validation;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import java.io.IOException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.SimpleTransactionStatus;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 开发单来源、临时档案、权限与逐行办理回归，使用内存中的授权和持久层替身。
 * @author Codex
 * @since 2026/12/30
 */
class DevelopmentWorkflowTest {
    /** 每次用例单独设置的访问范围。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    /** 已授权的部门及创建人上下文。 */
    private final RequestUser user = mock(RequestUser.class);
    /** 按场景撤销操作授权。 */
    private final UserPermission rights = new UserPermission();
    /** 模拟不同主体的实时字段授权。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 主单及其锁定读取。 */
    private final DevelopmentDao dao = mock(DevelopmentDao.class);
    /** 仅返回授权面料。 */
    private final MaterialItemDao materials = mock(MaterialItemDao.class);
    /** 独立复核默认规格。 */
    private final MaterialItemSpecDao specs = mock(MaterialItemSpecDao.class);
    /** 不访问实际页面设计或发号后端。 */
    private final PageDesignService design = mock(PageDesignService.class);
    /** 新建时核对所用的业务场景。 */
    private final BizNoUtil numbers = mock(BizNoUtil.class);
    /** 档案主键和版本始终由持久层替身返回。 */
    private final MaterialItemEntity material = new MaterialItemEntity();
    /** 独立临时表，不能通过正式档案接口创建。 */
    private final DevelopmentTemporaryDao temporary = mock(DevelopmentTemporaryDao.class);
    /** 原单明细受控更新。 */
    private final DevelopmentLineDao lines = mock(DevelopmentLineDao.class);
    /** 仅校验分类，避免触及原系统。 */
    private final MaterialCategoryService categories = mock(MaterialCategoryService.class);
    /** 核验字典单位和换算。 */
    private final MaterialConversionService conversions = mock(MaterialConversionService.class);
    /** 核验正式面料通过统一业务入口创建。 */
    private final MaterialItemService archive = mock(MaterialItemService.class);
    /** 人员回显遵循系统员工范围。 */
    private final UserService users = mock(UserService.class);
    /** 使用真实受控查询包装器验证数据范围。 */
    private final DevelopmentService service = new DevelopmentService(dao, materials, specs,
            new DataScopeOperations(resolver), resolver, design, fields, numbers, users, null,
            temporary, lines, categories, conversions, archive);

    /** 初始化表和授权 -> 设置档案 -> 各测试按需要撤销具体权限。 */
    @BeforeEach
    void setup() {
        // 此处不启动数据库，单独注册 MyBatis 元数据用于解析属性。
        for (var type : List.of(MaterialItemEntity.class, MaterialItemSpecEntity.class, DevelopmentEntity.class,
                DevelopmentTemporaryEntity.class, DevelopmentLineEntity.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "development"), type);
            }
        }
        // 非管理员账号必须有明确授权。
        when(user.getDepartmentId()).thenReturn(4L);
        when(user.getUserId()).thenReturn(8L);
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> rights);
        rights.setPermissionList(List.of("material:development:query", "material:development:add",
                "material:development:update", "material:item:query", "material:development:temporary",
                "material:category:query", "material:development:lineApprove", "material:development:lineReject",
                "material:development:archive", "material:item:add", "material:development:revoke",
                "material:development:temporaryEdit"));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 8L, List.of(), 4L));
        // 历史面料有两个规格，先不设默认值。
        material.setCode("WL-01");
        material.setId(30L);
        material.setVersion(2);
        material.setName("斜纹");
        material.setComposition("纯棉");
        material.setGramWeight(BigDecimal.ZERO);
        material.setSpecifications(List.of("常规", "薄款"));
        when(materials.selectOne(any())).thenReturn(material);
        when(materials.lockVersion(eq(30L), any())).thenReturn(2);
        when(materials.exists(any())).thenReturn(true);
    }

    /** 请求结束 -> 清理身份与授权，防止后续测试串号。 */
    @AfterEach
    void close() {
        RequestUtil.remove();
    }

    /** 按正式档案规则构造一组可辨识的色号和名称。 */
    private static MaterialItemParts.Color color(String code, String name, int order) {
        var item = new MaterialItemParts.Color();
        item.setCode(code);
        item.setName(name);
        item.setSortOrder(order);
        return item;
    }

    /** 生成可核验的临时资料 -> 第二个同名来源保留不同主键。 */
    private DevelopmentTemporaryEntity source(long id) {
        // 允许同名但禁止按名称复用正式结果。
        var row = new DevelopmentTemporaryEntity();
        row.setId(id);
        row.setTemporaryCode("LM-" + id);
        row.setVersion(3);
        row.setName("同名面料");
        row.setCategoryId(42L);
        row.setPurchaseUnitId(7L);
        row.setProcessUnitId(7L);
        row.setCostPrice(BigDecimal.ZERO);
        row.setColors(List.of(color("02", "湖蓝", 0), color("02", "深蓝", 1)));
        row.setSpec("规格-" + id);
        return row;
    }

    /** 生成原始选择 -> 由测试按需更改版本、顺序或重复项。 */
    private DevelopmentLineAddDTO selectedSource(long id) {
        var selected = new DevelopmentLineAddDTO();
        selected.setTemporaryId(id);
        selected.setTemporaryVersion(3);
        selected.setRowExtensions(Map.of("note", List.of("试样")));
        return selected;
    }

    /** 生成两条临时来源 -> 按相反顺序勾选 -> 固定单头和明细发号。 */
    private DevelopmentAddDTO fromTemporaries() {
        var input = new DevelopmentAddDTO();
        input.setName("布样");
        input.setFillDate(LocalDate.of(2026, 12, 30));
        input.setLines(List.of(selectedSource(12L), selectedSource(11L)));
        // 读取按主键序，持久化按勾选序。
        when(dao.sources(any(), any(), eq(true))).thenReturn(List.of(source(11), source(12)));
        when(numbers.generateOrderNo(BizOrderTypeEnum.MATERIAL_DEVELOPMENT)).thenReturn("MD-01");
        when(dao.insert(any(DevelopmentEntity.class))).thenAnswer(invocation -> {
            invocation.<DevelopmentEntity>getArgument(0).setId(51L);
            return 1;
        });
        when(lines.insert(any(DevelopmentLineEntity.class))).thenAnswer(invocation -> {
            var row = invocation.<DevelopmentLineEntity>getArgument(0);
            row.setId(row.getTemporaryId() + 10L);
            return 1;
        });
        return input;
    }

    /** 设置横向审批数据 -> 允许按场景改变行状态。 */
    private DevelopmentLineEntity line(long id) {
        var entry = new DevelopmentLineEntity();
        entry.setId(id);
        entry.setTemporaryId(id - 10L);
        entry.setDevelopmentId(51L);
        entry.setVersion(6);
        entry.setQualityState("PENDING");
        entry.setColorState("PENDING");
        entry.setPriceState("PENDING");
        return entry;
    }

    /** 构造选中行 -> 真实主键和版本用于拒绝跨单及旧值。 */
    private DevelopmentLineActionDTO.Target selectedLine(long id) {
        var target = new DevelopmentLineActionDTO.Target();
        target.setId(id);
        target.setVersion(6);
        return target;
    }

    /** 先锁单头 -> 读取两条原行 -> 装配对应临时资料。 */
    private DevelopmentLineActionDTO selection(String status) {
        var doc = new DevelopmentEntity();
        doc.setId(51L);
        doc.setVersion(5);
        doc.setStatus(status);
        doc.setName("开发单");
        when(dao.lock(eq(51L), any())).thenReturn(doc);
        when(dao.selectOne(any())).thenReturn(doc);
        when(dao.lines(eq(51L), any(), anyBoolean())).thenReturn(List.of(line(21), line(22)));
        when(dao.sources(any(), any(), anyBoolean())).thenReturn(List.of(source(11), source(12)));
        when(dao.update(any(DevelopmentEntity.class), any())).thenReturn(1);
        when(lines.update(any(DevelopmentLineEntity.class), any())).thenReturn(1);
        var action = new DevelopmentLineActionDTO();
        action.setId(51L);
        action.setVersion(5);
        action.setLines(List.of(selectedLine(22), selectedLine(21)));
        return action;
    }

    /** 使用方法本身的事务注解与真实 Spring 拦截器，只替换事务管理器和底层持久层。 */
    private DevelopmentService transactional(PlatformTransactionManager manager) {
        when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var interceptor = new TransactionInterceptor();
        interceptor.setTransactionManager(manager);
        interceptor.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
        interceptor.afterPropertiesSet();
        var proxy = new ProxyFactory(service);
        proxy.setProxyTargetClass(true);
        proxy.addAdvice(interceptor);
        return (DevelopmentService) proxy.getProxy();
    }

    /** 断言边界收到一次回滚通知，持久化是否回滚仍需真实事务另验。 */
    private void rolledBack(PlatformTransactionManager manager, int isolation) {
        verify(manager).getTransaction(argThat(tx -> tx != null && !tx.isReadOnly() && tx.getIsolationLevel() == isolation));
        verify(manager).rollback(any());
        verify(manager, never()).commit(any());
    }

    /** 注册所有新模型 -> 使用真实字段序列化器 -> 递归验证临时料及行审批权限。 */
    @Test
    void registryFiltersNestedRowsAndSensitiveColumns() {
        // 使用真实来源模型，缺失任何映射都应在注册时暴露。
        var registry = new FieldAccess(DevelopmentVO.class, DevelopmentVO.Create.class, DevelopmentVO.Source.class,
                DevelopmentAddDTO.class, DevelopmentUpdateDTO.class, DevelopmentLineVO.class, DevelopmentLineAddDTO.class,
                DevelopmentLineUpdateDTO.class, DevelopmentTemporaryAddDTO.class, DevelopmentTemporaryUpdateDTO.class,
                MaterialItemVO.class, MaterialItemParts.SpecView.class);
        assertTrue(registry.definition("materialDevelopmentCreate", "lines").editable());
        assertFalse(registry.definition("materialDevelopment", "temporaryCode").editable());
        assertFalse(registry.definition("materialDevelopment", "archived").editable());
        var mapper = JsonMapper.builder().addModule(registry.jacksonModule()).build();
        var row = new DevelopmentLineVO();
        row.setPriceReason("受限说明");
        row.setCostPrice(BigDecimal.TEN);
        row.setTemporaryCode("LM-01");
        row.setQualityState("APPROVED");
        var doc = new DevelopmentVO();
        doc.setLines(List.of(row));
        rights.setFieldPermissions(List.of(
                new UserPermission.FieldGrant("materialDevelopment", "lines", true, false),
                new UserPermission.FieldGrant("materialDevelopment", "qualityState", true, false)));
        var visible = mapper.valueToTree(doc).path("lines").get(0);
        assertEquals("APPROVED", visible.path("qualityState").asText());
        assertFalse(visible.has("priceReason") || visible.has("costPrice") || visible.has("temporaryCode"));
        // 单独拥有子项查看权不能突破父组。
        rights.setFieldPermissions(List.of(new UserPermission.FieldGrant("materialItem", "costPrice", true, false)));
        assertFalse(mapper.valueToTree(doc).has("lines"));
    }

    /** 校验批量请求边界 -> 零行、超量和无效嵌套字段在入参层被拦截。 */
    @Test
    void validatesInputAndPreservesOptionalIndependentEntry() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            var input = fromTemporaries();
            assertTrue(validator.validate(input).isEmpty());
            input.getLines().get(0).setTemporaryVersion(-1);
            assertFalse(validator.validate(input).isEmpty());
            input.setLines(java.util.Collections.nCopies(101, selectedSource(1)));
            assertFalse(validator.validate(input).isEmpty());
            input.setLines(null);
            assertTrue(validator.validate(input).isEmpty());
            var action = selection("DRAFT");
            action.setLines(List.of());
            assertFalse(validator.validate(action).isEmpty());
            var draft = new DevelopmentTemporaryAddDTO();
            draft.setCostPrice(BigDecimal.valueOf(-1));
            assertFalse(validator.validate(draft).isEmpty());
        }
    }

    /** 新增待开发记录 -> 必须验证分类、换算、色号 -> 仅写临时资料。 */
    @Test
    void temporaryNeverCreatesAnOrdinaryArchiveOrPurchasableId() {
        var input = new DevelopmentTemporaryAddDTO();
        input.setName("  试样  ");
        input.setCategoryId(42L);
        input.setPurchaseUnitId(7L);
        input.setProcessUnitId(7L);
        input.setColors(List.of(color("02", "湖蓝", 151), color("02", "深蓝", 42)));
        when(materials.categoryAccessory(42L)).thenReturn(true, false);
        when(numbers.generateOrderNo(BizOrderTypeEnum.MATERIAL_TEMPORARY)).thenReturn("LM-A");
        when(temporary.insert(any(DevelopmentTemporaryEntity.class))).thenAnswer(invocation -> {
            var row = invocation.<DevelopmentTemporaryEntity>getArgument(0);
            assertEquals("试样", row.getName());
            assertEquals(4L, row.getDepartmentId());
            assertEquals("LM-A", row.getTemporaryCode());
            assertEquals(List.of(color("02", "湖蓝", 0), color("02", "深蓝", 1)), row.getColors());
            row.setId(12L);
            return 1;
        });
        assertThrows(BusinessException.class, () -> service.createTemporary(input));
        verifyNoInteractions(numbers);
        assertEquals("12", service.createTemporary(input));
        verify(conversions).verifyPair(7L, 7L, null, null);
        verifyNoInteractions(archive, dao, lines);
        verify(materials, never()).insert(any(MaterialItemEntity.class));
    }

    /** 多选转单 -> 一头多行 -> 勾选顺序和行动态值绑定正确。 */
    @Test
    void multipleSelectionsCreateOneDraftInUserOrder() {
        var input = fromTemporaries();
        assertEquals("51", service.create(input));
        var header = ArgumentCaptor.forClass(DevelopmentEntity.class);
        verify(dao).insert(header.capture());
        assertNull(header.getValue().getMaterialId());
        assertEquals("DRAFT", header.getValue().getStatus());
        var captured = ArgumentCaptor.forClass(DevelopmentLineEntity.class);
        verify(lines, times(2)).insert(captured.capture());
        assertEquals(List.of(12L, 11L), captured.getAllValues().stream().map(DevelopmentLineEntity::getTemporaryId).toList());
        assertTrue(captured.getAllValues().stream().allMatch(row -> row.getDevelopmentId().equals(51L)
                && row.getMaterialId() == null && "PENDING".equals(row.getQualityState())));
        verify(design).saveRows("materialDevelopment", 51L, "lines", input.getLines(),
                java.util.Collections.nCopies(2, null), List.of(22L, 21L), true);
        verifyNoInteractions(archive);
    }

    /** 选中临时料过期、被占用、重复、越界、同时指定其他正式来源 -> 全部在发号前被拒绝。 */
    @Test
    void validatesEveryTemporaryBeforeIssuingHeader() {
        var input = fromTemporaries();
        input.setMaterialId(30L);
        assertThrows(BusinessException.class, () -> service.create(input));
        input.setMaterialId(null);
        input.setLines(List.of(selectedSource(11L), selectedSource(11L)));
        assertThrows(BusinessException.class, () -> service.create(input));
        input.setLines(List.of(selectedSource(11L), selectedSource(12L)));
        input.getLines().get(1).setTemporaryVersion(2);
        assertThrows(BusinessException.class, () -> service.create(input));
        input.getLines().get(1).setTemporaryVersion(3);
        when(lines.exists(any())).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.create(input));
        when(dao.sources(any(), any(), eq(true))).thenReturn(List.of(source(11)));
        assertThrows(BusinessException.class, () -> service.create(input));
        verifyNoInteractions(numbers);
        verify(dao, never()).insert(any(DevelopmentEntity.class));
    }

    /** 唯一索引并发冲突 -> 抛出业务异常，交给同一事务回滚主单和已写入的首行。 */
    @Test
    void collisionOnLastLineFailsWithoutPublishingRowFields() {
        var input = fromTemporaries();
        doReturn(1).doThrow(new DuplicateKeyException("duplicate")).when(lines).insert(any(DevelopmentLineEntity.class));
        var manager = mock(PlatformTransactionManager.class);
        var proxy = transactional(manager);
        var failure = assertThrows(BusinessException.class, () -> proxy.create(input));
        assertFalse(failure.getMessage().contains("duplicate"));
        verify(dao).insert(any(DevelopmentEntity.class));
        verify(lines, times(2)).insert(any(DevelopmentLineEntity.class));
        verify(design, never()).saveRows(any(), any(), any(), any(), any(), any(), anyBoolean());
        rolledBack(manager, TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    /** 全部主从记录已写入后，明细扩展保存失败必须通知同一事务回滚。 */
    @Test
    void extensionFailureRollsBackAlreadyInsertedRows() {
        var input = fromTemporaries();
        var failure = new IllegalArgumentException("合成的明细扩展保存失败");
        when(design.saveRows("materialDevelopment", 51L, "lines", input.getLines(),
                java.util.Collections.nCopies(2, null), List.of(22L, 21L), true)).thenThrow(failure);
        var manager = mock(PlatformTransactionManager.class);
        var proxy = transactional(manager);

        assertSame(failure, assertThrows(IllegalArgumentException.class, () -> proxy.create(input)));
        verify(dao).insert(any(DevelopmentEntity.class));
        verify(lines, times(2)).insert(any(DevelopmentLineEntity.class));
        verifyNoInteractions(archive);
        rolledBack(manager, TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    /** 第二次建档成功但回填正式键失败，首行及两份新档都必须在回滚边界内。 */
    @Test
    void lastArchiveLinkConflictRollsBackBothCreations() {
        var input = selection("DRAFT");
        when(archive.create(any())).thenReturn("401", "402");
        when(lines.update(any(DevelopmentLineEntity.class), any())).thenReturn(1, 0);
        var manager = mock(PlatformTransactionManager.class);
        var proxy = transactional(manager);

        assertThrows(BusinessException.class, () -> proxy.archiveLines(input));
        var order = inOrder(archive, lines, manager);
        order.verify(archive).create(any());
        order.verify(lines).update(argThat((DevelopmentLineEntity row) -> Long.valueOf(401L).equals(row.getMaterialId())), any());
        order.verify(archive).create(any());
        order.verify(lines).update(argThat((DevelopmentLineEntity row) -> Long.valueOf(402L).equals(row.getMaterialId())), any());
        order.verify(manager).rollback(any());
        verify(dao, never()).update(any(DevelopmentEntity.class), any());
        rolledBack(manager, TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    /** 两行审批更新成功后，单头条件更新失败必须请求整批回滚。 */
    @Test
    void headerConflictRollsBackBothLineApprovals() {
        var input = selection("DRAFT");
        input.setDimensions(List.of(DevelopmentDimension.QUALITY));
        when(dao.update(any(DevelopmentEntity.class), any())).thenReturn(0);
        var manager = mock(PlatformTransactionManager.class);
        var proxy = transactional(manager);

        assertThrows(BusinessException.class, () -> proxy.approveLines(input));
        var order = inOrder(lines, dao, manager);
        order.verify(lines, times(2)).update(any(DevelopmentLineEntity.class), any());
        order.verify(dao).update(any(DevelopmentEntity.class), any());
        order.verify(manager).rollback(any());
        rolledBack(manager, TransactionDefinition.ISOLATION_DEFAULT);
    }

    /** 跨单、旧行、重复行或末行失权 -> 无一行可被部分通过。 */
    @Test
    void refusesCrossDocumentDuplicateStaleOrMissingSourceBeforeWriting() {
        var input = selection("DRAFT");
        input.setDimensions(List.of(DevelopmentDimension.QUALITY));
        input.setLines(List.of(selectedLine(21), selectedLine(23)));
        assertThrows(BusinessException.class, () -> service.approveLines(input));
        input.setLines(List.of(selectedLine(21), selectedLine(21)));
        assertThrows(BusinessException.class, () -> service.approveLines(input));
        input.setLines(List.of(selectedLine(21), selectedLine(22)));
        input.getLines().get(1).setVersion(2);
        assertThrows(BusinessException.class, () -> service.approveLines(input));
        input.getLines().get(1).setVersion(6);
        when(dao.sources(any(), any(), eq(true))).thenReturn(List.of(source(11)));
        assertThrows(BusinessException.class, () -> service.approveLines(input));
        verifyNoInteractions(lines, archive);
        verify(dao, never()).update(any(DevelopmentEntity.class), any());
    }

    /** 已通过维度拒绝重复审批及驳回 -> 未选维度或价格无权不影响质量单独通过。 */
    @Test
    void passedDimensionCannotBeRepeatedButIndependentQualityMayPass() {
        var input = selection("DRAFT");
        var last = line(21L);
        last.setPriceState("APPROVED");
        last.setQualityState("REJECTED");
        when(dao.lines(eq(51L), any(), eq(true))).thenReturn(List.of(last, line(22L)));
        input.setDimensions(List.of(DevelopmentDimension.PRICE, DevelopmentDimension.QUALITY));
        assertThrows(BusinessException.class, () -> service.approveLines(input));
        input.setReason("有误");
        assertThrows(BusinessException.class, () -> service.rejectLines(input));
        verifyNoInteractions(lines);
        // 重提只办质量，检查实际更新 SQL，不能误改已通过价格。
        input.setReason(null);
        input.setDimensions(List.of(DevelopmentDimension.QUALITY));
        when(fields.canView("materialItem", "costPrice")).thenReturn(false);
        service.approveLines(input);
        ArgumentCaptor<LambdaUpdateWrapper<DevelopmentLineEntity>> condition = ArgumentCaptor.captor();
        verify(lines, times(2)).update(any(DevelopmentLineEntity.class), condition.capture());
        for (var wrapper : condition.getAllValues()) {
            var assignments = wrapper.getSqlSet();
            assertTrue(assignments.contains("quality_state") && assignments.contains("quality_reason"));
            assertFalse(assignments.contains("price_") || assignments.contains("color_"));
            assertTrue(wrapper.getSqlSegment().contains("quality_state") && wrapper.getSqlSegment().contains("development_id"));
            assertTrue(wrapper.getParamNameValuePairs().containsValue("APPROVED"));
        }
        verify(dao).update(any(DevelopmentEntity.class), any());
    }

    /** 拒绝空意见、重复维度、缺少专用权限 -> 允许有权用户同时处理两个维度。 */
    @Test
    void rejectsWithReasonOnlyForSelectedRowsAndDimensions() {
        var input = selection("DRAFT");
        input.setDimensions(List.of(DevelopmentDimension.PRICE, DevelopmentDimension.COLOR));
        input.setLines(List.of(selectedLine(22)));
        assertThrows(BusinessException.class, () -> service.rejectLines(input));
        input.setReason("  需重新核价  ");
        when(fields.canEdit("materialDevelopment", "priceState")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.rejectLines(input));
        when(fields.canEdit("materialDevelopment", "priceState")).thenReturn(true);
        input.setDimensions(List.of(DevelopmentDimension.COLOR, DevelopmentDimension.COLOR));
        assertThrows(BusinessException.class, () -> service.rejectLines(input));
        input.setDimensions(List.of(DevelopmentDimension.PRICE, DevelopmentDimension.COLOR));
        service.rejectLines(input);
        ArgumentCaptor<LambdaUpdateWrapper<DevelopmentLineEntity>> condition = ArgumentCaptor.captor();
        verify(lines).update(any(DevelopmentLineEntity.class), condition.capture());
        var wrapper = condition.getValue();
        assertTrue(wrapper.getSqlSet().contains("price_reason") && wrapper.getSqlSet().contains("color_reason"));
        assertFalse(wrapper.getSqlSet().contains("quality_reason"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("需重新核价"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("REJECTED"));
        // 撤销驳回权限后不能借审批或整单权限重试。
        rights.setPermissionList(List.of("material:development:query", "material:development:lineApprove", "material:item:query"));
        assertThrows(BusinessException.class, () -> service.rejectLines(input));
    }

    /** 已审核和结案冻结明细 -> 驳回重开后仍需撤审才能操作。 */
    @Test
    void frozenDocumentAndStaleHeaderBlockDecisions() {
        for (var status : List.of("APPROVED", "CLOSED")) {
            var action = selection(status);
            action.setDimensions(List.of(DevelopmentDimension.COLOR));
            assertThrows(BusinessException.class, () -> service.approveLines(action));
        }
        var action = selection("DRAFT");
        action.setVersion(4);
        action.setDimensions(List.of(DevelopmentDimension.COLOR));
        assertThrows(BusinessException.class, () -> service.approveLines(action));
        action.setVersion(5);
        when(fields.canView("materialItem", "colors")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.approveLines(action));
        verify(lines, never()).update(any(DevelopmentLineEntity.class), any());
    }

    /** 归档按原行区分同名临时料 -> 原业务校验并创建 -> 关联目标主键，不套用临时编号。 */
    @Test
    void archiveUsesOriginalMaterialCreationInsteadOfMatchingByName() {
        var action = selection("DRAFT");
        action.getLines().getFirst().setExtensions(Map.of("colorCard", List.of("A")));
        when(archive.create(any())).thenReturn("401", "402");
        service.archiveLines(action);
        var inputs = ArgumentCaptor.forClass(MaterialItemAddDTO.class);
        verify(archive, times(2)).create(inputs.capture());
        assertEquals(List.of("规格-12"), inputs.getAllValues().getFirst().getSpecifications());
        assertEquals(List.of("规格-11"), inputs.getAllValues().getLast().getSpecifications());
        assertEquals(Map.of("colorCard", List.of("A")), inputs.getAllValues().getFirst().getExtensions());
        for (var row : inputs.getAllValues()) {
            assertNull(row.getCode());
            assertEquals("同名面料", row.getName());
            assertEquals(List.of(color("02", "湖蓝", 0), color("02", "深蓝", 1)), row.getColors());
            assertEquals(BigDecimal.ZERO, row.getCostPrice());
        }
        var patches = ArgumentCaptor.forClass(DevelopmentLineEntity.class);
        ArgumentCaptor<LambdaUpdateWrapper<DevelopmentLineEntity>> condition = ArgumentCaptor.captor();
        verify(lines, times(2)).update(patches.capture(), condition.capture());
        assertEquals(List.of(401L, 402L), patches.getAllValues().stream().map(DevelopmentLineEntity::getMaterialId).toList());
        assertTrue(condition.getValue().getSqlSegment().contains("material_id IS NULL"));
        verify(archive, never()).update(any(MaterialItemUpdateDTO.class));
        verify(dao).update(any(DevelopmentEntity.class), any());
    }

    /** 开放应用缺少正式建档路线或交集收窄价格字段 -> 不创建目标档。 */
    @Test
    void openRouteAndFieldIntersectionAreRechecked() {
        var action = selection("DRAFT");
        RequestUtil.setOpenAccount(78L);
        // 无目标端点时不可借开发单操作权建档。
        assertThrows(BusinessException.class, () -> service.archiveLines(action));
        RequestUtil.setOpenRouteVerifier(path -> {
            assertEquals("POST /openapi/material/item", path);
            when(fields.canEdit("materialItem", "costPrice")).thenReturn(false);
        });
        assertThrows(BusinessException.class, () -> service.archiveLines(action));
        verifyNoInteractions(archive);
        verify(lines, never()).update(any(DevelopmentLineEntity.class), any());
    }

    /** 结案或已建档不可再次生成 -> 开放应用即使猜中主键也不能压过真实状态。 */
    @Test
    void closedOrAlreadyArchivedNeverIssuesAgain() {
        var closed = selection("CLOSED");
        assertThrows(BusinessException.class, () -> service.archiveLines(closed));
        var approved = selection("APPROVED");
        assertThrows(BusinessException.class, () -> service.archiveLines(approved));
        var input = selection("DRAFT");
        var archived = line(21);
        archived.setMaterialId(30L);
        when(dao.lines(eq(51L), any(), eq(true))).thenReturn(List.of(archived, line(22)));
        // 即使首行合法，也必须核对末行已生成的正式档案。
        when(materials.developmentSources(any(), any(), eq(true))).thenReturn(List.of(material));
        assertThrows(BusinessException.class, () -> service.archiveLines(input));
        // 正式来源越界时禁止整个开发单的后续办理。
        when(materials.developmentSources(any(), any(), eq(true))).thenReturn(List.of());
        input.setDimensions(List.of(DevelopmentDimension.COLOR));
        assertThrows(BusinessException.class, () -> service.approveLines(input));
        verifyNoInteractions(archive);
        verify(lines, never()).update(any(DevelopmentLineEntity.class), any());
    }

    /** 明细更新失败 -> 不继续办其他行，不能把单头记作成功。 */
    @Test
    void guardedUpdateConflictStopsFurtherWrites() {
        var action = selection("DRAFT");
        when(lines.update(any(DevelopmentLineEntity.class), any())).thenReturn(0);
        when(archive.create(any())).thenReturn("401");
        assertThrows(BusinessException.class, () -> service.archiveLines(action));
        verify(archive).create(any());
        verify(dao, never()).update(any(DevelopmentEntity.class), any());
    }

    /** 停用的正式原料仍可历史回查 -> 不得再审核 -> 恢复启用时同单可正常审核。 */
    @Test
    void archivedDisabledFabricRemainsReadableButPreventsApproval() {
        rights.setPermissionList(List.of("material:development:query", "material:development:approve", "material:item:query"));
        var action = selection("DRAFT");
        var old = line(22);
        old.setMaterialId(30L);
        material.setDisabledFlag(true);
        when(dao.lines(eq(51L), any(), anyBoolean())).thenReturn(List.of(line(21), old));
        when(materials.developmentSources(any(), any(), anyBoolean())).thenReturn(List.of(material));

        var historic = service.queryDetail(51L).getLines().getLast();
        assertEquals(30L, historic.getMaterialId());
        assertEquals("WL-01", historic.getMaterialCode());
        assertTrue(historic.getArchived());
        assertFalse(historic.getArchiveAvailable());
        assertThrows(BusinessException.class, () -> service.approve(action));
        verify(dao, never()).update(any(DevelopmentEntity.class), any());

        // 切换的只是本测试内存里的原料状态。审核单头不应改写原料、行或重发档案。
        material.setDisabledFlag(false);
        service.approve(action);
        verify(dao).update(argThat((DevelopmentEntity row) -> "APPROVED".equals(row.getStatus())), any());
        verify(lines, never()).update(any(DevelopmentLineEntity.class), any());
        verifyNoInteractions(archive);
    }

    /** 详情投影和待审提示均依赖来源查看权 -> 撤销后不提供具体隐藏原因。 */
    @Test
    void detailsUseOriginalIdentityAndDoNotInferHiddenQuality() {
        var action = selection("DRAFT");
        action.setDimensions(List.of(DevelopmentDimension.QUALITY));
        var first = service.queryDetail(51L).getLines().getFirst();
        assertEquals(21L, first.getId());
        assertEquals(11L, first.getTemporaryId());
        assertEquals(3, first.getTemporaryVersion());
        assertTrue(first.getQualityAvailable());
        assertTrue(first.getArchiveAvailable());
        when(fields.canView("materialItem", "specifications")).thenReturn(false);
        var limited = service.queryDetail(51L).getLines().getFirst();
        assertFalse(limited.getQualityAvailable());
        assertFalse(limited.getArchiveAvailable());
        assertThrows(BusinessException.class, () -> service.approveLines(action));
        when(fields.canView("materialDevelopment", "qualityState")).thenReturn(false);
        when(fields.canView("materialDevelopment", "archived")).thenReturn(false);
        var hidden = service.queryDetail(51L).getLines().getFirst();
        assertNull(hidden.getQualityAvailable());
        assertNull(hidden.getArchiveAvailable());
    }

    /** 工作簿只允许原有组 -> 预览必须具备独立导入权和原单可改状态。 */
    @Test
    void workbookRespectsOperationAndDocumentState() {
        selection("DRAFT");
        assertThrows(BusinessException.class, () -> service.lineDocument(51L, "lines", true));
        var permissions = new ArrayList<>(rights.getPermissionList());
        permissions.addAll(List.of("material:development:import", "material:development:export"));
        rights.setPermissionList(permissions);
        assertThrows(BusinessException.class, () -> service.lineDocument(51L, "prices", false));
        assertEquals(2, service.lineDocument(51L, "lines", true).getLines().size());
        selection("APPROVED");
        assertThrows(BusinessException.class, () -> service.lineDocument(51L, "lines", true));
        assertEquals(2, service.lineDocument(51L, "lines", false).getLines().size());
    }

    /** 已建档阻断逆向 -> 单纯手工关联不影响撤审，列表与锁内状态一致。 */
    @Test
    void formalizedLinesPreventRevocationButManualLinksDoNot() {
        var approved = selection("APPROVED");
        var existing = line(21L);
        existing.setMaterialId(30L);
        when(dao.lines(eq(51L), any(), anyBoolean())).thenReturn(List.of(existing, line(22L)));
        when(materials.developmentSources(any(), any(), anyBoolean())).thenReturn(List.of(material));
        when(lines.selectList(any())).thenReturn(List.of(existing));
        assertFalse(service.queryDetail(51L).getRevokeAllowed());
        assertThrows(BusinessException.class, () -> service.revoke(approved));
        // 旧版仅关联已有面料，不需要开发行权限也不拆除原关联。
        var doc = new DevelopmentEntity();
        doc.setId(51L);
        doc.setMaterialId(30L);
        doc.setVersion(5);
        doc.setStatus("APPROVED");
        when(dao.lock(eq(51L), any())).thenReturn(doc);
        when(dao.selectOne(any())).thenReturn(doc);
        when(dao.lines(eq(51L), any(), anyBoolean())).thenReturn(List.of());
        when(materials.selectList(any())).thenReturn(List.of(material));
        when(lines.selectList(any())).thenReturn(List.of());
        when(fields.canView("materialDevelopment", "lines")).thenReturn(false);
        assertTrue(service.queryDetail(51L).getRevokeAllowed());
        service.revoke(approved);
        assertEquals("DRAFT", doc.getStatus());
        assertEquals(30L, doc.getMaterialId());
    }

    /** 在无需数据库的 MyBatis 配置中解析 XML -> 核实本人、部门并集与无权查询条件。 */
    @Test
    void sourceMapperBindsScopesAndLocksWithoutInterpolation() throws IOException {
        String resource = "mapper/business/material/DevelopmentDao.xml";
        var configuration = new MybatisConfiguration();
        try (var content = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(content, configuration, resource, configuration.getSqlFragments()).parse();
        }
        var statement = configuration.getMappedStatement(DevelopmentDao.class.getName() + ".sources");
        var mapping = statement.getResultMaps().getFirst().getResultMappings().stream()
                .filter(entry -> "colors".equals(entry.getProperty())).findFirst().orElseThrow();
        assertInstanceOf(MaterialColorTypeHandler.class, mapping.getTypeHandler());
        var own = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 8L, List.of(4L, 9L));
        var filtered = statement.getBoundSql(Map.of("ids", List.of(11L, 12L), "scope", own, "lock", true));
        assertTrue(filtered.getSql().contains("create_by=? OR"));
        assertTrue(filtered.getSql().contains("department_id IN"));
        String sql = filtered.getSql().replaceAll("\\s+", " ").strip();
        assertTrue(sql.endsWith("ORDER BY id FOR UPDATE"));
        assertEquals(5, filtered.getParameterMappings().size());
        var denied = new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 8L, List.of());
        var hidden = statement.getBoundSql(Map.of("ids", List.of(11L), "scope", denied, "lock", false));
        assertTrue(hidden.getSql().contains("1=0"));
        assertFalse(hidden.getSql().contains("FOR UPDATE"));
    }

    /** 单头筛选 SQL -> 源范围、原记录范围和已生成目标范围均位于分页之前。 */
    @Test
    void aggregateProjectionChecksTemporaryAndFormalScopes() {
        selection("DRAFT");
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 8L, List.of(4L, 9L));
        when(resolver.resolve(any())).thenReturn(scope);
        service.queryDetail(51L);
        ArgumentCaptor<LambdaQueryWrapper<DevelopmentEntity>> conditions = ArgumentCaptor.captor();
        verify(dao).selectOne(conditions.capture());
        String sql = conditions.getValue().getSqlSegment();
        assertTrue(sql.contains("NOT EXISTS (SELECT 1 FROM material_development_line"));
        assertTrue(sql.contains("t.department_id IN") && sql.contains("t.create_by="));
        assertTrue(sql.contains("m.id=l.material_id") && sql.contains("m.id=material_development.material_id"));
        assertTrue(sql.contains("m.department_id IN") && sql.contains("m.create_by="));
    }

    /** 动态行仅改数据 -> 保留稳定行键并推进父版本 -> 伪造旧键或重排行时拒绝。 */
    @Test
    void rowExtensionChangesAreBoundToSavedLines() {
        selection("DRAFT");
        var input = new DevelopmentUpdateDTO();
        input.setId(51L);
        input.setVersion(5);
        input.setName("开发单");
        var rows = new ArrayList<DevelopmentLineUpdateDTO>();
        for (var id : List.of(21L, 22L)) {
            var patch = new DevelopmentLineUpdateDTO();
            patch.setId(id);
            patch.setVersion(6);
            patch.setRowExtensions(Map.of("memo", List.of("本次记录")));
            rows.add(patch);
        }
        input.setLines(rows);
        when(fields.merge(any(DevelopmentUpdateDTO.class), same(input))).thenReturn(input);
        var keys = List.of(21L, 22L);
        when(design.saveRows("materialDevelopment", 51L, "lines", rows, keys, keys, false)).thenReturn(true);
        service.update(input);
        verify(dao).update(any(DevelopmentEntity.class), any());
        java.util.Collections.reverse(rows);
        assertThrows(BusinessException.class, () -> service.update(input));
        java.util.Collections.reverse(rows);
        rows.getFirst().setVersion(1);
        assertThrows(BusinessException.class, () -> service.update(input));
    }

    /** 临时资料仅本人新建权 -> 回读真实主键和版本 -> 不得直接修改或查看他人资料。 */
    @Test
    void newlyCreatedTemporaryUsesIdAndCreatorWhenNoEditGrant() {
        rights.setPermissionList(List.of("material:development:query", "material:development:temporary", "material:item:query"));
        when(temporary.selectOne(any())).thenAnswer(call -> {
            var query = call.<LambdaQueryWrapper<DevelopmentTemporaryEntity>>getArgument(0);
            assertTrue(query.getSqlSegment().contains("create_by"));
            assertTrue(query.getParamNameValuePairs().containsValue(8L));
            assertTrue(query.getParamNameValuePairs().containsValue(9L));
            return source(9);
        });
        var result = service.queryTemporary(9L);
        assertEquals("LM-9", result.getTemporaryCode());
        assertEquals(3, result.getVersion());
        assertFalse(result.getTemporaryEditable());
        assertThrows(BusinessException.class, () -> service.updateTemporary(new DevelopmentTemporaryUpdateDTO()));
        assertThrows(BusinessException.class, () -> service.queryTemporaries(new DevelopmentTemporaryQueryDTO()));
        verifyNoInteractions(dao, lines, archive);
    }

    /** 只给维护权可在部门范围内办事，已转单资料只能回看。 */
    @Test
    void maintenanceAccessDoesNotNeedCreationAndCannotAlterUsedRows() {
        rights.setPermissionList(List.of("material:development:query", "material:development:temporaryEdit", "material:item:query"));
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 8L, List.of(4L)));
        when(temporary.selectOne(any())).thenAnswer(call -> {
            var query = call.<LambdaQueryWrapper<DevelopmentTemporaryEntity>>getArgument(0);
            assertTrue(query.getSqlSegment().contains("department_id"));
            assertFalse(query.getSqlSegment().contains("create_by"));
            return source(9);
        });
        when(lines.exists(any())).thenReturn(false, true, true);
        assertTrue(service.queryTemporary(9L).getTemporaryEditable());
        assertFalse(service.queryTemporary(9L).getTemporaryEditable());
        var input = new DevelopmentTemporaryUpdateDTO();
        input.setId(9L);
        input.setVersion(3);
        when(dao.sources(eq(List.of(9L)), any(), eq(true))).thenReturn(List.of(source(9)));
        assertThrows(BusinessException.class, () -> service.updateTemporary(input));
        verify(temporary, never()).update(any(DevelopmentTemporaryEntity.class), any());
    }

    /** 普通选料查询不能列出已转单档案。维护人员可一次取得本页的已用标识。 */
    @Test
    void maintenanceIncludesTransferredOnlyWhenRequestedAndGranted() {
        var query = new DevelopmentTemporaryQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(10L);
        query.setIncludeTransferred(true);
        var page = new com.baomidou.mybatisplus.extension.plugins.pagination.Page<DevelopmentTemporaryEntity>(1, 10, 2);
        page.setRecords(List.of(source(9), source(10)));
        when(temporary.selectPage(any(), any())).thenReturn(page);
        var line = new DevelopmentLineEntity();
        line.setTemporaryId(9L);
        when(lines.selectList(any())).thenReturn(List.of(line));
        var result = service.queryTemporaries(query);
        assertFalse(result.getList().getFirst().getTemporaryEditable());
        assertTrue(result.getList().getLast().getTemporaryEditable());
        rights.setPermissionList(List.of("material:development:query", "material:development:add", "material:item:query"));
        assertThrows(BusinessException.class, () -> service.queryTemporaries(query));
        verify(temporary).selectPage(any(), any());
        verify(lines).selectList(any());
    }

    /** 原始信息未修改 -> 小数位变化不写入 -> 禁止受限列清空或过期版本提交。 */
    @Test
    void temporaryRefusesStaleHiddenOrNoOpChanges() {
        var input = new DevelopmentTemporaryUpdateDTO();
        input.setId(9L);
        input.setVersion(2);
        when(dao.sources(eq(List.of(9L)), any(), eq(true))).thenReturn(List.of(source(9)));
        assertThrows(BusinessException.class, () -> service.updateTemporary(input));
        input.setVersion(3);
        when(fields.merge(any(DevelopmentTemporaryUpdateDTO.class), same(input))).thenAnswer(call -> {
            var patch = call.<DevelopmentTemporaryUpdateDTO>getArgument(0);
            patch.setCostPrice(new BigDecimal("0.00000000"));
            return patch;
        }).thenAnswer(call -> {
            var patch = call.<DevelopmentTemporaryUpdateDTO>getArgument(0);
            patch.setCostPrice(null);
            return patch;
        });
        when(fields.canView("materialItem", "costPrice")).thenReturn(false);
        service.updateTemporary(input);
        assertThrows(BusinessException.class, () -> service.updateTemporary(input));
        verify(temporary, never()).update(any(DevelopmentTemporaryEntity.class), any());
        verifyNoInteractions(archive, categories, conversions, numbers);
    }

    /** 按授权修改品名和清空规格，成本价无权时保留原值，条件包含原范围和转单拦截。 */
    @Test
    void partialTemporaryEditPreservesHiddenFieldsAndChecksTransferAtWrite() {
        rights.setPermissionList(List.of("material:development:query", "material:development:temporaryEdit", "material:item:query"));
        var input = new DevelopmentTemporaryUpdateDTO();
        input.setId(9L);
        input.setVersion(3);
        when(dao.sources(eq(List.of(9L)), any(), eq(true))).thenReturn(List.of(source(9)));
        when(fields.canView("materialItem", "costPrice")).thenReturn(false);
        when(fields.merge(any(DevelopmentTemporaryUpdateDTO.class), same(input))).thenAnswer(call -> {
            var patch = call.<DevelopmentTemporaryUpdateDTO>getArgument(0);
            patch.setName("棉麻试样");
            patch.setSpec(null);
            return patch;
        });
        when(temporary.update(any(DevelopmentTemporaryEntity.class), any())).thenAnswer(call -> {
            var patch = call.<DevelopmentTemporaryEntity>getArgument(0);
            assertEquals(3, patch.getVersion());
            assertNull(patch.getColors());
            var update = call.<LambdaUpdateWrapper<DevelopmentTemporaryEntity>>getArgument(1);
            assertTrue(update.getSqlSegment().contains("create_by"));
            assertTrue(update.getSqlSegment().contains("NOT EXISTS"));
            assertTrue(update.getSqlSegment().contains("material_development_line"));
            assertTrue(update.getSqlSet().contains("name=") && update.getSqlSet().contains("spec="));
            assertFalse(update.getSqlSet().contains("cost_price") || update.getSqlSet().contains("colors"));
            return 1;
        }).thenReturn(0);
        service.updateTemporary(input);
        assertThrows(BusinessException.class, () -> service.updateTemporary(input));
        verifyNoInteractions(archive, categories, conversions, numbers);
    }

    /** 临时和正式资料共用 typed JSON，保留多色组合，不复用客户端伪造的正式主键或重复组合。 */
    @Test
    void temporaryColorsUseTypedPairsAndRejectForeignIds() {
        var original = source(9);
        var handler = new MaterialColorTypeHandler(List.class);
        var result = handler.parse(handler.toJson(original.getColors()));
        assertEquals(original.getColors(), result);
        var request = new DevelopmentTemporaryAddDTO();
        request.setName("试版");
        request.setCategoryId(42L);
        request.setPurchaseUnitId(7L);
        request.setProcessUnitId(7L);
        var forged = color("01", "红", 0);
        forged.setId("5");
        for (var colors : List.of(List.of(forged), List.of(color("", " ", 0)),
                List.of(color("01", "红", 0), color("01", "红", 1)), List.of(color("红".repeat(101), "", 0)))) {
            request.setColors(colors);
            assertThrows(BusinessException.class, () -> service.createTemporary(request));
        }
        verifyNoInteractions(temporary, numbers, archive);
    }

    /** 正式服务可回填颜色行号，不污染临时来源。 */
    @Test
    void formalColorIdsNeverMutateTemporarySource() {
        var action = selection("DRAFT");
        var first = source(11);
        var second = source(12);
        when(dao.sources(any(), any(), eq(true))).thenReturn(List.of(first, second));
        when(archive.create(any())).thenAnswer(call -> {
            var row = call.<MaterialItemAddDTO>getArgument(0);
            assertNull(row.getColors().getFirst().getId());
            row.getColors().getFirst().setId("12345");
            return row.getSpecifications().contains("规格-11") ? "401" : "402";
        });
        when(lines.update(any(DevelopmentLineEntity.class), any())).thenReturn(1);
        service.archiveLines(action);
        assertNull(first.getColors().getFirst().getId());
        assertNull(second.getColors().getFirst().getId());
    }

    /** 绑定回查仅核实原主键及授权范围，不能仅凭来源版本返回不可见记录。 */
    @Test
    void sourceReceiptsRecheckCurrentHeaderAndTemporaryScope() {
        when(temporary.exists(any())).thenAnswer(call -> {
            var query = call.<LambdaQueryWrapper<DevelopmentTemporaryEntity>>getArgument(0);
            String sql = query.getSqlSegment();
            assertTrue(sql.contains("create_by"));
            assertTrue(query.getParamNameValuePairs().containsValue(11L));
            return !sql.contains("1=0");
        });
        when(dao.exists(any())).thenAnswer(call -> {
            var query = call.<LambdaQueryWrapper<DevelopmentEntity>>getArgument(0);
            assertTrue(query.getSqlSegment().contains("material_development_line"));
            assertTrue(query.getSqlSegment().contains("material_item"));
            assertTrue(query.getParamNameValuePairs().containsValue(51L));
            return true;
        });
        assertTrue(service.visibleSource(51L, false));
        assertTrue(service.visibleSource(11L, true));
        when(fields.canView("materialDevelopment", "temporaryCode")).thenReturn(false);
        assertFalse(service.visibleSource(11L, true));
        rights.setPermissionList(List.of());
        assertFalse(service.visibleSource(51L, false));
        assertFalse(service.visibleSource(11L, true));
        verify(dao, never()).selectOne(any());
        verify(temporary, never()).selectOne(any());
    }

    /** 无默认值 -> 选中默认明细 -> 收回默认查看权 -> 原规格仍可自主选择。 */
    @Test
    void previewNeverInfersDefaultAndKeepsZero() {
        // 首行没有被自动推断为默认规格。
        var first = service.querySource(30L, false);
        assertNull(first.getSpec());
        assertEquals("0 g/㎡", first.getWeight());
        assertEquals(2, first.getMaterialVersion());
        assertEquals(List.of("常规", "薄款"), first.getSpecifications());
        // 默认规格可见时提供候选，收回标记查看权后不再提示。
        var entry = new MaterialItemSpecEntity();
        entry.setName("薄款");
        when(specs.selectList(any())).thenReturn(List.of(entry));
        assertEquals("薄款", service.querySource(30L, true).getSpec());
        when(fields.canView("materialItem", "defaultSpec")).thenReturn(false);
        assertNull(service.querySource(30L, true).getSpec());
        verify(specs, times(2)).selectList(any());
    }

    /** 单独撤销来源、目标和创建填写权 -> 比较两个操作的不同返回。 */
    @Test
    void previewIntersectsSourceAndCreateOrEditGrants() {
        // 未授权原料成分，即使服务层替身返回真实值也不得输出。
        when(fields.canView("materialItem", "composition")).thenReturn(false);
        when(fields.canEdit("materialDevelopmentCreate", "weight")).thenReturn(false);
        when(fields.canView("materialDevelopment", "spec")).thenReturn(false);
        var view = service.querySource(30L, false);
        assertNull(view.getComposition());
        assertNull(view.getWeight());
        assertNull(view.getSpecifications());
        verifyNoInteractions(specs);
        assertEquals("0 g/㎡", service.querySource(30L, true).getWeight());
        // 超长名称仍可识别，但不得静默截断或推荐不可保存的值。
        material.setName("长".repeat(121));
        var extended = service.querySource(30L, true);
        assertNull(extended.getName());
        assertEquals(material.getName(), extended.getMaterialName());
        // 撤销新增入口时保留编辑能力。
        when(fields.canEdit("materialDevelopmentCreate", "materialId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.querySource(30L, false));
        assertNotNull(service.querySource(30L, true));
    }

    /** 真实字段目录 -> 序列化 -> 无权的预览键不返回。 */
    @Test
    void previewProjectionNeverReturnsHiddenKeys() {
        // 模拟只允许看来源而无权看开发要求。
        rights.setFieldPermissions(List.of(new UserPermission.FieldGrant("materialDevelopment", "materialId", true, false)));
        var access = new FieldAccess(DevelopmentVO.class, DevelopmentVO.Source.class);
        var mapper = JsonMapper.builder().addModule(access.jacksonModule()).build();
        var view = mapper.valueToTree(service.querySource(30L, false));
        assertEquals("30", view.path("materialId").asText());
        assertFalse(view.has("specifications") || view.has("weight") || view.has("composition") || view.has("name"));
    }

    /** 选料后变更版本 -> 保存拒绝 -> 不发号、不落单。 */
    @Test
    void previewVersionIsCheckedBeforeCreating() {
        // 旧版本和未关联夹带版本两种请求均需拦截。
        var input = new DevelopmentAddDTO();
        input.setName("试样");
        input.setFillDate(LocalDate.of(2026, 12, 30));
        input.setMaterialId(30L);
        input.setMaterialVersion(1);
        assertThrows(BusinessException.class, () -> service.create(input));
        input.setMaterialId(null);
        assertThrows(BusinessException.class, () -> service.create(input));
        verifyNoInteractions(dao, numbers);
    }
}
