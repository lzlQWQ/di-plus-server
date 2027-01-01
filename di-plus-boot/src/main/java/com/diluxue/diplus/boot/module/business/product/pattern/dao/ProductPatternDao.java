package com.diluxue.diplus.boot.module.business.product.pattern.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternRatioEntity;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternEntity;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 两个来源独立登记审计，共表快照只用于框架差异计算。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface ProductPatternDao extends BaseMapper<ProductPatternEntity>, DataChangeLogSnapshotProvider {
    /** 已锁住目标版单，按原动作键逐行确认是否仍有动态值，包含不可见和已停用的列。 */
    Long occupiedAction(@Param("id") Long id, @Param("lineIds") List<Long> lineIds);

    /** 版单主键限定查询，写前锁定历史行以便按本款尺码原键恢复。 */
    List<ProductPatternRatioEntity> ratioRows(@Param("id") Long id, @Param("lock") boolean lock);

    /** 新系数由已锁版单生成主键，数据库唯一键防止重复登记本款尺码。 */
    int insertRatio(@Param("row") ProductPatternRatioEntity row);

    /** 更新、清除和同键恢复均核验原行版本、所属版单、真实款码和删除状态。 */
    int updateRatio(@Param("row") ProductPatternRatioEntity row, @Param("wasDeleted") boolean wasDeleted);

    /** 仅核实版单有效引用，避免换绑款号留下旧款的尺码系数。 */
    Long linkedRatio(@Param("id") Long id);

    /** 对照业务类型 -> 只承接版单及工艺库。 */
    @Override
    default boolean supports(int type) {
        return type == DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE
                || type == DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_BANK_VALUE;
    }

    /** 从原表按主键读取完整快照 -> 交给统一审计处理。 */
    @Override
    default ProductPatternEntity snapshot(Long id) {
        // 独立工艺库与普通版单共用审计提供器，仅为版单读取有效尺码比。
        var record = selectById(id);
        if (record != null && "PATTERN".equals(record.getKind())) {
            // 按稳定行序比较尺码编码、名称与十进制业务值，排除归属、版本和审计元数据。
            record.setRatioDetails(ratioRows(id, false).stream().map(row -> new ProductPatternRatioEntity.Value(
                    row.getSizeCode(), row.getSizeName(), row.getCoefficient().toPlainString())).toList());
        }
        return record;
    }
}
