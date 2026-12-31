package com.diluxue.diplus.boot.module.business.mps.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsUpdateDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsData;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemBrandDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetPartEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 在内存验证套装 → 独立子款 → 生产行核销，不连接业务库。 */
@ExtendWith(MockitoExtension.class)
class MpsSuitServiceTest {
    @Mock ProductItemDao items;
    @Mock ProductItemColorDao colors;
    @Mock ProductItemSizeDao sizes;
    @Mock ProductSkuDao skus;
    @Mock ProductItemBrandDao brands;
    @Mock ProductSetSkuDao mapping;
    @Mock AutomationService automation;
    @Mock DataScopeOperations scopes;
    @Mock MpsSuitService frozen;
    @InjectMocks MpsSuitService suits;
    @InjectMocks MpsService mps;

    /** 使用独立颜色、尺码，证明拆单没有照抄套装原行。 */
    private MpsSuitService.Part part() {
        var relation = new ProductSetPartEntity();
        relation.setId(41L);
        relation.setSetItemId(1L);
        relation.setChildItemId(2L);
        relation.setQuantity(3);
        var child = new ProductItemEntity();
        child.setId(2L);
        child.setCode("CH-2");
        child.setName("裤子");
        var source = new OrderLineEntity();
        source.setId(51L);
        source.setItemId(1L);
        source.setColorCode("B");
        source.setSizeName("M");
        source.setPo("PO-2");
        source.setQuantity(BigDecimal.TEN);
        return new MpsSuitService.Part(relation, child, 2, List.of(source));
    }

    /** 每款各设独立款色和款码。 */
    private ProductSkuEntity sku(long id, long item) {
        var sku = new ProductSkuEntity();
        sku.setId(id);
        sku.setItemId(item);
        sku.setItemColorId(item + 10);
        sku.setItemSizeId(item + 20);
        return sku;
    }

    /** 准备完整、缺失或错误的规格对照。 */
    private void catalog(Long child, boolean ambiguous) {
        var setColor = new ProductItemColorEntity();
        setColor.setId(11L);
        setColor.setCode("B");
        setColor.setItemId(1L);
        var childColor = new ProductItemColorEntity();
        childColor.setId(12L);
        childColor.setName("藏青");
        childColor.setItemId(2L);
        when(colors.selectList(any())).thenReturn(List.of(setColor, childColor));
        var setSize = new ProductItemSizeEntity();
        setSize.setId(21L);
        setSize.setCode("M");
        setSize.setItemId(1L);
        var childSize = new ProductItemSizeEntity();
        childSize.setId(22L);
        childSize.setName("170");
        childSize.setItemId(2L);
        when(sizes.selectList(any())).thenReturn(List.of(setSize, childSize));
        when(skus.selectList(any())).thenReturn(ambiguous
                ? List.of(sku(31L, 1L), sku(32L, 2L), sku(33L, 1L)) : List.of(sku(31L, 1L), sku(32L, 2L)));
        var link = new ProductSetSkuEntity();
        link.setPartId(41L);
        link.setSetSkuId(31L);
        link.setChildSkuId(child);
        when(mapping.selectList(any())).thenReturn(child == null ? List.of() : List.of(link));
    }

    @Test
    void splitsByUniqueSkuAndUsesChildColorAndSize() {
        catalog(32L, false);
        var part = part();
        var row = suits.expand(List.of(part), null).get(41L).getFirst();
        assertEquals(31L, row.setSkuId);
        assertEquals(32L, row.childSkuId);
        assertEquals(1L, row.setItemId);
        assertEquals(2L, row.itemId);
        assertEquals("藏青", row.color);
        assertEquals("170", row.sizeName);
        assertEquals("PO-2", row.po);
        assertEquals(51L, row.productionLineId);
        assertEquals(BigDecimal.valueOf(30), row.quantity);
        assertEquals(part.quantity(), row.quantity);
        assertEquals("CH-2", part.suffix(1));
        assertEquals("裤子", part.suffix(2));
        assertEquals("2", part.suffix(3));
    }

    @Test
    void missingMappingCannotFallBackToParentSku() {
        catalog(null, false);
        assertThrows(BusinessException.class, () -> suits.expand(List.of(part()), null));
    }

    @Test
    void sameColorAndSizeNeedAnUnambiguousSource() {
        catalog(32L, true);
        assertThrows(BusinessException.class, () -> suits.expand(List.of(part()), null));
    }

