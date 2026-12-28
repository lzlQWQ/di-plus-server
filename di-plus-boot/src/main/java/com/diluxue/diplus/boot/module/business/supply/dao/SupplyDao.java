package com.diluxue.diplus.boot.module.business.supply.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 行锁和只供服务内部使用的跨部门占用合计。 */
@Mapper
public interface SupplyDao extends BaseMapper<SupplyRecord> {
    Long lock(@Param("id") Long id);
    Long lockLine(@Param("id") Long id, @Param("factory") Long factory);
    Long lockOrder(@Param("id") Long id);
    /** 批量计算生产行的自制入库及外协净入库占用，校验时排除本单。 */
    List<SupplyRecord> finishedUsedBatch(@Param("productionLineIds") Collection<Long> productionLineIds,
                                          @Param("exceptStockId") Long exceptStockId,
                                          @Param("exceptCoopId") Long exceptCoopId);

    /** 在已锁定的直接来源中，按外协加工或外协入库行追溯生产行，不向客户端输出。 */
    List<SupplyRecord> receiptSources(@Param("source") Long source, @Param("returning") boolean returning);

    Long lockStyle(@Param("id") Long id);
    BigDecimal balance(@Param("id") Long id);
    /**
     * 按已核验批次汇总跨部门领料预占，已过账部分已计入余额。
     * @param lot 物料批次
     * @param except 外协整单重算时排除的原单，其他入口传空
     * @return 草稿与已审核未过账占用，没有时为零
     */
    BigDecimal cooperationPending(@Param("lot") Long lot, @Param("except") Long except);

    /**
     * 冲销前检查批次是否仍被有效外协领料行引用。
     * @param lot 已锁定的物料批次
     * @return 包含已过账的任何有效占用都阻止冲销
     */
    boolean cooperationUsed(@Param("lot") Long lot);

    /**
     * 按已核验的物料或成品批次汇总库存单据的负向预占。
     * @param lot 来源批次主键
     * @param except 重算中的库存单头主键，其他入口传空
     * @return 未过账的出库量、调减量和盘亏量之和，无占用返回零
     */
    BigDecimal stockPending(@Param("lot") Long lot, @Param("except") Long except);

    /**
     * 核验批次是否仍有库存业务引用，包括不扣减实存的盘点和调增。
     * @param lot 已锁定的来源批次主键
     * @return 存在未作废、未删除的引用时返回真
     */
    boolean stockUsed(@Param("lot") Long lot);

    /**
     * 汇总外购及外协成品入库行对应的退货预占，已过账退货已计入实存。
     * @param lot 成品入库行主键
     * @param except 当前退货单主键，其他入口传空
     * @return 未过账的退货数量，无预占时返回零
     */
    BigDecimal finishedReturnPending(@Param("lot") Long lot, @Param("except") Long except);

    /**
     * 读取已验证物料的计量基准，只用于批次建账和单位匹配。
     * @param material 物料档案主键
     * @return 有效采购单位名称，档案或单位不存在时为空
     */
    String cooperationUnit(@Param("material") Long material);

    /**
     * 在外协入库行锁内查找本次过账形成的唯一有效库存批次。
     * @param line 外协入库行主键
     * @return 批次或空，若存在多个则由映射器拒绝
     */
    SupplyRecord lockProcessedLot(@Param("line") Long line);
    List<SupplyRecord> children(@Param("id") Long id);
    List<SupplyRecord> reservations(@Param("purchase") Long purchase);
    /**
     * 同一快照读取采购行的在途池、已入库批次实存和外部预占，防止过账中读到两份不同的占用状态。
     * @param purchase 采购明细主键
     * @param cooperationDoc 重算的外协单头，其他入口为空
     * @param stockDoc 重算的库存单头，其他入口为空
     * @return 供服务内部计算的有效记录，空结果无可用库存，查询失败则回滚
     */
    List<SupplyRecord> purchasePool(@Param("purchase") Long purchase, @Param("cooperationDoc") Long cooperationDoc,
                                    @Param("stockDoc") Long stockDoc);
    List<SupplyRecord> offsets(@Param("ids") java.util.Set<Long> ids, @Param("lock") boolean lock);
    List<SupplyRecord> references(@Param("type") String type, @Param("parent") Long parent,
                                  @Param("id") Long id, @Param("search") String search);
    boolean usedOrder(@Param("id") Long id);
    boolean usedRecord(@Param("id") Long id);
    int event(@Param("id") Long id, @Param("row") SupplyRecord row, @Param("action") String action,
              @Param("delta") BigDecimal delta, @Param("user") Long user, @Param("time") java.time.LocalDateTime time);
    List<java.util.Map<String,Object>> history(@Param("id") Long id, @Param("lot") boolean lot);
}
