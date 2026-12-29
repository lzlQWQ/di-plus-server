package com.diluxue.diplus.boot.module.business.cooperation.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostSourceBO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 外协单据持久层，业务服务按单头类别、建档部门及创建人校验范围。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface CooperationDocumentDao extends BaseMapper<CooperationDocument> {
    /**
     * 按已核验范围的单据主键取得事务锁，串行处理来源占用、释放与冲销。
     *
     * @param id 业务服务在授权范围内查得的单据主键
     * @return 锁定的单据主键，若单据已不存在则返回 null，调用方须终止本次操作
     */
    Long lock(@Param("id") Long id);

    /**
     * 原料行关联的有效采购占用，含草稿。展示前须另行校验关联采购范围。
     * @param ids 已授权的加工原料行主键，非空
     * @param except 修改或恢复采购时排除自身
     * @return 每张采购单的来源行及累计数量，失败时回滚
     */
    List<OrderLineEntity> processingPurchases(@Param("ids") Collection<Long> ids, @Param("except") Long except);

    /**
     * 按原采购行去重累计已转采购又从该批次领出的数量，只用于调整下限与采购可用量。
     * @param ids 已授权的加工用料行
     * @param except 当前编辑的采购单，不参与抵减
     * @return 原料行主键和同源重复占用，空集不抵减，异常由外层事务回滚
     */
    List<CooperationLine> processingOverlap(@Param("ids") Collection<Long> ids, @Param("except") Long except);

    /**
     * 入库批次原采购行对应的加工用料键，仅核验完整性，禁止返回前端。
     * @param ids 已校验仓库和物料的采购明细键
     * @return 有效采购中明确约束加工来源的采购行和用料键，失败回滚
     */
    List<OrderLineEntity> boundPurchases(@Param("ids") Collection<Long> ids);

    /**
     * 从已授权的库存批次沿调拨、拆卷、装框追到原加工入库，再递归查该加工单的有效领料。
     * @param ids 仅含已核验仓库和物料的内部批次，非空
     * @return 按 stockId、documentId 去重的起始批次和上游加工单，仅供内部防循环检查，失败时终止领料
     */
    List<CooperationLine> processingAncestors(@Param("ids") Collection<Long> ids);

    /**
     * 反审和作废校验有效采购。删除时同时保护作废单的历史来源。
     * @param id 原加工单主键
     * @param deleting 是否删除原单
     * @return 是否存在引用，查询失败中止操作
     */
    boolean processingReferenced(@Param("id") Long id, @Param("deleting") boolean deleting);

    /**
     * 读取曾经转采购的原料行，保护作废采购单的历史来源。
     * @param id 已授权并锁定的加工单主键
     * @return 未删除采购单关联的原料行，查询失败回滚加工单修改
     */
    List<CooperationLine> processingHistory(@Param("id") Long id);

    /** 制单锁内复核跨部门占用，删除制单时包含已作废的历史单。 */
    boolean inUseByMps(@Param("mpsId") Long mpsId, @Param("deleting") boolean deleting);

    /**
     * 生产单锁内检查整套外协占用，避免拆单后重复加工。
     * @param productionLineIds 本次拟拆分的已授权生产行
     * @return 跨部门是否仍有未绑定制单的有效产出行，查询失败终止拆单
     */
    boolean inUseWithoutMps(@Param("productionLineIds") Set<Long> productionLineIds);

    /**
     * 单头锁内查询曾产生库存流水的明细，仅返回需保留的批次和来源维度。
     *
     * @param id 已授权并锁定的外协单头主键
     * @return 曾过账明细，含已冲销的历史，查不到时为空列表，查询失败则回滚
     */
    List<CooperationLine> inventoryHistory(@Param("id") Long id);

    /** 原工单一旦产生领料库存流水，冲销和作废后仍须保留其工厂及用料行。 */
    boolean hasIssueHistory(@Param("id") Long id);

    /**
     * 生产单锁内检查是否仍有外协引用，仅返回跨部门占用标志，不返回关联单号。
     *
     * @param id 已授权并锁定的生产单
     * @param deleting 删除生产单时保留作废历史关系，反审、调整等仅检查有效占用
     * @return 有匹配关系则拒绝当前操作，查询失败向上抛出并回滚
     */
    boolean referencesProduction(@Param("id") Long id, @Param("deleting") boolean deleting);

    /**
     * 从加工单追溯核销实耗、入退库加工费和单头费用。按完整来源返回给核算服务逐笔鉴权，禁止直接对外输出。
     *
     * @param id 已核对生产订单、制单范围的制单主键
     * @return 每笔实际发生的依据，暂无外协时为空列表，查询异常中止核算
     */
    List<CostSourceBO> costSources(@Param("id") Long id);
}
