package com.diluxue.diplus.boot.module.business.order.custom.service;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import java.util.List;
import com.diluxue.diplus.boot.module.business.order.custom.domain.dto.CustomOrderUpdateDTO.Selection;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesProduction;
import com.diluxue.diplus.boot.module.business.order.custom.domain.entity.CustomOrderLine;
import com.diluxue.diplus.boot.module.business.order.custom.domain.entity.CustomOrder;
import com.diluxue.diplus.boot.module.business.order.custom.domain.entity.CustomOrder.Technical;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductTechDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechEntity;
import java.util.Map;
import com.diluxue.diplus.boot.module.business.order.custom.service.CustomOrderService.Action;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 定制与通知的状态约束、换算精度及重复请求。 */
class CustomOrderServiceTest {
    /** 全部门与全部款类独立判断，明细动态条件不可绕开隐藏销售行。 */
    @Test void detailFilterRequiresAllSourceRowsAndBothStages() {
        // 仅在两项业务范围齐备时允许筛选，不把旧范围当作双权。
        var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 11L, List.of());
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 11L, List.of());
        for (var stage : ResolvedDataScope.ProductStage.values()) {
            var items = all.withProductStage(stage);
            assertEquals(stage == ResolvedDataScope.ProductStage.BOTH, CustomOrderService.allowsDetailFilter(all, items));
            assertFalse(CustomOrderService.allowsDetailFilter(self, items));
            assertFalse(CustomOrderService.allowsDetailFilter(all, self.withProductStage(stage)));
        }
        assertFalse(CustomOrderService.allowsDetailFilter(all, null));
    }

    /** 核对三类原单的新旧动作 -> 隐藏未授权类型 -> 保留无关历史文字。 */
    @Test void historyUsesVisibleKindWithoutChangingUnrelatedEntries() {
        // 三种单据共用审计入口，动作前只出现本单对应的类型。
        assertEquals("定制单 · 带入款号技术资料", CustomOrderService.historyOperation("CUSTOM", Action.technical.title));
        assertEquals("生产定制单 · 作废", CustomOrderService.historyOperation("PRODUCTION", Action.cancel.title));
        assertEquals("生产通知 · 确认转生产", CustomOrderService.historyOperation("NOTICE", Action.produce.title));
        // 兼容原先动作和模块名连写的记录，无权时新旧文案都不泄露具体种类。
        assertEquals("定制单 · 带入款号技术资料", CustomOrderService.historyOperation("CUSTOM", "带入款号技术资料定制单与生产通知"));
        assertEquals("带入款号技术资料", CustomOrderService.historyOperation(null, Action.technical.title));
        assertEquals("作废", CustomOrderService.historyOperation(null, "作废定制单与生产通知"));
        // 不能仅凭模块名后缀改写未知动作。
        assertEquals("迁移定制单与生产通知", CustomOrderService.historyOperation("CUSTOM", "迁移定制单与生产通知"));
    }

    /** 草稿允许显式带入 -> 已提交、旧版本均拒绝。 */
    @Test void technicalDataOnlyOnCurrentDraft() {
        // 无需增加审批状态，也不能越过现有状态机。
        var draft = new CustomOrder();
        draft.status = "DRAFT";
        draft.version = 2;
        // 核实当前草稿和旧请求的差异。
        CustomOrderService.validate(draft,2,Action.technical);
        assertThrows(BusinessException.class,() -> CustomOrderService.validate(draft,1,Action.technical));
        draft.status = "SUBMITTED";
        // 提交后不能改写历史。
        assertThrows(BusinessException.class,() -> CustomOrderService.validate(draft,2,Action.technical));
    }

    /** 带入尺寸 -> 清理动态列和来源主键 -> 验证精度与原数据隔离。 */
    @Test void technicalValuesDoNotCopySourceMetadata() {
        // 模拟有来源行标识和受限动态列的尺寸。
        var source = new ProductTechDTO.Measurement();
        source.setLength(new BigDecimal("12345678.1234"));
        source.setId(10L);
        source.setRowExtensions(Map.of("restricted",List.of("hidden")));
        // 原生尺寸精度保留，但不允许沿用款号权限之外的数据。
        var row = CustomOrderService.copyTechnicalRows(List.of(source),ProductTechDTO.Measurement.class).getFirst();
        assertEquals(source.getLength(),row.getLength());
        assertNull(row.getId());
        assertNull(row.getRowExtensions());
        // 拷贝过程不得污染同一事务内的原始资料。
        assertEquals(10L,source.getId());
        assertTrue(source.getRowExtensions().containsKey("restricted"));
    }

    /** 核对款号及版本 -> 同版换款、版本变化、漏款、重复均拒绝。 */
    @Test void technicalDataMustCoverCurrentStylesExactly() {
        // 原单只持有一款资料。
        var saved = new Technical(9L,2,List.of(),List.of(),List.of(),List.of());
        // 先核对原始版本，再分别模拟版本变化和换款。
        var style = new ProductItemEntity();
        style.setId(9L);
        style.setVersion(2);
        CustomOrderService.checkTechnicalVersions(List.of(saved),List.of(style));
        assertThrows(BusinessException.class,() -> CustomOrderService.checkTechnicalVersions(List.of(saved),List.of()));
        style.setVersion(3);
        assertThrows(BusinessException.class,() -> CustomOrderService.checkTechnicalVersions(List.of(saved),List.of(style)));
        style.setId(10L);
        style.setVersion(2);
        assertThrows(BusinessException.class,() -> CustomOrderService.checkTechnicalVersions(List.of(saved),List.of(style)));
        // 重复原款不能冒充另一款。
        var other = new ProductItemEntity();
        other.setId(9L);
        other.setVersion(2);
        assertThrows(BusinessException.class,() -> CustomOrderService.checkTechnicalVersions(List.of(saved,saved),List.of(style,other)));
    }

    /** 仅原款仍绑定的附件可预览 -> 已移除、新增或其他款号均排除。 */
    @Test void detachedFilesCannotBeRecoveredFromHistory() {
        // 原文件与新文件仅有一个交集。
        var saved = new Technical(9L,2,List.of(),List.of(),List.of(),List.of("10","11"));
        var current = new ProductItemTechEntity();
        current.setId(9L);
        current.setAttachments(List.of("11","12"));
        // 重新核对绑定，不按文件名称或跨款号复用。
        assertEquals(List.of("11"),CustomOrderService.attached(saved,current));
        current.setId(10L);
        assertTrue(CustomOrderService.attached(saved,current).isEmpty());
        assertTrue(CustomOrderService.attached(saved,null).isEmpty());
    }
    /** 混合已解除和在途目标时不重复作废，无权目标和已审核目标逐项拒绝。 */
    @Test void reverseProtectsEveryTarget() {
        var ids = List.of(1L,2L,3L);
        var docs = ids.stream().map(id -> {
            var doc = new TradeOrderEntity();
            doc.setId(id);
            doc.setStatus(id == 2 ? "CANCELLED" : "DRAFT");
            doc.setDeleted(id == 3);
            return doc;
        }).toList();
        assertEquals(List.of(1L),CustomOrderService.pendingTargets(ids,docs));
        assertThrows(BusinessException.class,() -> CustomOrderService.pendingTargets(ids,docs.subList(0,2)));
        docs.getFirst().setStatus("APPROVED");
        assertThrows(BusinessException.class,() -> CustomOrderService.pendingTargets(ids,docs));
    }
    /** 正向流转 -> 逆向撤销 -> 草稿作废，每一步拒绝上次版本。 */
    @Test void lifecycle() {
        var doc = new CustomOrder();
        doc.kind = "NOTICE";
        doc.status = "DRAFT";
        doc.version = 1;
        for (var action : new Action[]{Action.submit,Action.approve,Action.finance,Action.produce,
                Action.reverse,Action.unfinance,Action.unapprove,Action.withdraw,Action.cancel}) {
            CustomOrderService.validate(doc,doc.version,action);
            assertThrows(BusinessException.class,() -> CustomOrderService.validate(doc,doc.version-1,action));
            doc.status = action.to;
            doc.version++;
            assertThrows(BusinessException.class,() -> CustomOrderService.validate(doc,doc.version,action));
        }
        assertEquals("VOID",doc.status);
    }

    /** 先转部分行，再撤销另一张整单，不允许混组或撤掉一半。 */
    @Test void partialProductionRequiresExactMembership() {
        var first = new CustomOrderLine();
        first.id = 1L;
        first.productionId = 11L;
        var second = new CustomOrderLine();
        second.id = 2L;
        second.productionId = 11L;
        var another = new CustomOrderLine();
        another.id = 3L;
        another.productionId = 22L;
        var pending = new CustomOrderLine();
        pending.id = 4L;
        var rows = List.of(first, second, another, pending);
        assertEquals(List.of(pending), CustomOrderService.productionGroup(rows, Action.produce, null));
        assertEquals(List.of(pending), CustomOrderService.productionGroup(rows, Action.produce, List.of(new Selection(4L))));
        assertEquals(List.of(first, second), CustomOrderService.productionGroup(rows, Action.reverse,
                List.of(new Selection(2L), new Selection(1L))));
        for (var keys : List.of(List.of(1L), List.of(1L, 3L), List.of(1L, 2L, 3L), List.of(3L, 3L), List.of(4L), List.of(7L))) {
            assertThrows(BusinessException.class, () -> CustomOrderService.productionGroup(rows, Action.reverse,
                    keys.stream().map(Selection::new).toList()));
        }
        assertThrows(BusinessException.class, () -> CustomOrderService.productionGroup(rows, Action.produce, List.of(new Selection(2L))));
        assertThrows(BusinessException.class, () -> CustomOrderService.productionGroup(rows, Action.produce, List.of()));
    }

    /** 锁定目标必须仍为原版本。即便销售行相同，也不可跨销售单、跨生产单或漏行撤回。 */
    @Test void reverseUsesTargetVersionAndBothEndsOfTheLink() {
        var draft = new TradeOrderEntity();
        draft.setId(32L);
        draft.setVersion(2);
        CustomOrderService.verifyTargetVersion(List.of(draft),2);
        assertThrows(BusinessException.class,() -> CustomOrderService.verifyTargetVersion(List.of(draft),1));
        assertThrows(BusinessException.class,() -> CustomOrderService.verifyTargetVersion(List.of(draft,draft),2));
        assertThrows(BusinessException.class,() -> CustomOrderService.pendingTargets(List.of(32L,35L),List.of(draft,draft)));
        var row = new CustomOrderLine();
        row.salesId = 8L;
        row.salesLineId = 17L;
        row.productionId = 32L;
        var link = new SalesProduction();
        link.setId(86L);
        link.setSalesId(8L);
        link.setSalesLineId(17L);
        link.setProductionId(32L);
        var rows = List.of(row);
        var links = List.of(link);
        CustomOrderService.verifyTargetLinks(8L,rows,links);
        assertThrows(BusinessException.class,() -> CustomOrderService.verifyTargetLinks(8L,rows,List.of()));
        assertThrows(BusinessException.class,() -> CustomOrderService.verifyTargetLinks(8L,rows,List.of(link,link)));
        link.setSalesId(77L);
        assertThrows(BusinessException.class,() -> CustomOrderService.verifyTargetLinks(8L,rows,links));
        link.setSalesId(8L);
        link.setProductionId(66L);
        assertThrows(BusinessException.class,() -> CustomOrderService.verifyTargetLinks(8L,rows,links));
        link.setProductionId(32L);
        link.setSalesLineId(18L);
        assertThrows(BusinessException.class,() -> CustomOrderService.verifyTargetLinks(8L,rows,links));
    }

    /** 同一生产单混入其他销售单时整单不显示，其他合法目标不受影响。 */
    @Test void transferDoesNotMaskForeignOrDuplicateSalesLinks() {
        var first = new SalesProduction();
        first.setId(10L);
        first.setSalesId(8L);
        first.setSalesLineId(80L);
        first.setProductionId(22L);
        var second = new SalesProduction();
        second.setId(11L);
        second.setSalesId(8L);
        second.setSalesLineId(81L);
        second.setProductionId(23L);
        var mixed = new SalesProduction();
        mixed.setId(12L);
        mixed.setSalesId(9L);
        mixed.setSalesLineId(90L);
        mixed.setProductionId(22L);
        var links = List.of(first, second, mixed);
        assertEquals(Map.of(81L, second), CustomOrderService.ownedTargetLinks(8L, links));
        mixed.setSalesId(8L);
        mixed.setSalesLineId(81L);
        assertTrue(CustomOrderService.ownedTargetLinks(8L, links).isEmpty());
    }

    /** 同厂分单重新检查范围、状态、工厂和版本，拒绝跨厂和审批变动的目标。 */
    @Test void factorySelectionUsesOriginalProductionVersions() {
        var first = new TradeOrderEntity();
        first.setId(20L);
        first.setFactoryId(7L);
        first.setVersion(4);
        first.setStatus("APPROVED");
        var second = new TradeOrderEntity();
        second.setId(21L);
        second.setFactoryId(7L);
        second.setVersion(8);
        second.setStatus("FINANCED");
        var targets = Map.of(20L, first, 21L, second);
        var versions = Map.of(20L, 4, 21L, 8);
        CustomOrderService.verifyFactoryTargets(targets, versions, 7L);
        assertThrows(BusinessException.class, () -> CustomOrderService.verifyFactoryTargets(Map.of(20L, first), versions, 7L));
        second.setVersion(9);
        assertThrows(BusinessException.class, () -> CustomOrderService.verifyFactoryTargets(targets, versions, 7L));
        second.setVersion(8);
        second.setFactoryId(8L);
        assertThrows(BusinessException.class, () -> CustomOrderService.verifyFactoryTargets(targets, versions, 7L));
        second.setFactoryId(7L);
        second.setAdjustmentStatus("PENDING");
        assertThrows(BusinessException.class, () -> CustomOrderService.verifyFactoryTargets(targets, versions, 7L));
        second.setAdjustmentStatus(null);
        second.setStatus("DRAFT");
        assertThrows(BusinessException.class, () -> CustomOrderService.verifyFactoryTargets(targets, versions, 7L));
    }

    /** 部分转产期间禁止撤财审或进入普通修改，撤清后才恢复财审态。 */
    @Test void partialProductionLocksHigherTransitions() {
        var doc = new CustomOrder();
        doc.kind = "NOTICE";
        doc.version = 3;
        doc.status = CustomOrderService.productionStatus(1, 2);
        assertEquals("PART_PRODUCED", doc.status);
        CustomOrderService.validate(doc, 3, Action.produce);
        CustomOrderService.validate(doc, 3, Action.reverse);
        assertThrows(BusinessException.class, () -> CustomOrderService.validate(doc, 2, Action.reverse));
        assertThrows(BusinessException.class, () -> CustomOrderService.validate(doc, 3, Action.unfinance));
        assertThrows(BusinessException.class, () -> CustomOrderService.validate(doc, 3, Action.update));
        assertEquals("FINANCED", CustomOrderService.productionStatus(0, 2));
        assertEquals("PRODUCED", CustomOrderService.productionStatus(2, 2));
        assertThrows(BusinessException.class, () -> CustomOrderService.productionStatus(3, 2));
    }

    /** 定制单即使已财审也不得绕过销售来源核对。 */
    @Test void requireNotice() {
        var doc = new CustomOrder();
        doc.status = "FINANCED";
        doc.version = 2;
        for (var kind : new String[]{"CUSTOM","PRODUCTION"}) {
            doc.kind = kind;
            assertThrows(BusinessException.class,() -> CustomOrderService.validate(doc,2,Action.produce));
        }
    }

    /** 大数与八位小数件数完整保留，无效组成禁止自动生成。 */
    @Test void parts() {
        var value = new BigDecimal("1234567890123456.12345678");
        assertEquals(new BigDecimal("3703703670370368.37037034"),CustomOrderService.multiply(value,3));
        assertThrows(BusinessException.class,() -> CustomOrderService.multiply(value,0));
        assertThrows(BusinessException.class,() -> CustomOrderService.multiply(value,null));
    }
}
