package com.diluxue.diplus.boot.module.business.basic.currency.dao;

import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 币种档案锁定与引用检查。
 * @author Codex
 * @since 2026/12/23
 */
@Mapper
public interface BasicCurrencyDao extends BaseMapper<BasicCurrencyEntity>, DataChangeLogSnapshotProvider {

    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.BASIC_CURRENCY_VALUE;
    }

    @Override
    default BasicCurrencyEntity snapshot(Long targetDataId) {
        // 通过实体读取，避免输出 VO 的当前查看权影响实际审计差异。
        return selectById(targetDataId);
    }


    /** 锁定当前可访问行并读取其版本。
     * @param id 当前记录主键
     * @return 命中值，未命中时为空
     */
    Integer lockVersion(@Param("id") Long id);
    /** 锁定同编码相交的闭区间及空隙。 */
    boolean overlaps(@Param("row") BasicCurrencyEntity row);

    /** 不同编码不能同时作为本位币。 */
    boolean otherBase(@Param("row") BasicCurrencyEntity row);

    /** 历史期间也要保护，不限于当天选项。 */
    boolean referenced(@Param("id") Long id);

    /** 在档案行锁内核对未删除单据引用，含草稿和已结束单据。 */
    boolean usedByOrder(@Param("id") Long id);
}
