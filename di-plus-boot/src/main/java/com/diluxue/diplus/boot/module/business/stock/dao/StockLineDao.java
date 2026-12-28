package com.diluxue.diplus.boot.module.business.stock.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 库存明细持久层，业务服务按单头类别、建档部门及创建人校验范围。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface StockLineDao extends BaseMapper<StockLine> {
    /**
     * 全历史检查卷匹条码，删除或作废后仍不可复用。
     * 执行流程：排除本行 -> 在全局唯一索引中核对条码占用。查询失败时向上抛出并回滚。
     *
     * @param id 本次编辑的明细主键
     * @param barcode 已去除前后空格的卷匹码
     * @return 其他行占用该条码时为真
     */
    boolean hasBarcode(@Param("id") Long id, @Param("barcode") String barcode);

    /**
     * 批次的下游单据逐行检查，不允许不同单据互相抵消后冲销上游入库。
     * 执行流程：按批次过滤 -> 排除原始入库 -> 按下游行汇总净变动。查询失败时向上抛出并回滚。
     *
     * @param lot 已锁定的目标批次
     * @return 存在未撤回的下游变动时为真
     */
    boolean hasMovement(@Param("lot") Long lot);

    /**
     * 防止冲销重录时篡改历史出入库行及批次身份。
     * 执行流程：按明细主键定位 -> 查询该行关联的库存事件。查询失败时向上抛出并回滚。
     *
     * @param line 当前单据中待核对的明细主键
     * @return 存在历史流水时为真，包括随后已冲销的明细
     */
    boolean hasLineHistory(@Param("line") Long line);

    /**
     * 有流水的单据保留历史，包含已被逻辑删除的行。
     * 执行流程：锁定单据后按行关联流水 -> 判断是否存在历史记录。查询失败时向上抛出并回滚。
     *
     * @param document 已校验范围的库存单据
     * @return 单据曾记入库存流水时为真
     */
    boolean hasHistory(@Param("document") Long document);
}
