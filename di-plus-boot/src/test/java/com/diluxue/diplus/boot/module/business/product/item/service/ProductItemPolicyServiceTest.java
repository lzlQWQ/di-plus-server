package com.diluxue.diplus.boot.module.business.product.item.service;

import static com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicies.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.archive.dao.ArchiveImportDao;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSequenceDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemImportDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemCustomerEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSequenceEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechLineEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

/** 公司策略默认值、条件查重、自动填值及生产后锁定。 */
class ProductItemPolicyServiceTest {
    private final AutomationService automation = mock(AutomationService.class);
    private final ProductItemDao items = mock(ProductItemDao.class);
    private final ProductItemSequenceDao sequences = mock(ProductItemSequenceDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 生产、样品与销售均按款号正常写入范围核验，不能沿用关联只读范围。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final ProductItemPolicyService policy = new ProductItemPolicyService(automation, items, sequences,
            null, resolver, new DataScopeOperations(resolver), fields);

    ProductItemPolicyServiceTest() {
        when(automation.get(any())).thenAnswer(call -> {
            AutomationService.Key<?> key = call.getArgument(0);
            return key.parse(key.defaultValue());
        });
    }

    @Test
    void switchesAreOffAndLimitZeroKeepsExistingEntryRules() {
        var item = new ProductItemEntity();
        item.setName("历史手录");
        item.setDesignNo("D 17");
        policy.validate(null, item);
        policy.checkLoss(true, new BigDecimal("88.88"));
        policy.checkMutable(12L);
        assertFalse(policy.defaultSizes());
        item.setName(null);
        assertThrows(BusinessException.class, () -> policy.validate(null, item));
        verifyNoInteractions(items, sequences);
        var keys = new ProductItemPolicies().keys();
        assertTrue(keys.contains(QUOTATION));
        // 三项配置沿用衣智键名，例外必须随主开关启用。
        assertEquals(20, keys.stream().map(AutomationService.Key::code).distinct().count());
        // 复查依赖与默认值，不能把样品例外接成销售例外。
        assertTrue(keys.containsAll(List.of(ITEM_ORDERS, APS_ORDERS, IMS_ORDERS)));
        assertEquals("itemOrders", ITEM_ORDERS.code());
        assertEquals("apsOrders", APS_ORDERS.code());
        assertEquals("imsOrders", IMS_ORDERS.code());
        assertEquals(List.of(ITEM_ORDERS), APS_ORDERS.dependencies());
        assertEquals(List.of(ITEM_ORDERS), IMS_ORDERS.dependencies());
        assertFalse(policy.confirmNewMaterials());
        for (var key : keys) {
            if (key.type() == AutomationService.Type.BOOLEAN) assertEquals("false", key.defaultValue());
        }
    }

    /** 执行流程：枚举主开关、样单和销售例外，验证三个场景选择与落单共用的判断。 */
    @Test
    void selectionPolicyUsesOnlyTheTargetSceneExemption() {
        for (int flags = 0; flags < 8; flags++) {
            // 每个开关独立，不能让样单和销售的豁免影响转生产或对方的下单行为。
            boolean required = (flags & 1) != 0;
            boolean sample = (flags & 2) != 0;
            boolean sales = (flags & 4) != 0;
            when(automation.get(ITEM_ORDERS)).thenReturn(required);
            when(automation.get(APS_ORDERS)).thenReturn(sample);
            when(automation.get(IMS_ORDERS)).thenReturn(sales);
            // 选择器只读取配置，不应自行查询业务主键或扩大数据范围。
            assertEquals(required, policy.requiresOrderAllowance(BizOrderTypeEnum.PRODUCTION_ORDER));
            assertEquals(required && !sample, policy.requiresOrderAllowance(BizOrderTypeEnum.SAMPLE_ORDER));
            assertEquals(required && !sales, policy.requiresOrderAllowance(BizOrderTypeEnum.SALES_ORDER));
        }
        verifyNoInteractions(items, resolver);
    }

    /** 执行流程：关闭主开关 -> 开启各自例外 -> 核对历史单和豁免目标均无需额外读取档案。 */
    @Test
    void orderPermissionIsOptInAndSkipsEmptyReferences() {
        // 历史公司的三类单据沿用原条件。
        policy.requireOrderable(BizOrderTypeEnum.PRODUCTION_ORDER, Set.of(3L));
        policy.requireOrderable(BizOrderTypeEnum.SAMPLE_ORDER, Set.of(3L));
        policy.requireOrderable(BizOrderTypeEnum.SALES_ORDER, Set.of(3L));
        // 启用后，无新引用的历史单和明确豁免的目标仍不核验主款。
        when(automation.get(ITEM_ORDERS)).thenReturn(true);
        when(automation.get(APS_ORDERS)).thenReturn(true);
        when(automation.get(IMS_ORDERS)).thenReturn(true);
        policy.requireOrderable(BizOrderTypeEnum.PRODUCTION_ORDER, Set.of());
        policy.requireOrderable(BizOrderTypeEnum.SAMPLE_ORDER, Set.of(3L));
        policy.requireOrderable(BizOrderTypeEnum.SALES_ORDER, Set.of(3L));
        // 不发生任何档案查询，避免扩大旧单维护权限要求。
        verifyNoInteractions(items, resolver);
    }

    /** 执行流程：模拟本人范围 -> 交叉启用例外 -> 两个例外都开启时仍校验生产单 -> 全部主款命中才放行。 */
    @Test
    void orderPermissionChecksEveryVisibleStyleAndNeverExemptsProduction() {
        // 初始化真实字段映射，确保被比较的是独立许可列和正常写入范围。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "order-policy"), ProductItemEntity.class);
        // 权限仅来自所建记录，关联只读记录不参与。
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 81L, List.of()));
        // 两个主款中仅一个可用，最后一次全部可用。
        when(items.selectCount(any())).thenReturn(1L, 1L, 1L, 2L);
        // 仅开启样单例外，销售仍须校验。
        when(automation.get(ITEM_ORDERS)).thenReturn(true);
        when(automation.get(APS_ORDERS)).thenReturn(true);
        var styles = Set.of(521L, 522L);
        // 错误不能暴露某个主款或其他客户的资料。
        var denied = assertThrows(BusinessException.class, () -> policy.requireOrderable(BizOrderTypeEnum.SALES_ORDER, styles));
        assertFalse(denied.getMessage().contains("521"));
        assertFalse(denied.getMessage().contains("522"));
        // 仅开启销售例外，样单仍须校验。
        when(automation.get(APS_ORDERS)).thenReturn(false);
        when(automation.get(IMS_ORDERS)).thenReturn(true);
        assertThrows(BusinessException.class, () -> policy.requireOrderable(BizOrderTypeEnum.SAMPLE_ORDER, styles));
        // 转产只认目标生产订单，不继承两个来源的例外。
        when(automation.get(APS_ORDERS)).thenReturn(true);
        assertThrows(BusinessException.class, () -> policy.requireOrderable(BizOrderTypeEnum.PRODUCTION_ORDER, styles));
        policy.requireOrderable(BizOrderTypeEnum.PRODUCTION_ORDER, styles);
        // 一批只执行一次计数，条件必须限定主款、启用状态、允许下单和本人范围。
        var filters = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(items, times(4)).selectCount(filters.capture());
        // 展开绑定参数后复核范围和实际主键，空许可或未许可都不能满足等于真的条件。
        var where = filters.getValue().getSqlSegment();
        assertTrue(where.contains("owner_set_id IS NULL") && where.contains("disabled_flag")
                && where.contains("order_allowed_flag") && where.contains("create_by"));
        assertTrue(filters.getValue().getParamNameValuePairs().values().containsAll(List.of(521L, 522L, 81L, true, false)));
    }

    @Test
    void automaticConfirmationRequiresBothCompanySwitches() {
        when(automation.get(CONFIRM)).thenReturn(true);
        assertFalse(policy.confirmNewMaterials());
        when(automation.get(com.diluxue.diplus.boot.module.business.order.service.impl.OrderBomPolicies.CONFIRM)).thenReturn(true);
        assertTrue(policy.confirmNewMaterials());
    }

    @Test
    void customerNumbersAreUniqueInsideSubmissionAndAcrossOtherStyles() {
        when(automation.get(CUSTOMER)).thenReturn(true);
        var a = new ProductItemCustomerEntity();
        var b = new ProductItemCustomerEntity();
        a.setCustomerItemCode("P23");
        b.setCustomerItemCode(" P23 ");
        assertThrows(BusinessException.class, () -> policy.validateCustomers(7L, List.of(a, b)));
        verifyNoInteractions(items);
        b.setCustomerItemCode(null);
        when(items.lockPolicy()).thenReturn(1L);
        when(items.customerConflict(7L, Set.of("P23"))).thenReturn(true);
        assertThrows(BusinessException.class, () -> policy.validateCustomers(7L, List.of(a, b)));
        var ordered = inOrder(items);
        ordered.verify(items).lockPolicy();
        ordered.verify(items).customerConflict(7L, Set.of("P23"));
    }

    @Test
    void productionLockAndLossCeilingsAreIndependent() {
        when(automation.get(FABRIC)).thenReturn(new BigDecimal("3.00000001"));
        when(automation.get(ACCESSORY)).thenReturn(new BigDecimal("7"));
        policy.checkLoss(false, new BigDecimal("3.00000001"));
        assertThrows(BusinessException.class, () -> policy.checkLoss(false, new BigDecimal("3.00000002")));
        policy.checkLoss(true, new BigDecimal("7"));
        assertThrows(BusinessException.class, () -> policy.checkLoss(true, new BigDecimal("7.01")));
        when(automation.get(FROZEN)).thenReturn(true);
        when(items.usedInProduction(9L)).thenReturn(true);
        assertThrows(BusinessException.class, () -> policy.checkMutable(9L));
        policy.checkMutable(10L);
    }

    @Test
    void leafAndDesignPoliciesRejectInvalidReferencesAndNormalizeWhitespaceForComparison() {
        when(automation.get(LEAF)).thenReturn(true);
        var item = new ProductItemEntity();
        item.setName("上衣");
        assertThrows(BusinessException.class, () -> policy.validate(null, item));
        item.setCategoryId(100L);
        when(items.lockCategory(eq(100L), any())).thenReturn(100L);
        when(items.hasChildCategory(100L)).thenReturn(true, false);
        assertThrows(BusinessException.class, () -> policy.validate(null, item));
        when(automation.get(DESIGN)).thenReturn(true);
        when(items.lockPolicy()).thenReturn(1L);
        item.setDesignNo("SK 8");
        when(items.designConflict(null, "SK8")).thenReturn(true);
        assertThrows(BusinessException.class, () -> policy.validate(null, item));
        verify(items).designConflict(null, "SK8");
    }

    @Test
    void namesRespectUnicodePaddingAndNeverTruncateSerialOverflow() {
        assertEquals("0衫", ProductItemPolicyService.fit("衫", 2, true));
        assertEquals("夹克", ProductItemPolicyService.fit("印花夹克", 2, true));
        assertEquals("衫", ProductItemPolicyService.fit("衫", 0, true));
        assertEquals("1000", ProductItemPolicyService.fit("1000", 3, false));
    }

    @Test
    void automaticNameSkipsManualCollisionAndDoesNotRenameOnEdit() {
        when(automation.get(NAME)).thenReturn(true);
        when(items.lockPolicy()).thenReturn(1L);
        when(items.exists(any())).thenReturn(true, false);
        when(sequences.insert(any(ProductItemSequenceEntity.class))).thenReturn(1);
        var item = new ProductItemEntity();
        policy.validate(null, item);
        assertEquals("0002", item.getName());
        verify(fields).requireEdit("productItem", "name");
        var serial = ArgumentCaptor.forClass(ProductItemSequenceEntity.class);
        verify(sequences).insert(serial.capture());
        assertEquals(2L, serial.getValue().getLastNumber());
        var edited = new ProductItemEntity();
        assertThrows(BusinessException.class, () -> policy.validate(item, edited));
        verify(sequences, times(1)).insert(any(ProductItemSequenceEntity.class));
    }

    /** 预检不按阶段缩小全局唯一性约束，但必须在检查占号前取得建档阶段。 */
    private void importStage(ResolvedDataScope.ProductStage stage) {
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 81L, List.of()).withProductStage(stage));
    }

    /** 仅有新增权限时，不能借重传查重询问已有款号、设计号或分类。 */
    @Test
    void importWithNoVisibleStageFailsBeforeCheckingGlobalUniqueness() {
        var input = new ProductItemAddDTO();
        input.setDesignNo("旧-01");
        var errors = new ExcelImportErrors(List.of("name", "categoryId", "designNo"));
        for (var stage : List.of(ResolvedDataScope.ProductStage.NONE, ResolvedDataScope.ProductStage.UNRESOLVED)) {
            importStage(stage);
            assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                    () -> policy.validateImport(List.of(input), List.of(3), errors)).getErrorCode());
        }
        verifyNoInteractions(automation, items, sequences);
    }

    /** 执行流程：同批上传多个设计号和分类 -> 标记首行及重复行、不可用分类和空名称 -> 核实未占号。 */
    @Test
    void importChecksOriginalRowNumbersAndExistingDesignWithoutConsumingSerial() {
        importStage(ResolvedDataScope.ProductStage.FORMAL);
        // 演示导入表包含空白行，实际错误位置不能按列表下标计算。
        var lines = List.of(2, 4, 7, 9);
        // 只允许修改实际有错误的模板字段。
        var errors = new ExcelImportErrors(List.of("name", "categoryId", "designNo"));
        // 普通空格、不换行空格和全角空格在查重时均忽略。
        var inputs = List.of(new ProductItemAddDTO(), new ProductItemAddDTO(),
                new ProductItemAddDTO(), new ProductItemAddDTO());
        inputs.get(0).setDesignNo("SK\u00a0 8");
        inputs.get(1).setDesignNo("S\u3000K8");
        // 历史设计号以分解字符保存，区分大小写但识别规范等价。
        inputs.get(2).setDesignNo("É1");
        inputs.get(3).setDesignNo("é1");
        // 一项越界或非末级，一项缺失，两项可正常选择。
        inputs.get(0).setCategoryId(10L);
        inputs.get(1).setCategoryId(20L);
        inputs.get(3).setCategoryId(10L);
        inputs.get(0).setName("夹克");
        inputs.get(1).setName("衬衫");
        inputs.get(3).setName("大衣");
        // 启用设计号与分类校验，保留手动命名。
        when(automation.get(LEAF)).thenReturn(true);
        when(automation.get(DESIGN)).thenReturn(true);
        when(items.importLeaves(eq(Set.of(10L, 20L)), any())).thenReturn(List.of(10L));
        when(items.occupiedDesignNumbers(Set.of("SK8", "É1", "é1"))).thenReturn(List.of("E\u03011"));
        // 同一设计号无论首行还是后行均提示，在用设计号也须标记。
        policy.validateImport(inputs, lines, errors);
        assertEquals(List.of("designNo"), errors.invalidFields(2));
        assertEquals(List.of("categoryId", "designNo"), errors.invalidFields(4));
        assertEquals(List.of("name", "categoryId", "designNo"), errors.invalidFields(7));
        assertTrue(errors.invalidFields(9).isEmpty());
        // 不提前锁定公司流水，也不在错误里泄露设计号。
        verify(items, never()).lockPolicy();
        verifyNoInteractions(sequences);
        assertFalse(errors.reasons(7).toString().contains("É1"));
    }

    /** 执行流程：允许自动命名 -> 关闭两项限制 -> 核实导入预检不查库、不生成流水。 */
    @Test
    void importLeavesAutoNameBlankAndRespectsDisabledPolicies() {
        importStage(ResolvedDataScope.ProductStage.BOTH);
        // 不强制在导入时填写名称，保留后续落库发号阶段。
        when(automation.get(NAME)).thenReturn(true);
        // 关闭设计号和分类控制时保留历史重复用法。
        var input = new ProductItemAddDTO();
        input.setDesignNo("旧-01");
        var errors = new ExcelImportErrors(List.of("name", "categoryId", "designNo"));
        policy.validateImport(List.of(input, input), List.of(3, 5), errors);
        assertTrue(errors.reasons(3).isEmpty());
        assertTrue(errors.reasons(5).isEmpty());
        verifyNoInteractions(items, sequences);
    }

    /** 执行流程：构造历史含空白设计号 -> 开启查重 -> 新设计号冲突被拒，历史值保持原样。 */
    @Test
    void createAndImportUseSameUnicodeDesignKeyWithoutRewritingHistory() {
        // 已有记录仅在设计款号有变化时重新查重。
        when(automation.get(DESIGN)).thenReturn(true);
        var item = new ProductItemEntity();
        item.setName("外套");
        item.setDesignNo("A\u00a0B\u3000C");
        policy.validate(item, item);
        verifyNoInteractions(items);
        // 新增时在公司锁内按统一的比较键核验。
        when(items.lockPolicy()).thenReturn(1L);
        when(items.designConflict(null, "ABC")).thenReturn(true);
        assertThrows(BusinessException.class, () -> policy.validate(null, item));
        assertEquals("A\u00a0B\u3000C", item.getDesignNo());
        // 不换行空白不能绕过纯空白保护。
        item.setDesignNo("\u00a0");
        assertThrows(BusinessException.class, () -> policy.validate(null, item));
    }

    /** 执行流程：通过标准 JSON 重传两行 -> 重复时拒绝整批 -> 修正后仅提交一次并保留前导零。 */
    @Test
    void fullImportRetryRechecksDesignBeforeSingleSave() {
        importStage(ResolvedDataScope.ProductStage.DESIGN);
        // 通过公共导入器运行真实字段校验，保存层只记录调用。
        try (var factory = Validation.buildDefaultValidatorFactory();
             var permissions = mockStatic(StpAdminUtil.class)) {
            // 授权建档并只启用设计号防重。
            permissions.when(() -> StpAdminUtil.hasPermission("product:item:add")).thenReturn(true);
            when(automation.get(DESIGN)).thenReturn(true);
            var service = mock(ProductItemService.class);
            var importer = new ProductItemImporter(factory.getValidator(), service, fields,
                    mock(DictDataDao.class), mock(UserService.class));
            // 装配与运行时一致的两处资源依赖。
            ReflectionTestUtils.setField(importer, "policy", policy);
            ReflectionTestUtils.setField(importer, "conflicts", mock(ArchiveImportDao.class));
            // 两个非连续行号，第一行手工旧码，第二行自动发号。
            var first = new ExcelImportRowDTO<ProductItemImportDTO>();
            first.setRowNumber(3);
            first.setData(new ProductItemImportDTO());
            first.getData().setName("款一");
            first.getData().setCode(" 0017 ");
            first.getData().setDesignNo("D A");
            var second = new ExcelImportRowDTO<ProductItemImportDTO>();
            second.setRowNumber(8);
            second.setData(new ProductItemImportDTO());
            second.getData().setName("款二");
            second.getData().setDesignNo("DA");
            var request = new ExcelImportRequestDTO<ProductItemImportDTO>();
            request.setRows(List.of(first, second));
            // 第一次标记两行且不落库。
            var rejected = importer.importRows(request);
            assertEquals(2, rejected.getInvalidCount());
            assertEquals(List.of("designNo"), rejected.getRows().getFirst().getInvalidFields());
            assertEquals(8, rejected.getRows().getLast().getRowNumber());
            verifyNoInteractions(service);
            // 修改一行后仍重新校验两行，不改变空编码的发号时机。
            second.getData().setDesignNo("DB");
            assertEquals(2, importer.importRows(request).getSavedCount());
            verify(service).saveImported(argThat(batch -> batch.size() == 2
                    && "0017".equals(batch.getFirst().getCode()) && batch.getLast().getCode() == null));
            verifyNoInteractions(sequences);
        }
    }

    @Test
    void defaultSizesRespectExplicitSelectionAndKeepPriorLinesById() {
        var old = new ProductItemTechLineEntity();
        old.setId(8L);
        old.setQuantity(BigDecimal.TEN);
        var all = new ProductItemMaterialEntity();
        all.setId(21L);
        all.setQuantity(new BigDecimal("1.00000001"));
        var limited = new ProductItemMaterialEntity();
        limited.setId(22L);
        limited.setQuantity(BigDecimal.ONE);
        limited.setStyleSize("M");
        limited.setStyleColor("红");
        var rows = ProductItemTechService.buildDefaultRows(List.of(old), List.of(all, limited), List.of("S", "M"));
        assertEquals(4, rows.size());
        assertEquals(8L, rows.getFirst().getId());
        assertNull(rows.getFirst().getQuantity());
        assertEquals("S", rows.get(1).getStyleSize());
        assertEquals("M", rows.get(2).getStyleSize());
        assertEquals(new BigDecimal("1.00000001"), rows.get(2).getQuantity());
        assertEquals("红", rows.getLast().getStyleColor());
        assertEquals("M", rows.getLast().getStyleSize());
        assertEquals(22L, rows.getLast().getMaterialLineId());
        assertEquals(0, ProductItemTechService.buildDefaultRows(List.of(), List.of(limited), List.of("S")).size());
        assertThrows(BusinessException.class, () -> ProductItemTechService.buildDefaultRows(
                Collections.nCopies(200, old), List.of(all), List.of("S")));
    }
}
