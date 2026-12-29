package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import com.diluxue.diplus.base.module.support.dict.service.DictService;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLotDao;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 核对专用库存入口的字段目录、单据类型和物料分类，测试不连接业务库。
 * @author DiPlus
 * @since 2026/12/29
 */
class StockDedicatedTest {
    /** 构造真实字段目录 -> 逐类核对来源及可编辑字段 -> 校验计算字段只读。 */
    @Test
    void separateKindsAndFields() {
        // 构造工具、易耗品全部独立资源，验证新增和修改互不串权。
        var registry = new FieldAccess(
                StockFields.Toolin.class, StockFields.ToolinCreate.class,
                StockFields.Toolout.class, StockFields.TooloutCreate.class,
                StockFields.Tooltransfer.class, StockFields.TooltransferCreate.class,
                StockFields.Toolcount.class, StockFields.ToolcountCreate.class,
                StockFields.Consumein.class, StockFields.ConsumeinCreate.class,
                StockFields.Consumeout.class, StockFields.ConsumeoutCreate.class,
                StockFields.Consumetransfer.class, StockFields.ConsumetransferCreate.class,
                StockFields.Consumecount.class, StockFields.ConsumecountCreate.class);
        // 两个台账各有四种独立单据类型。
        for (var kind : StockKind.values()) {
            if (kind.dedicatedLedger() == null) continue;
            assertEquals(kind.name().startsWith("tool") ? "工具" : "易耗品", kind.dedicatedLedger().materialKind());
            assertTrue(registry.definition(kind.resource + "Create", "quantity").editable());
            assertFalse(registry.definition(kind.resource, "number").editable());
            assertEquals(kind.receipt(), registry.definition(kind.resource, "materialId").editable());
            assertFalse(kind.columns.contains("styleId"));
            if (kind.stocktake()) assertFalse(registry.definition(kind.resource, "difference").editable());
        }
    }

    /** 直接传入主键也不能跨账选批，只有原台账能锁定并复核可用量。 */
    @Test
    void onlyMatchingLedgerCanReadOrLockTheMirror() {
        var dao = mock(StockLotDao.class);
        var supply = mock(SupplyService.class);
        var lots = new StockLots(dao, mock(SupplyDao.class), supply);
        // 同仓同物料的历史普通库存、工具入库、易耗品调拨各一批。
        var tool = new Lot();
        tool.originKind = "toolin";
        tool.materialId = 90L;
        tool.warehouseId = 12L;
        var consume = new Lot();
        consume.originKind = "consumetransfer";
        var normal = new Lot();
        normal.originKind = "otherin";
        var warehouse = List.of(12L);
        var ids = List.of(88L);
        when(dao.snapshots(warehouse, null, false, true)).thenReturn(List.of(tool, consume, normal));
        when(dao.snapshots(null, ids, false, true)).thenReturn(List.of(tool));
        assertEquals(List.of(normal), lots.list(warehouse, false));
        assertEquals(List.of(tool), lots.dedicated(StockReportKind.tool, warehouse, null, false));
        assertEquals(List.of(consume), lots.dedicated(StockReportKind.consume, warehouse, null, false));
        assertNull(lots.get(88L));
        assertTrue(lots.dedicated(StockReportKind.consume, null, ids, false).isEmpty());
        // 通用领料和通知单的白名单不包含专用批次，库存引擎仍按同一批次锁核量。
        var mirror = new SupplyRecord();
        mirror.kind = "DedicatedLot";
        mirror.materialId = tool.materialId;
        mirror.warehouseId = tool.warehouseId;
        assertFalse(SupplyRecord.internalLot(mirror.kind));
        when(dao.lockMaterial(88L)).thenReturn(mirror);
        when(dao.snapshots(null, ids, false, false)).thenReturn(List.of(tool));
        when(supply.availableForStock(mirror, 3L)).thenReturn(BigDecimal.ONE);
        assertNull(lots.lock(88L, 3L));
        assertNull(lots.lock(88L, 3L, StockReportKind.consume));
        assertEquals(BigDecimal.ONE, lots.lock(88L, 3L, StockReportKind.tool).available);
        verify(supply).availableForStock(mirror, 3L);
        verify(dao, never()).trackSource(anyLong());
    }

    /** 按业务值匹配字典 -> 缺项禁止退回全量分类 -> 停用只回显历史。 */
    @Test
    void missingCategoriesFailClosed() {
        // 使用真实分类元数据构建条件，不发起 SQL。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "tool-category"), MaterialCategoryEntity.class);
        var dictionary = mock(DictService.class);
        var categories = mock(MaterialCategoryService.class);
        var option = new DictDataVO();
        option.setId(10L);
        when(dictionary.getDictData("material_kind", "工具")).thenReturn(option);
        var category = new MaterialCategoryEntity();
        category.setId(30L);
        when(categories.list(any(LambdaQueryWrapper.class))).thenReturn(List.of(category));
        // 易耗品字典未登记时不允许读工具分类。
        assertTrue(StockReportKind.consume.categoryIds(dictionary, categories, true).isEmpty());
        assertEquals(List.of(30L), StockReportKind.tool.categoryIds(dictionary, categories, true));
        option.setDisabledFlag(true);
        assertTrue(StockReportKind.tool.categoryIds(dictionary, categories, true).isEmpty());
        assertEquals(List.of(30L), StockReportKind.tool.categoryIds(dictionary, categories, false));
    }
}
