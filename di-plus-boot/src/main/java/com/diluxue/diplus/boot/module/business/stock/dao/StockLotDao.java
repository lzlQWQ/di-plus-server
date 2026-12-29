package com.diluxue.diplus.boot.module.business.stock.dao;

import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 跨库存来源的批次投影。按入库来源选择互斥锁，按流水和所有部门的预占汇总数量。
 * 结果仅供库存服务内部使用，返回业务界面前必须复核仓库、来源与字段权限。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface StockLotDao {
    /**
     * 按台账同一占用口径计算未落到实存批次的在途预留。
     * @param ids 来源、仓库及进度范围都已复核的采购明细
     * @return 每个采购行尚不能作为补货的在途数量
     */
    List<SupplyRecord> pendingTransit(@Param("ids") Collection<Long> ids);

    /**
     * 锁定与生产领料、外协领料共用的入库批次。
     * @param id 批次主键
     * @return 有效物料批次，不存在时为空
     */
    SupplyRecord lockMaterial(@Param("id") Long id);

    /**
     * 从已锁定的内部批次回溯不可改写的出库行，单独取得跟单来源，不改变采购池归属。
     * @param id 内部批次主键
     * @return 原入库、期初或已释放批次的跟单维度，链条失效时为空
     */
    SupplyRecord trackSource(@Param("id") Long id);

    /**
     * 批量追溯经调拨、拆卷和装框形成的加工采购库存，不向目标批次复制采购占用。
     * @param ids 已按授权仓库及物料筛选的库存批次，非空
     * @return 当前批次及原始采购明细键，仅用于内部核对，查询失败时终止配库
     */
    List<SupplyRecord> processingPurchases(@Param("ids") Collection<Long> ids);

    /**
     * 锁定与成品退货共用的外协入库单。
     * @param id 外协入库行主键
     * @return 已过账的入库单主键，不存在时为空
     */
    Long lockCooperation(@Param("id") Long id);

    /**
     * 锁定独立入库或调拨生成成品批次的原始单头。
     * @param id 库存入库行主键
     * @return 已过账的入库单主键，不存在时为空
     */
    Long lockStock(@Param("id") Long id);

    /**
     * 先按仓库或主键限定来源，再批量聚合余额和预占。锁后重算复用供货服务，不重复加载预占。
     * @param warehouses 仓库集合，空引用表示不按仓库筛选
     * @param ids 指定的批次主键，空引用表示不限
     * @param history 是否包含已有历史流水的已冲销批次
     * @param pending 是否同时计算批次可用量
     * @return 各批次当前余额和来源，不存在时返回空集合
     */
    List<Lot> snapshots(@Param("warehouses") Collection<Long> warehouses, @Param("ids") Collection<Long> ids,
                        @Param("history") boolean history, @Param("pending") boolean pending);
}
