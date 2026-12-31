package com.diluxue.diplus.boot.module.business.order.dao;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 面料采购单数据访问。 */
@Mapper
public interface TradeOrderDao extends BaseMapper<TradeOrderEntity> {
    /**
     * 持有订单写锁后按真实订单行查询跨部门物测占用，不能按当前人的报告范围漏掉其他部门。
     * @param orderId 已检查操作权限并加锁的真实订单
     * @param sourceType 由实际订单类别确定的物测来源类型
     * @return 任一行有未作废的送检记录时为真
     */
    boolean hasPhysical(@Param("orderId") Long orderId, @Param("sourceType") String sourceType);

    /**
     * 采购结案保留已审核的物测结果，阻止仍待办理的采购直转任务失去有效来源。
     * @param orderId 已持当前版本写锁的采购单
     * @param sourceType 真实采购类别对应的物测来源类型
     * @return 存在未作废且未完成审核的物测记录时为真
     */
    boolean hasUnfinishedPhysical(@Param("orderId") Long orderId, @Param("sourceType") String sourceType);

    /**
     * 行结案只检查本次选定的真实采购行，允许同单其他行继续办理物测。
     * @param lineIds 已通过范围、仓库及父单写锁核验的采购行
     * @return 存在待处理的直接送检记录时为真
     */
    boolean hasUnfinishedPhysicalLines(@Param("lineIds") Set<Long> lineIds);

    /** 原采购单已授权并加锁，检查指定行或全单是否存在尚未撤销的采购行结案。 */
    boolean hasLineClosure(@Param("orderId") Long orderId, @Param("lineId") Long lineId);

    /**
     * 已复核生产单范围并持锁时，检查仍有效的加工产出引用，不返回加工单信息。
     * @param orderId 当前生产订单主键
     * @param bomIds 真实适用的冻结用料主键，整张计划撤审时传空指针
     * @return 存在有效引用时返回 1，否则为空
     */
    Integer materialProcessingClaim(@Param("orderId") Long orderId, @Param("bomIds") Set<Long> bomIds);

    /**
     * 从已授权且已锁定的本次收发单反查整件生产订单，忽略无归属和拆分子件。
     * @param kind 经业务服务固定的触发单类别
     * @param channel 成品收发的结案计算类型
     * @param documentId 已校验状态、记录范围及仓库的来源单
     * @return 需要再次按生产订单操作范围锁定的主键，无匹配时为空集
     */
    Set<Long> stockCloseSources(@Param("kind") String kind, @Param("channel") String channel,
                                @Param("documentId") Long documentId);

    /**
     * 仅供已授权并持锁的生产单使用，根据实际过账流水计算是否达到结案比例。
     * @param channel 自制入库、整件外协入库或销售出库
     * @param ids 通过范围校验的生产订单主键
     * @return 生产单主键和净收发数量，不返回其他部门的明细，空集视为零
     */
    List<OrderLineEntity> stockCloseAmounts(
            @Param("channel") String channel, @Param("ids") Set<Long> ids);

    /** 在已获生产订单操作权限后核实销售来源，禁止恢复已释放的转产占用。 */
    boolean hasSalesOrigin(@Param("id") Long id);

    /**
     * 查询已授权生产订单的样单关联，已释放关系也用于阻止直接恢复。
     * @param id 生产订单主键
     * @return 未绑定返回空，仅在域内使用
     */
    Long sampleOrigin(@Param("id") Long id);

    /**
     * 在已审样单行锁内绑定刚创建的生产草稿，唯一索引冲突由事务整体回滚。
     * @param productionId 新生产订单主键
     * @param sampleId 样品订单主键
     * @param version 已核实的样品版本
     * @param user 当前经办人
     * @param time 转单时间
     * @return 必须写入一条
     */
    int claimSample(@Param("productionId") Long productionId, @Param("sampleId") Long sampleId,
                    @Param("version") Integer version, @Param("user") Long user, @Param("time") LocalDateTime time);

    /**
     * 仅释放刚删除或作废的生产订单，保留审计关系。
     * @param productionId 生产订单主键
     * @param user 当前经办人
     * @param time 释放时间
     * @return 关联存在时必须更新一条
     */
    int releaseSample(@Param("productionId") Long productionId, @Param("user") Long user, @Param("time") LocalDateTime time);

    /** 来源鉴权后对指定档案做当前读，防止并发删除造成悬空引用。 */
    Long lockArchive(@Param("field") String field, @Param("id") Long id);

    /**
     * 按主键顺序共享锁定有效来源，款号使用实际执行人的操作范围。
     * @param ids 已通过业务字段与来源授权的档案主键
     * @param product 是否锁定成品款号，否时使用原物料档案
     * @param itemScope 仅款号需提供的服务端操作范围，不接受只读关联授权
     * @return 当前仍获授权且有效的主键，调用方须在数量不符时拒绝整批
     */
    List<Long> lockItems(@Param("ids") Set<Long> ids, @Param("product") boolean product,
                         @Param("itemScope") ResolvedDataScope itemScope);

    /**
     * 检查是否存在未删除的生产订单引用指定生产周期，覆盖已完工历史单据且不受数据范围限制。
     * 须在生产周期删除或不兼容变更已持有来源行锁的事务内调用，执行当前读并忽略查询缓存；
     * 仅按真实周期主键匹配，不按名称匹配，数据库异常直接向上抛出。
     *
     * @param periodId 生产周期主键
     * @return 存在未删除生产订单绑定时返回 {@code true}，否则返回 {@code false}
     */
    boolean referencesPeriod(@Param("periodId") Long periodId);
}