    /** 套装拆分沿用原单明确指定的父规格，同色同码也不能代替已失效或缺少映射的原规格。 */
    @Test
    void explicitOrderSkuResolvesOnlyThatParentAndStillRequiresItsOwnChildMapping() {
        catalog(32L, true);
        var part = part();
        var source = part.rows().getFirst();
        source.setSkuId(31L);
        assertEquals(32L, suits.expand(List.of(part), null).get(41L).getFirst().childSkuId);
        source.setSkuId(33L);
        assertThrows(BusinessException.class, () -> suits.expand(List.of(part), null));
        source.setSkuId(34L);
        assertThrows(BusinessException.class, () -> suits.expand(List.of(part), null));
    }

    @Test
    void cannotBindSkuBelongingToAnotherItem() {
        catalog(31L, false);
        assertThrows(BusinessException.class, () -> suits.expand(List.of(part()), null));
    }

    @Test
    void ordinaryAndChildReservationsNeverDoubleCountSets() {
        catalog(32L, false);
        var row = suits.expand(List.of(part()), null).get(41L).getFirst();
        var sibling = new MpsLine();
        sibling.productionLineId = 51L;
        sibling.itemId = 3L;
        sibling.setItemId = 1L;
        sibling.piecesPerSet = 2;
        sibling.quantity = BigDecimal.valueOf(20);
        assertFalse(MpsService.occupiedBy(List.of(sibling), 2L));
        assertTrue(MpsService.occupiedBy(List.of(row), 2L));
        assertTrue(MpsService.occupiedBy(List.of(new MpsLine()), 2L));
        assertEquals(0, MpsService.occupiedSets(List.of(sibling, row)).get(51L).compareTo(BigDecimal.TEN));
        var material = new MpsData.Material(1L, 2L, false, null, null, null, null, null, null,
                null, null, null, BigDecimal.valueOf(2), BigDecimal.ZERO, List.of(51L));
        assertEquals(0, MpsService.allocate(material, List.of(row)).getFirst().quantity().compareTo(BigDecimal.valueOf(20)));
    }

    @Test
    void editingSplitAllowsExtensionsButRejectsChangedQuantityAndRemoval() {
        var row = new MpsLine();
        row.id = 1L;
        row.quantity = BigDecimal.TEN;
        var patch = new MpsUpdateDTO.Line(1L, null, null, "检验", Map.of("ext_col", List.of("值")));
        assertDoesNotThrow(() -> MpsService.checkSplitPatch(List.of(patch), List.of(row)));
        assertThrows(BusinessException.class, () -> MpsService.checkSplitPatch(List.of(), List.of(row)));
        assertThrows(BusinessException.class, () -> MpsService.checkSplitPatch(List.of(patch, patch), List.of(row)));
        var changed = new MpsUpdateDTO.Line(1L, null, BigDecimal.ONE, null, null);
        assertThrows(BusinessException.class, () -> MpsService.checkSplitPatch(List.of(changed), List.of(row)));
    }

    @Test
    void changingOrderStylesRetainsOriginalSetAndFreezesOnlyNewStyles() {
        var original = new TradeOrderEntity.SuitPart(10L, 1L, 2L, 3, true, 1, List.of());
        var added = new TradeOrderEntity.SuitPart(20L, 3L, 4L, 1, true, 1, List.of());
        var before = new TradeOrderEntity();
        before.setSuitData(new TradeOrderEntity.SuitData(List.of(original)));
        var row = new TradeOrderEntity();
        var first = new OrderLineEntity();
        first.setItemId(1L);
        var second = new OrderLineEntity();
        second.setItemId(3L);
        when(frozen.freeze(java.util.Set.of(1L, 3L))).thenReturn(new TradeOrderEntity.SuitData(List.of(original, added)));
        when(frozen.freeze(java.util.Set.of(1L))).thenReturn(new TradeOrderEntity.SuitData(List.of(original)));
        mps.freezeSuit(row, before, List.of(first, second));
        verify(frozen).lockChangedParts(List.of(original), List.of(original, added));
        assertEquals(List.of(original, added), row.getSuitData().parts());
        var removed = new TradeOrderEntity();
        mps.freezeSuit(removed, row, List.of(first));
        assertEquals(List.of(original), removed.getSuitData().parts());
        verify(frozen, times(2)).freeze(any());
    }

