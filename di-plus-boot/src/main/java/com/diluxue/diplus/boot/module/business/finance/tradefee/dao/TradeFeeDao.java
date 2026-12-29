package com.diluxue.diplus.boot.module.business.finance.tradefee.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.entity.TradeFeeEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 来源单持锁检查所有部门的占用，不向调用方暴露财务信息。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface TradeFeeDao extends BaseMapper<TradeFeeEntity> {
    /** 按已保存的发票和原出库单完整认领货品行，由库存行主键约束跨单冲突。 */
    int reserveInvoiceLines(@Param("id") Long id, @Param("lineIds") List<Long> lineIds);

    /** 按主键顺序锁定本票当前占用，更新前后不能丢失、增加或替换来源。 */
    List<Long> lockInvoiceLines(@Param("id") Long id);

    /** 只清除已作废的本票占用，历史行号仍由发票留存。 */
    int releaseInvoiceLines(@Param("id") Long id);

    /**
     * 核对来源类型与主键 -> 判断是否仍有活跃占用。
     * @param kind 来源对应的财务类别
     * @param sourceId 已加锁原单主键
     * @return 有未作废关联时返回真，查询失败由外层回滚
     */
    default boolean occupied(String kind, Long sourceId) {
        // 冲销不能因操作人无权查看账目而跳过保护。
        return exists(Wrappers.lambdaQuery(TradeFeeEntity.class).eq(TradeFeeEntity::getKind, kind)
                .eq(TradeFeeEntity::getSourceId, sourceId).isNotNull(TradeFeeEntity::getClaimKey));
    }
}
