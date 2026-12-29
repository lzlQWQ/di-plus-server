package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.order.domain.entity.DemandShares;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanLineVO;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.supply.service.SupplyKind.*;
import static org.junit.jupiter.api.Assertions.*;

/** 按真实来源、有效单据及精确小数回归收货与退货占量。 */
class InboundSourcesTest {
    /** 构造指定类型与数量 -> 作为同一来源的占用记录。 */
    private SupplyRecord claim(SupplyKind kind, long id, String mode, String qty) {
        var row = new SupplyRecord();
        row.id = id;
        row.kind = kind.name();
        row.inboundMode = mode;
        row.status = "DRAFT";
        row.quantity = new BigDecimal(qty);
        return row;
    }

    /** 计算未检与已检 -> 排除本行与冲销行 -> 边界外的最小小数也必须拒绝。 */
    @Test
    void untestedCompetesWithAllInspections() {
        var receipt = claim(Receipt, 1, null, "10");
        var draft = claim(Inbound, 2, "UNTESTED", "5");
        var inspection = claim(AccessoryQuality, 3, null, "4");
        var reversed = claim(FabricQuality, 4, null, "10");
        reversed.status = "REVERSED";
        var claims = List.of(inspection, reversed, draft, claim(Quality, 5, null, "1"));
        assertEquals(List.of("Receipt"), SupplyService.inboundSources(draft));
        SupplyService.checkSourceQuantity(Inbound, draft, receipt, claims);
        inspection.quantity = new BigDecimal("4.0000000001");
        assertThrows(BusinessException.class, () -> SupplyService.checkSourceQuantity(Inbound, draft, receipt, claims));
        assertThrows(BusinessException.class, () -> SupplyService.checkSourceQuantity(AccessoryQuality, inspection, receipt, claims));
    }

    /** 分离合格量 -> 不良退货与特采争用 -> 冲销后恢复。 */
    @Test
    void deviationConsumesRejectedOnly() {
        var quality = claim(FabricQuality, 1, null, "100");
        quality.rejected = new BigDecimal("20");
        var approved = claim(Inbound, 2, null, "80");
        var deviation = claim(Inbound, 3, "DEVIATION", "5");
        var reject = claim(Reject, 4, null, "15");
        var claims = List.of(approved, deviation, reject);
        SupplyService.checkSourceQuantity(Inbound, approved, quality, claims);
        SupplyService.checkSourceQuantity(Inbound, deviation, quality, claims);
        reject.quantity = new BigDecimal("16");
        assertThrows(BusinessException.class, () -> SupplyService.checkSourceQuantity(Reject, reject, quality, claims));
        assertThrows(BusinessException.class, () -> SupplyService.checkSourceQuantity(Inbound, deviation, quality, claims));
        deviation.status = "REVERSED";
        SupplyService.checkSourceQuantity(Reject, reject, quality, claims);
    }

    /** 核对退货红单来源 -> 已回引余额耗尽后拒绝重复申请。 */
    @Test
    void reentryIsBoundToReturnedQuantity() {
        var returned = claim(Return, 1, null, "30");
        var row = claim(Inbound, 2, "REENTRY", "3");
        var claims = List.of(claim(Inbound, 3, "REENTRY", "27"));
        assertEquals(List.of("Return"), SupplyService.inboundSources(row));
        SupplyService.checkSourceQuantity(Inbound, row, returned, claims);
        row.quantity = new BigDecimal("4");
        assertThrows(BusinessException.class, () -> SupplyService.checkSourceQuantity(Inbound, row, returned, claims));
        row.inboundMode = "OTHER";
        assertThrows(BusinessException.class, () -> SupplyService.inboundSources(row));
    }

    /** 整框入库和散件入库共用合格量，不能从不同页面重复申请。 */
    @Test
    void frameAndRegularConsumeOneBalance() {
        var quality = claim(AccessoryQuality, 1, null, "100");
        var frame = claim(Inbound, 2, "FRAME", "100");
        var loose = claim(Inbound, 3, null, "0.001");
        assertEquals(List.of("AccessoryQuality"), SupplyService.inboundSources(frame));
        SupplyService.checkSourceQuantity(Inbound, frame, quality, List.of(frame));
        var claims = List.of(frame, loose);
        assertThrows(BusinessException.class, () -> SupplyService.checkSourceQuantity(Inbound, frame, quality, claims));
        assertThrows(BusinessException.class, () -> SupplyService.checkSourceQuantity(Inbound, loose, quality, claims));
        loose.status = "VOID";
        SupplyService.checkSourceQuantity(Inbound, frame, quality, claims);
    }

    /** 短码须已审入库全检 -> 阻止仅凭抽检、前检和已有盘点的复检生成盘点单。 */
    @Test
    void countRequiresApprovedInboundFullCheck() {
        var quality = claim(FabricQuality, 1, null, "21.25");
        quality.inspectionType = "FULL";
        quality.sourceType = "INBOUND";
        assertThrows(BusinessException.class, () -> SupplyService.requireCountSource(quality));
        quality.status = "APPROVED";
        SupplyService.requireCountSource(quality);
        quality.inspectionType = "SAMPLE";
        assertThrows(BusinessException.class, () -> SupplyService.requireCountSource(quality));
        quality.inspectionType = "FULL";
        quality.sourceType = "RECEIPT";
        assertThrows(BusinessException.class, () -> SupplyService.requireCountSource(quality));
        quality.sourceType = "INBOUND";
        quality.inspectionCountId = 10001L;
        assertThrows(BusinessException.class, () -> SupplyService.requireCountSource(quality));
    }

