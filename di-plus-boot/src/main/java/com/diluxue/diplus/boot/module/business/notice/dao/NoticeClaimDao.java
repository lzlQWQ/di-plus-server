package com.diluxue.diplus.boot.module.business.notice.dao;

import java.math.BigDecimal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 领料通知跨部门占量及转出关系。仅在调用方已校验来源和操作范围后进行完整性判断。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface NoticeClaimDao {
    /**
     * 汇总尚未转出的生产通知，同一个生产需求的多个制单共享上限。
     * @param order 已授权并锁定的生产订单
     * @param bom 订单用料行
     * @param style 对应的款色码行
     * @return 本需求的通知占量，无占量返回零，查询失败时阻断领料
     */
    BigDecimal planned(@Param("source") Long order, @Param("bom") Long bom, @Param("style") Long style);

    /**
     * 判断当前单据是否由通知转出，防止通过修改草稿或删除单据拆掉批次映射。
     * @param kind 服务端指定的领料类别
     * @param id 已授权并锁定的领料单
     * @return 存在转出关联时为真，查询异常时终止修改，不对外披露来源信息
     */
    boolean transferred(@Param("kind") String kind, @Param("id") Long id);
}
