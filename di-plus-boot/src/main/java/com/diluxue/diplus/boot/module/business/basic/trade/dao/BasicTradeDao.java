package com.diluxue.diplus.boot.module.business.basic.trade.dao;

import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.entity.BasicTradeEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 港口与进出口费用锁定与引用检查。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface BasicTradeDao extends BaseMapper<BasicTradeEntity>, DataChangeLogSnapshotProvider {

    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.BASIC_TRADE_VALUE;
    }

    @Override
    default BasicTradeEntity snapshot(Long targetDataId) {
        // 通过实体读取，避免输出 VO 的当前查看权影响实际审计差异。
        return selectById(targetDataId);
    }

    /** 锁定当前可访问行并读取其版本。
     * @param id 当前记录主键
     * @return 命中值，未命中时为空
     */
    Integer lockVersion(@Param("id") Long id);


    /** 树形维护锁定直接子节点，防止并发移动使层级断开。 */
    boolean hasChildren(@Param("id") Long id);

    /** 财务单据占用不返回跨范围单号，只判断有无有效引用。 */
    boolean referenced(@Param("id") Long id);
}