    /** 解析实际映射 -> 占用绑定版本、精确查码 -> 释放同一张收货的原条码。 */
    @Test
    void receiptRegistryChecksVersionAndOriginalCode() throws IOException {
        var config = new Configuration();
        for (var path : List.of("mapper/business/notice/NoticeClaimDao.xml", "mapper/business/supply/SupplyDao.xml")) {
            try (var input = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(input, config, path, config.getSqlFragments()).parse();
            }
        }
        var prefix = SupplyDao.class.getName() + ".";
        var row = claim(Receipt, 1, null, "12.5");
        row.materialBarcode = "000178";
        String bind = config.getMappedStatement(prefix + "bindReceiptBarcode").getBoundSql(Map.of("row", row)).getSql();
        assertTrue(bind.contains("kind='Receipt' AND deleted=0 AND status IN ('DRAFT','APPROVED')"));
        assertTrue(bind.contains("version=? AND material_barcode=?"));
        var args = Map.of("id", row.id, "barcode", row.materialBarcode);
        var lookup = config.getMappedStatement(prefix + "receiptForBarcode").getBoundSql(args);
        assertTrue(lookup.getSql().contains("FROM supply_receipt_barcode WHERE barcode=?"));
        assertEquals("barcode", lookup.getParameterMappings().getFirst().getProperty());
        assertTrue(config.getMappedStatement(prefix + "releaseReceiptBarcode").getBoundSql(args).getSql()
                .contains("WHERE id=? AND barcode=?"));
    }

    /** 真实有份额的送货合并 -> 撤权、错料、错单位及零份额不得挪入其他订单赠量。 */
    @Test
    void approvedGiftsStayOnTheAllocatedOrderLineAndUnit() {
        // 采购按同一用料分摊到两行，后者没有实际采购份额。
        var purchase = new OrderLineEntity();
        purchase.setOrderId(11L);
        purchase.setSourceOrderId(1L);
        purchase.setSourceBomId(2L);
        purchase.setItemId(3L);
        purchase.setUnitName("米");
        purchase.setSourceLineIds(List.of("4", "5"));
        purchase.setDemandShares(new DemandShares(Map.of("4", "0.002", "5", "0")));
        // 模拟按采购、生产单及送货记录范围裁剪后的可见明细。
        var demand = new MaterialPlanLineVO();
        demand.setSourceOrderId(1L);
        demand.setSourceBomId(2L);
        demand.setItemId(3L);
        demand.setUnitName("米");
        demand.setSourceLineIds(List.of("4"));
        demand.setDeliveryGiftQty(BigDecimal.ZERO);
        // 十位小数逐批精确累加，第二行、错单位或失去采购权限都不能继续累计。
        var delivery = new SupplyRecord();
        delivery.purchaseOrderId = 11L;
        delivery.materialId = 3L;
        delivery.unit = "米";
        delivery.giftQuantity = new BigDecimal("0.0000000001");
        SupplyService.addDeliveryGift(demand, delivery, purchase);
        SupplyService.addDeliveryGift(demand, delivery, purchase);
        SupplyService.addDeliveryGift(demand, delivery, null);
        delivery.unit = "码";
        SupplyService.addDeliveryGift(demand, delivery, purchase);
        delivery.unit = "米";
        delivery.materialId = 7L;
        SupplyService.addDeliveryGift(demand, delivery, purchase);
        delivery.materialId = 3L;
        demand.setSourceLineIds(List.of("5"));
        SupplyService.addDeliveryGift(demand, delivery, purchase);
        assertEquals(new BigDecimal("0.0000000002"), demand.getDeliveryGiftQty());
    }

    /** 一张采购行有多个配码 -> 只允许原用料且分摊为正的配码。 */
    @Test
    void bomUsesActualAllocatedLine() {
        var line = new OrderLineEntity();
        line.setSourceOrderId(1L);
        line.setSourceBomId(2L);
        line.setItemId(3L);
        line.setSourceLineIds(List.of("4", "5"));
        line.setDemandShares(new DemandShares(Map.of("4", "0.002", "5", "0")));
        var demand = new MaterialPlanLineVO();
        demand.setSourceOrderId(1L);
        demand.setSourceBomId(2L);
        demand.setItemId(3L);
        demand.setSourceLineIds(List.of("4"));
        assertTrue(SupplyService.purchaseDemandMatches(line, demand));
        demand.setSourceLineIds(List.of("5"));
        assertFalse(SupplyService.purchaseDemandMatches(line, demand));
        demand.setSourceLineIds(List.of("4"));
        demand.setSourceBomId(9L);
        assertFalse(SupplyService.purchaseDemandMatches(line, demand));
    }
}
