package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.boot.module.business.stock.dao.StockLotDao;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 供库存单、批次选项和报表共用的实存及预占口径。
 * 本服务不对外暴露。调用方校验仓库、来源和字段权限，预占计算则必须覆盖其他部门的有效占用。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
public class StockLots {
    private final StockLotDao lots;
    private final SupplyDao supplyDao;
    private final SupplyService supply;

    /** 入库时形成的批次维度和当前账面，仅供业务层内部复核。 */
    public static class Lot {
        /** 入库批次主键。 */
        public Long id;
        /** 实际存放仓库，调拨取目标仓。 */
        public Long warehouseId;
        /** 实际存放货位。 */
        public Long binId;
        /** 面辅料主键，与款号二选一。 */
        public Long materialId;
        /** 成品款号主键。 */
        public Long styleId;
        /** 成品规格。历史未分账批次为空。 */
        public Long skuId;
        /** 制单配码行，仅由自制、外协、调拨原批继承。 */
        public Long mpsLineId;
        /** 批号，卷匹为卷号。 */
        public String batch;
        /** 订单 PO。 */
        public String po;
        /** 颜色。 */
        public String color;
        /** 尺码。 */
        public String size;
        /** 物料规格。 */
        public String spec;
        /** 库存单位。 */
        public String unit;
        /** 实际过账净余额。 */
        public BigDecimal balance;
        /** 扣除有效预占的可用量。 */
        public BigDecimal available;
        /** 盘点版本为本批次不可变的非零流水条数，冲销也递增，无流水时为零。 */
        public Long eventMark;
        /** 物料入库 material、外协成品 cooperation、库存业务 stock。 */
        public String origin;
        /** 原单据主键，物料入库取批次记录主键。 */
        public Long originId;
        /** 原单据类别，用于来源鉴权。 */
        public String originKind;
        /** 退厂核验时才按当前授权从原加工单装填，不取客户端值。 */
        Long factoryId;
    }

    /**
     * 读取单一有效批次，报表及批量回显应通过集合方法读取。
     * @param id 批次主键
     * @return 有效批次，缺失或冲销时为空
     */
    public Lot get(Long id) {
        // 严禁空主键退化为查询所有批次。
        return id == null ? null : unique(byIds(List.of(id), false));
    }

    /**
     * 按来源加锁 -> 重读实存 -> 扣除其他单的预占。调用方须在同一读已提交事务内依次锁批次和记账。
     * @param id 批次主键
     * @param exceptDocument 编辑或过账的库存单主键，仅排除此单的库存预占
     * @return 已锁定的有效批次，来源失效或冲突时为空
     */
    public Lot lock(Long id, Long exceptDocument) {
        // 先沿用原领料和退货流程的锁，锁后刷新快照，避免复用选项阶段读到的旧余额。
        if (id == null) return null;
        var material = lots.lockMaterial(id);
        // 成品的来源单头与退货或入库冲销共用同一把锁。
        Long receipt = null;
        if (material == null) {
            receipt = lots.lockCooperation(id);
            if (receipt == null) receipt = lots.lockStock(id);
            if (receipt == null) return null;
        }
        // 物料必须同时满足来源状态和供货批次状态，禁止将已冲销的记录再次领用。
        var lot = unique(lots.snapshots(null, List.of(id), false, false));
        if (lot == null) return null;
        if (material != null) {
            // 采购批次还需按同一采购行的先后顺序扣在途预留。
            if (!material.materialId.equals(lot.materialId) || !material.warehouseId.equals(lot.warehouseId)) return null;
            lot.available = supply.availableForStock(material, exceptDocument);
        } else {
            // 退货预占与库存单预占分属不同单据，排除当前库存单不得同时排除退货。
            if (lot.styleId == null || !receipt.equals(lot.originId)) return null;
            lot.available = lot.balance.subtract(supplyDao.stockPending(id, exceptDocument))
                    .subtract(supplyDao.finishedReturnPending(id, null)).max(BigDecimal.ZERO);
        }
        return lot;
    }

    /**
     * 读取仓库范围内的全部批次，空授权范围不访问数据库。
     * @param warehouses 已授权仓库，空引用表示全部，空集合表示无权
     * @param history 是否包含有实物流转的已冲销批次
     * @return 批次余额和可用量，无批次时为空集合
     */
    public List<Lot> list(Collection<Long> warehouses, boolean history) {
        // 必须区分全仓和无授权仓库。
        if (warehouses != null && warehouses.isEmpty()) return List.of();
        return lots.snapshots(warehouses, null, history, true);
    }

    /**
     * 按明细中引用的批次主键一次读取，调用方按原始单据复核来源权限。
     * @param ids 批次主键集合
     * @param history 是否包含有实物流转的已冲销批次
     * @return 命中的批次集合，缺失的批次不返回
     */
    public List<Lot> byIds(Collection<Long> ids, boolean history) {
        // 空明细不能退化为全仓查询。
        if (ids == null || ids.isEmpty()) return List.of();
        return lots.snapshots(null, ids, history, true);
    }

    /** 不同来源必须共用全局唯一主键，若历史数据冲突则拒绝选用。 */
    private Lot unique(List<Lot> candidates) {
        return candidates.size() == 1 ? candidates.getFirst() : null;
    }
}