    /** 执行流程：冻结旧组成 -> 新增子款或规格关系时复核范围和归属 -> 未变化快照无需读取当前子款。 */
    @Test
    void changedSuitPartsCheckCurrentChildWithoutRebindingFrozenRows() {
        // 原快照引用保持不变，不跨阶段重新读取或改绑。
        var original = new TradeOrderEntity.SuitPart(10L, 1L, 2L, 3, true, 1, List.of());
        suits.lockChangedParts(List.of(original), List.of(original));
        verifyNoInteractions(items, scopes);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "mps-suit"), ProductItemEntity.class);
        // 模拟转款后只剩父款权限，补充原子款的规格关系同样属于新引用。
        var mapped = new TradeOrderEntity.SuitPart(10L, 1L, 2L, 3, true, 1,
                List.of(new TradeOrderEntity.SuitPair(3L, 4L)));
        when(items.selectList(any())).thenReturn(List.of());
        assertThrows(BusinessException.class, () -> suits.lockChangedParts(List.of(original), List.of(mapped)));
        verify(items).selectList(argThat(q -> q.getSqlSegment().contains("FOR SHARE")));
        // 同一个可见主键也不能挪用其他套装的内建子款。
        var child = new ProductItemEntity();
        child.setId(2L);
        child.setSetFlag(false);
        child.setOwnerSetId(9L);
        when(items.selectList(any())).thenReturn(List.of(child));
        assertThrows(BusinessException.class, () -> suits.lockChangedParts(List.of(), List.of(original)));
        child.setOwnerSetId(1L);
        assertDoesNotThrow(() -> suits.lockChangedParts(List.of(), List.of(original)));
    }

    @Test
    void fillingMissingMappingDoesNotReplaceExistingMappingsOrUsage() {
        var pair = new TradeOrderEntity.SuitPair(1L, 2L);
        var added = new TradeOrderEntity.SuitPair(3L, 4L);
        var old = new TradeOrderEntity.SuitPart(11L, 21L, 31L, 2, true, 1, List.of(pair));
        var current = new TradeOrderEntity.SuitPart(11L, 21L, 31L, 4, false, 2,
                List.of(new TradeOrderEntity.SuitPair(1L, 9L), added));
        var merged = MpsService.retainSuit(List.of(old), List.of(current));
        assertEquals(List.of(pair, added), merged.getFirst().mappings());
        assertEquals(2, merged.getFirst().quantity());
        assertTrue(merged.getFirst().primaryFlag());
    }

    @Test
    void approvalRefusesChangedSkuEvenWhenChildCountAndColorStillMatch() {
        catalog(32L, false);
        var row = suits.expand(List.of(part()), null).get(41L).getFirst();
        var copy = new MpsLine();
        copy.productionLineId = row.productionLineId;
        copy.itemId = row.itemId;
        copy.setItemId = row.setItemId;
        copy.setSkuId = row.setSkuId;
        copy.childSkuId = row.childSkuId;
        copy.quantity = row.quantity;
        assertDoesNotThrow(() -> MpsService.verifySplitRows(List.of(row), List.of(copy)));
        copy.childSkuId = 77L;
        assertThrows(BusinessException.class, () -> MpsService.verifySplitRows(List.of(row), List.of(copy)));
    }

    @Test
    void sourceUsageDoesNotFollowCatalogAndReboundSkuFails() {
        var saved = new TradeOrderEntity.SuitPart(41L, 1L, 2L, 9, true, 1,
                List.of(new TradeOrderEntity.SuitPair(31L, 32L)));
        var restored = MpsSuitService.restore(new TradeOrderEntity.SuitData(List.of(saved)), List.of(part().relation()));
        assertEquals(9, restored.getFirst().getQuantity());
        assertTrue(MpsService.belongsToPart(null, restored.getFirst()));
        assertTrue(MpsService.belongsToPart(2L, restored.getFirst()));
        assertFalse(MpsService.belongsToPart(3L, restored.getFirst()));
        var row = new MpsLine();
        row.setSkuId = 31L;
        row.childSkuId = 32L;
        assertDoesNotThrow(() -> MpsService.checkMappings(saved, List.of(row)));
        row.childSkuId = 33L;
        assertThrows(BusinessException.class, () -> MpsService.checkMappings(saved, List.of(row)));
    }

    @Test
    void disabledCompanyPolicyDoesNotReadSourceOrRequireTransfer() {
        when(automation.get(MpsPolicies.ENABLED)).thenReturn(false);
        mps.generateOnApproval(new TradeOrderEntity());
        verifyNoInteractions(scopes, mapping, sizes, colors, skus, brands);
    }

    @Test
    void automationCannotBypassTransferAuthorization() {
        when(automation.get(MpsPolicies.ENABLED)).thenReturn(true);
        assertThrows(BusinessException.class, () -> mps.generateOnApproval(new TradeOrderEntity()));
        verifyNoInteractions(scopes, mapping, sizes, colors, skus, brands);
    }
}
