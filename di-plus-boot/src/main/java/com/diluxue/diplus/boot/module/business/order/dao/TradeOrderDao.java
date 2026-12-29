package com.diluxue.diplus.boot.module.business.order.dao;

import java.util.Set;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 面料采购单数据访问。 */
@Mapper
public interface TradeOrderDao extends BaseMapper<TradeOrderEntity> {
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

    /** 来源鉴权后对指定档案做当前读，防止并发删除造成悬空引用。 */
    Long lockArchive(@Param("field") String field, @Param("id") Long id);

    /** 仅用于权限校验后的当前读。 */
    List<Long> lockItems(@Param("ids") Set<Long> ids, @Param("product") boolean product);
}
