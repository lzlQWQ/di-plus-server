package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import com.diluxue.diplus.boot.module.business.aps.node.service.ApsNodeService;
import com.diluxue.diplus.boot.module.business.aps.workflow.dao.ApsWorkflowDao;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.*;
import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductTechDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionBomVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetPartVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemColorVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemSizeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 生产订单附表的权限、行归属、旧单、档案带入及编辑回归。 */
class ProductionSnapshotsTest {

    @BeforeAll
    static void initMybatisLambdaCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ApsNodeEntity.class);
        TableInfoHelper.initTableInfo(assistant, ApsWorkflowEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductionMilestoneEntity.class);
    }

    /** 清理当前线程的权限及提交字段记录。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 主表组和每个可写业务字段分别定义新增、修改，版本和来源编码只读。 */
    @Test
    void registersAllFourGroups() {
        var fields = MvcConfig.fieldAccess();
        for (String suffix : List.of("", "Create")) {
            for (String group : List.of("productionBom", "measurements", "ratioPlans", "milestones"))
                assertTrue(fields.definition("productionOrder" + suffix, group).editable());
            assertTrue(fields.definition("productionOrderBom" + suffix, "price").editable());
            assertTrue(fields.definition("productionOrderMeasurement" + suffix, "value").editable());
            assertTrue(fields.definition("productionOrderRatioPlan" + suffix, "packCount").editable());
            assertTrue(fields.definition("productionOrderMilestone" + suffix, "plannedDate").editable());
        }
        assertFalse(fields.definition("productionOrderBom", "sourceVersion").editable());
        assertNull(fields.definition("productionOrderBomCreate", "sourceVersion"));
    }

    /** 一次请求录入四组子表，只有新增权生效，禁止误用修改权或客户端写回来源快照。 */
    @Test
    void decodeAndCreateAllGroups() throws Exception {
        var form = new ObjectMapper().findAndRegisterModules().readValue("""
                {
                  "productionBom":[{"itemId":"7","materialId":"8","quantity":"0.00000001","price":"25","unitName":"米"}],
                  "measurements":[{"itemId":"7","position":"袖长","value":"55.2","tolerance":"0.5"}],
                  "ratioPlans":[{"itemId":"7","planName":"首单","sizeName":"S","ratio":"3","packCount":8}],
                  "milestones":[{"nodeName":"开裁","plannedDate":"2027-02-13","remark":"仅修改可写"}]
                }
                """, TradeOrderAddDTO.class);
        var fields = mock(FieldAccess.class);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit("productionOrderBomCreate", "price")).thenReturn(false);
        when(fields.canEdit("productionOrderMilestoneCreate", "remark")).thenReturn(false);
        var section = new ProductionSnapshots(fields, null, null, null, null, null, null, null, null);
        var order = new TradeOrderEntity();
        section.create(order, form, true);
        var material = order.getProductionBom().getFirst();
        assertEquals(7L, material.getItemId());
        assertEquals(8L, material.getMaterialId());
        assertEquals(new BigDecimal("0.00000001"), material.getQuantity());
        assertEquals("米", material.getUnitName());
        assertNull(material.getPrice());
        assertNull(material.getSourceVersion());
        assertEquals(new BigDecimal("55.2"), order.getMeasurements().getFirst().getValue());
        assertEquals(8, order.getRatioPlans().getFirst().getPackCount());
        assertEquals("2027-02-13", order.getMilestones().getFirst().getPlannedDate().toString());
        assertNull(order.getMilestones().getFirst().getRemark());
        for (var group : List.of("productionBom", "measurements", "ratioPlans", "milestones"))
            verify(fields).requireEdit("fabricPurchaseCreate", group);
    }

    /** 显式清空、未提交、越权修改、非法主键和删行的语义不同。 */
    @Test
    void mergePreservesPrivateColumnsAndRejectsForeignLines() throws Exception {
        var permissions = new UserPermission();
        permissions.setFieldPermissions(List.of(
                new UserPermission.FieldGrant("productionOrderBom", "price", true, false),
                new UserPermission.FieldGrant("productionOrderBom", "remark", true, true),
                new UserPermission.FieldGrant("productionOrderBomCreate", "materialId", true, true)));
        RequestUtil.setPermissionSource(() -> permissions);
        var source = new ProductionBomEntity();
        source.setId(8L);
        source.setPrice(BigDecimal.TEN);
        source.setQuantity(BigDecimal.ONE);
        source.setRemark("旧值");
        source.setSourceVersion(9);
        var input = new ObjectMapper().readValue("""
                {"id":"8","price":"123","remark":null}
                """, ProductionBomUpdateDTO.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var fields = MvcConfig.fieldAccess();
            fields.setValidator(factory.getValidator());
            var group = new ProductionSection<>(mock(ProductionBomDao.class), fields, "productionBom",
                    "productionOrderBom", "quantity", ProductionBomEntity.class, ProductionBomUpdateDTO.class,
                    List.of("quantity", "price", "remark", "materialId"));
            var changed = group.merge(List.of(input), List.of(source)).getFirst();
            assertNull(changed.getRemark());
            assertEquals("旧值", source.getRemark());
            assertEquals(BigDecimal.TEN, changed.getPrice());
            assertEquals(BigDecimal.ONE, changed.getQuantity());
            assertEquals(9, changed.getSourceVersion());
            assertThrows(BusinessException.class, () -> group.merge(List.of(input, input), List.of(source)));
            assertThrows(BusinessException.class, () -> group.merge(List.of(), List.of(source)));
            input.setId(99L);
            assertThrows(BusinessException.class, () -> group.merge(List.of(input), List.of(source)));
            input.setId(null);
            input.setMaterialId(20L);
            var added = group.merge(List.of(input), List.of()).getFirst();
            assertEquals(20L, added.getMaterialId());
            assertNull(added.getPrice());
            assertThrows(BusinessException.class, () -> group.create(List.of(input), false));
        }
    }

    /** 执行流程：按每套件数计算 -> 验证整套款色和款码 -> 拒绝不匹配或缺权限的限定行。 */
    @Test
    void childUsageUsesTheSetMultiplierAndExactSkuMapping() {
        // 无关订单表不参与只读的单耗换算。
        var access = mock(FieldAccess.class);
        var snapshots = new ProductionSnapshots(access, null, null, null, null, null, null, null, null);
        // 每套含两件，来源每件耗用 0.125 米。
        var part = new ProductSetPartVO();
        part.setId(90L);
        part.setQuantity(2);
        part.setChildItemId(91L);
        part.setChildCode("衬衣");
        var line = new ProductionBomVO();
        line.setQuantity(new BigDecimal("0.125"));
        // 未限定色码时按每套直接换算，不重复乘损耗。
        var owner = new ProductItemVO();
        var child = new ProductItemVO();
        var common = snapshots.childRows(line, part, owner, child).getFirst();
        assertEquals(new BigDecimal("0.250"), common.getQuantity());
        assertEquals(91L, common.getChildItemId());
        // 限定适用色码时先检查授权，再按显式对照取套装码，不能使用子款的款色编码。
        line.setStyleColor("子款蓝");
        assertThrows(BusinessException.class, () -> snapshots.childRows(line, part, owner, child));
        when(access.canView("productItem", "mappings")).thenReturn(true);
        when(access.canView("productItem", "skus")).thenReturn(true);
        // 准备一组编号相异、款色不同的父子档案。
        fillVariant(owner, 71L, "套装蓝", "M");
        fillVariant(child, 72L, "子款蓝", "165");
        var mapping = new ProductSetSkuVO();
        mapping.setPartId(part.getId());
        mapping.setSetSkuId(71L);
        mapping.setChildSkuId(72L);
        owner.setMappings(List.of(mapping));
        // 货品规格可见仍须核对启停状态，失败不应改变待带入的单件用量。
        assertThrows(BusinessException.class, () -> snapshots.childRows(line, part, owner, child));
        assertEquals(new BigDecimal("0.125"), line.getQuantity());
        when(access.canView("productSku", "disabledFlag")).thenReturn(true);
        var mapped = snapshots.childRows(line, part, owner, child).getFirst();
        assertEquals("套装蓝", mapped.getStyleColor());
        assertEquals("M", mapped.getStyleSize());
        assertEquals(new BigDecimal("0.250"), mapped.getQuantity());
        // 不允许将不匹配的子款用量扩大为整套通用料。
        line.setStyleSize("170");
        assertThrows(BusinessException.class, () -> snapshots.childRows(line, part, owner, child));
    }

    /** 执行流程：准备一组款色和款码 -> 绑定唯一的启用规格。 */
    private void fillVariant(ProductItemVO item, Long id, String colorCode, String sizeCode) {
        // 每个款号按自身 ID 组合验证，不能以同名跨款匹配。
        var color = new ProductItemColorVO();
        color.setId(id + 100);
        color.setCode(colorCode);
        item.setColors(List.of(color));
        var size = new ProductItemSizeVO();
        size.setId(id + 200);
        size.setCode(sizeCode);
        item.setSizes(List.of(size));
        // 展开时只读取启用规格。
        var sku = new ProductSkuVO();
        sku.setId(id);
        sku.setDisabledFlag(false);
        sku.setItemColorId(color.getId());
        sku.setItemSizeId(size.getId());
        item.setSkus(List.of(sku));
    }

    /** 尺寸从所属款号预填，未授权的组不返回，已授权的历史空组为 []。 */
    @Test
    void measurementsCopiedWithoutReturningHiddenRows() {
        var fields = mock(FieldAccess.class);
        var refs = mock(OrderReferences.class);
        var products = mock(ProductItemService.class);
        var sizes = mock(ProductionMeasurementDao.class);
        var section = new ProductionSnapshots(fields, refs, null, products, null, null, sizes, null, null);
        var source = new ProductItemVO();
        var row = new ProductTechDTO.Measurement();
        row.setPosition("袖长");
        row.setLength(new BigDecimal("32.5"));
        row.setTolerance(new BigDecimal("0.5"));
        source.setMeasurements(List.of(row));
        var style = new OrderLineEntity();
        style.setItemCode("S01");
        when(products.queryDetail(7L, null)).thenReturn(source);
        when(refs.items(Set.of(7L), true)).thenReturn(Map.of(7L, style));
        when(fields.canView("fabricPurchase", "measurements")).thenReturn(true);
        when(fields.canView("productItem", "measurements")).thenReturn(true);
        assertThrows(BusinessException.class, () -> section.options(7L));
        verifyNoInteractions(products);
        when(fields.canView("productionOrderMeasurement", "itemId")).thenReturn(true);
        var result = section.options(7L);
        var measurement = result.getMeasurements().getFirst();
        row.setLength(BigDecimal.TEN);
        assertEquals(new BigDecimal("32.5"), measurement.getValue());
        assertEquals("S01", measurement.getItemCode());
        assertEquals(7L, measurement.getItemId());
        assertNull(result.getProductionBom());
        var detail = new TradeOrderVO();
        detail.setId(1L);
        section.detail(detail, null);
        assertTrue(detail.getMeasurements().isEmpty());
        assertNull(detail.getRatioPlans());
    }

    /** 生产用料及尺寸不允许挂到未选的款号，也不能靠移除明细留下悬空引用。 */
    @Test
    void invalidSnapshotIsRejectedBeforeWrite() {
        var bom = mock(ProductionBomDao.class);
        var section = new ProductionSnapshots(mock(FieldAccess.class), mock(OrderReferences.class),
                null, null, null, bom, null, null, null);
        var row = new TradeOrderEntity();
        var source = new ProductionBomEntity();
        source.setItemId(1L);
        source.setMaterialId(2L);
        source.setQuantity(BigDecimal.ONE);
        row.setProductionBom(List.of(source));
        var line = new OrderLineEntity();
        line.setItemId(3L);
        assertThrows(BusinessException.class, () -> section.validate(row, null, List.of(line), List.of()));
        var old = new TradeOrderEntity();
        old.setId(10L);
        var original = new OrderLineEntity();
        original.setItemId(1L);
        when(bom.selectList(any())).thenReturn(List.of(source));
        row.setProductionBom(null);
        assertThrows(BusinessException.class, () -> section.validate(row, old, List.of(line), List.of(original)));
        var node = new ProductionMilestoneEntity();
        node.setNodeName("计划下线");
        row.setMilestones(List.of(node));
        assertThrows(BusinessException.class, () -> section.validate(row, null, List.of(line), List.of()));
    }

    /** 同款带入只读原单，忽略其他款号、领料子款及未授权的适用条件。 */
    @Test
    void sameStyleSkipsScopedRowsInsteadOfExpandingTheirApplicability() {
        var fields = mock(FieldAccess.class);
        var refs = mock(OrderReferences.class);
        var sizes = mock(ProductionMeasurementDao.class);
        var bom = mock(ProductionBomDao.class);
        var section = new ProductionSnapshots(fields, refs, null, null, null, bom, sizes, null, null);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("productItem", "colors")).thenReturn(false);
        when(refs.items(Set.of(7L), false)).thenReturn(Map.of(7L, new OrderLineEntity()));
        var source = new TradeOrderEntity();
        source.setId(31L);
        source.setOrderNo("P31");
        source.setSizeUnit("cm");
        var size = new ProductionMeasurementEntity();
        size.setId(11L);
        size.setItemId(7L);
        size.setValue(new BigDecimal("21.5"));
        size.setRemark("不复制");
        var another = new ProductionMeasurementEntity();
        another.setItemId(8L);
        when(sizes.selectList(any())).thenReturn(List.of(size, another));
        var hidden = new ProductionBomEntity();
        hidden.setItemId(7L);
        hidden.setStyleColor("蓝");
        hidden.setAccessoryFlag(false);
        var child = new ProductionBomEntity();
        child.setItemId(7L);
        child.setChildItemId(71L);
        when(bom.selectList(any())).thenReturn(List.of(hidden, child));
        var copy = section.sameStyle(source, 7L);
        assertEquals("P31", copy.getOrderNo());
        assertEquals("cm", copy.getSizeUnit());
        assertEquals(1, copy.getMeasurements().size());
        assertEquals(size.getValue(), copy.getMeasurements().getFirst().getValue());
        assertNull(copy.getMeasurements().getFirst().getId());
        assertNull(copy.getMeasurements().getFirst().getRemark());
        assertEquals(11L, size.getId());
        assertTrue(copy.getProductionBom().isEmpty());
    }

    @Test
    void internalAndIndependentChildrenMustBothMatchFrozenSet() {
        var line = new ProductionBomEntity();
        line.setItemId(3L);
        line.setChildItemId(9L);
        var child = new ProductItemEntity();
        child.setId(9L);
        var parts = List.of(new TradeOrderEntity.SuitPart(10L, 3L, 9L, 1, false, 1, List.of()));
        ProductionSnapshots.checkChild(line, child, parts);
        child.setOwnerSetId(3L);
        ProductionSnapshots.checkChild(line, child, parts);
        assertThrows(BusinessException.class, () -> ProductionSnapshots.checkChild(line, child, List.of()));
        assertThrows(BusinessException.class, () -> ProductionSnapshots.checkChild(line, null, parts));
        child.setOwnerSetId(4L);
        assertThrows(BusinessException.class, () -> ProductionSnapshots.checkChild(line, child, parts));
    }

    /** 周期节点新增手选 nodeId 映射 nodeName 权限、严禁开放自动来源与手调标志写入、增量编辑不误删省略行并裁剪不可见来源。 */
    @Test
    void milestoneNodeBindingIncrementalEditAndSourceProtection() throws Exception {
        // 验证 AddDTO/UpdateDTO 均不开放 workflowRowId 与 manualAdjustedFlag 写入入口
        assertThrows(NoSuchFieldException.class, () -> ProductionMilestoneAddDTO.class.getDeclaredField("workflowRowId"));
        assertThrows(NoSuchFieldException.class, () -> ProductionMilestoneAddDTO.class.getDeclaredField("manualAdjustedFlag"));
        assertThrows(NoSuchFieldException.class, () -> ProductionMilestoneUpdateDTO.class.getDeclaredField("workflowRowId"));
        assertThrows(NoSuchFieldException.class, () -> ProductionMilestoneUpdateDTO.class.getDeclaredField("manualAdjustedFlag"));

        // 手选大货/通用生产节点：仅传 nodeId 不传 nodeName 时由服务端校验并填充档案真实名称
        var perm = new UserPermission();
        perm.setPermissionList(List.of(ApsNodeEntity.PERM_QUERY));
        RequestUtil.setPermissionSource(() -> perm);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(fields.submitted(any(), anyString())).thenAnswer(inv -> {
            Set<String> props = RequestUtil.getSubmittedProperties(inv.getArgument(0));
            return props != null && props.contains(inv.getArgument(1));
        });
        when(fields.merge(any(), any())).thenAnswer(inv -> inv.getArgument(0));

        var milestoneDao = mock(ProductionMilestoneDao.class);
        var scopes = mock(DataScopeOperations.class);
        when(scopes.read(any(LambdaQueryWrapper.class), any(), any())).thenAnswer(inv -> inv.getArgument(0));
        var apsNodeService = mock(ApsNodeService.class);
        var apsNodeDao = mock(ApsNodeDao.class);
        var apsWorkflowDao = mock(ApsWorkflowDao.class);
        var section = new ProductionSnapshots(fields, mock(OrderReferences.class), null, null, scopes,
                mock(ProductionBomDao.class), mock(ProductionMeasurementDao.class),
                mock(ProductionRatioPlanDao.class), milestoneDao);
        section.bindApsDependencies(apsNodeService, apsNodeDao, apsWorkflowDao);

        ApsNodeEntity lockedNode = new ApsNodeEntity();
        lockedNode.setId(501L);
        when(apsNodeDao.lockNodes(List.of(501L))).thenReturn(List.of(lockedNode));
        ApsNodeVO validNode = new ApsNodeVO();
        validNode.setId(501L);
        validNode.setName("大货裁剪");
        when(apsNodeService.queryReferences(List.of(501L), ApsNodeEntity.OrderType.ORDER.getValue()))
                .thenReturn(List.of(validNode));

        TradeOrderAddDTO addDto = new TradeOrderAddDTO();
        ProductionMilestoneAddDTO manualNode = new ProductionMilestoneAddDTO();
        manualNode.setNodeId(501L);
        manualNode.setPlannedDate(LocalDate.of(2026, 12, 10));
        addDto.setMilestones(List.of(manualNode));
        TradeOrderEntity created = new TradeOrderEntity();
        ProductionSnapshots.MilestonePlan plan = section.create(created, addDto, null, true);
        assertNotNull(plan);
        assertEquals(1, created.getMilestones().size());
        assertEquals("大货裁剪", created.getMilestones().getFirst().getNodeName());
        assertNull(created.getMilestones().getFirst().getWorkflowRowId());
        assertEquals(ProductionMilestoneEntity.MANUAL_ADJUSTED_NO, created.getMilestones().getFirst().getManualAdjustedFlag());

        // 非大货或超范围节点（queryReferences 返回空）必须拒绝
        when(apsNodeService.queryReferences(List.of(501L), ApsNodeEntity.OrderType.ORDER.getValue())).thenReturn(List.of());
        assertThrows(BusinessException.class, () -> section.create(new TradeOrderEntity(), addDto, null, true));

        // 增量编辑只提交一行备注变更，省略的另一已有行绝不被当作删除
        ProductionMilestoneEntity row1 = new ProductionMilestoneEntity();
        row1.setId(1L);
        row1.setPositionNo(1);
        row1.setNodeName("裁剪");
        row1.setPlannedDate(LocalDate.of(2026, 12, 10));
        row1.setManualAdjustedFlag(0);
        ProductionMilestoneEntity row2 = new ProductionMilestoneEntity();
        row2.setId(2L);
        row2.setPositionNo(2);
        row2.setNodeId(888L);
        row2.setNodeName("隐藏节点");
        row2.setWorkflowRowId(999L);
        row2.setPlannedDate(LocalDate.of(2026, 12, 15));
        row2.setManualAdjustedFlag(0);
        when(milestoneDao.selectList(any())).thenReturn(List.of(row1, row2));

        TradeOrderUpdateDTO updateDto = new TradeOrderUpdateDTO();
        ProductionMilestoneUpdateDTO patch1 = new ProductionMilestoneUpdateDTO();
        patch1.setId(1L);
        patch1.setRemark("仅改备注");
        RequestUtil.recordSubmittedProperties(patch1, Set.of("id", "remark"));
        updateDto.setMilestones(List.of(patch1));
        RequestUtil.recordSubmittedProperties(updateDto, Set.of("milestones"));
        TradeOrderEntity oldOrder = new TradeOrderEntity();
        oldOrder.setId(10L);
        TradeOrderEntity nextOrder = new TradeOrderEntity();
        nextOrder.setId(10L);
        ProductionSnapshots.MilestonePlan updatePlan = section.update(nextOrder, oldOrder, updateDto, null, true);
        assertEquals(2, updatePlan.rows().size(), "增量编辑省略旧行不得误删");
        assertEquals(List.of(1L, 2L), updatePlan.oldKeys());

        // 详情来源裁剪：节点 888 不在当前用户可见范围内时清空 nodeId/nodeName/workflowRowId，历史纯文本行 1 保留原名称
        when(apsNodeDao.selectList(any())).thenReturn(List.of());
        TradeOrderVO detail = new TradeOrderVO();
        detail.setId(10L);
        section.detail(detail, null);
        assertEquals(2, detail.getMilestones().size());
        assertEquals("裁剪", detail.getMilestones().get(0).getNodeName());
        assertNull(detail.getMilestones().get(1).getNodeId());
        assertNull(detail.getMilestones().get(1).getNodeName());
        assertNull(detail.getMilestones().get(1).getWorkflowRowId());
    }
}
