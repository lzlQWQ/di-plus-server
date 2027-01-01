package com.diluxue.diplus.boot.module.business.finance.tradefee.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.entity.TradeFeeEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.dao.DataAccessException;
import java.time.LocalDate;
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

    /** 仅返回传入范围内的有效占用行号，避免将其他部门发票或其他来源行带出。 */
    List<Long> claimedInvoiceLines(@Param("lineIds") List<Long> lineIds, @Param("exceptId") Long exceptId);

    /** 在库存原单已加锁时，检查该出库单任一行的占用，包括跨单合票的非首张单据。 */
    boolean hasInvoiceClaim(@Param("sourceId") Long sourceId);

    /** 已锁定入库时检查未作废的进口单占用，跨部门只返回布尔值。 */
    boolean hasImportClaim(@Param("sourceId") Long sourceId);

    /**
     * 本位币已持有行锁，核对所有未删除分行出口票，包括作废后仍要回查的票据。
     * @param currencyId 已锁定的币种主键，仅按实际档案归属判断
     * @param beginDate 新的生效下界，仅在收窄时传入
     * @param endDate 新的截止上界，仅在收窄时传入
     * @return 两个边界均空时检查任意引用，否则检查被排除的出库日期。只返回冲突标记
     * @throws DataAccessException 遇锁竞争立即失败，由调用方转换为并发冲突
     */
    boolean blocksCurrencyChange(@Param("currencyId") Long currencyId, @Param("beginDate") LocalDate beginDate,
                                 @Param("endDate") LocalDate endDate);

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
        // 冲销不能因操作人无权查看账目而跳过保护，历史首行关联继续兜底。
        if ("出口发票".equals(kind) && hasInvoiceClaim(sourceId)) return true;
        if ("进口费用".equals(kind) && hasImportClaim(sourceId)) return true;
        return exists(Wrappers.lambdaQuery(TradeFeeEntity.class).eq(TradeFeeEntity::getKind, kind)
                .eq(TradeFeeEntity::getSourceId, sourceId).isNotNull(TradeFeeEntity::getClaimKey));
    }
}
