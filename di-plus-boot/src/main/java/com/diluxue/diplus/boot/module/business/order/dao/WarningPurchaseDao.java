package com.diluxue.diplus.boot.module.business.order.dao;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 采购单与安全库存转单行的关联。仅在采购事务内写入，单据删除后仍保留转单历史。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface WarningPurchaseDao {
    /** 采购行的可见范围与待入库量计算依据。隐藏行只用作拒绝不完整的测算。 */
    record Purchase(Long id, Long lineId, String orderNo, String status, BigDecimal quantity,
                    Long safetyLineId, boolean visible, boolean ambiguous) {}

    /**
     * 按仓库和物料选择草稿、在途和历史转单。执行流程：独立核对采购范围 -> 标记缺失权限的行。
     *
     * @param kind 采购类别
     * @param warehouseId 仓库主键
     * @param itemId 物料主键
     * @param unit 统计单位
     * @param safetyLineId 当前生效规则行
     * @param dataScope 当前用户采购范围
     * @return 当前来源需要的采购行及范围判定
     */
    List<Purchase> purchases(@Param("kind") String kind, @Param("warehouseId") Long warehouseId,
                             @Param("itemId") Long itemId, @Param("unit") String unit,
                             @Param("safetyLineId") Long safetyLineId, @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 用于已核权的采购详情与保存，判断是否存在预警来源。
     * @param id 已授权采购单
     * @return 绑定的安全库存明细主键，普通采购为空
     */
    List<Long> sources(@Param("id") Long id);

    /**
     * 在同一事务内复核实际写入的行和仓库后建立不可改写的关联。
     * @param id 新建采购单主键
     * @param safetyLineId 原安全库存明细
     * @param warehouseId 仓库主键
     * @param warehouseName 仓库完整名称
     * @param itemId 物料主键
     * @param unit 采购与安全库存共用的单位
     * @param colorCode 物料规格条码对应的原色号，没有条码映射时为空
     * @param quantity 锁内重算的采购数量
     * @param userId 本次转单人
     * @return 应为一条，否则整体回滚
     */
    int bind(@Param("id") Long id, @Param("safetyLineId") Long safetyLineId, @Param("warehouseId") Long warehouseId,
             @Param("warehouseName") String warehouseName, @Param("itemId") Long itemId, @Param("unit") String unit,
             @Param("colorCode") String colorCode, @Param("quantity") BigDecimal quantity, @Param("userId") Long userId);
}
