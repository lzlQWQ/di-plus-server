package com.diluxue.diplus.boot.module.business.material.pricing.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.MaterialPricingMatchDTO;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.entity.MaterialPricingEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingVO;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 采购价规则与实际成交历史。单据范围与物料范围分开校验。
 * @author Codex
 * @since 2026/12/28
 */
@Mapper
public interface MaterialPricingDao extends BaseMapper<MaterialPricingEntity>, DataChangeLogSnapshotProvider {
    /** 只接受当前模块审计类型。 */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.MATERIAL_PRICING_VALUE;
    }

    /** 只记录版本和状态变动，不将价格、损耗或供应商复制到通用审计字段。 */
    @Override
    default Map<String, Object> snapshot(Long targetDataId) {
        var row = selectById(targetDataId);
        return row == null ? null : Map.of("version", row.getVersion(), "status", row.getStatus());
    }

    /** 校验实际命中的规则仍在生效，并在单据提交前阻止并发停用。 */
    List<Long> lockApproved(@Param("ids") Set<Long> ids);

    /** 串行化工作簿和规则状态变更。 */
    MaterialPricingEntity lock(@Param("id") Long id);

    /** 写入前重读来源物料、供应商和币种，并持有共享锁直至提交。 */
    Long lockSources(@Param("row") MaterialPricingEntity row, @Param("scope") ResolvedDataScope scope,
            @Param("accessory") boolean accessory);

    /** 实际采购单相同口径，先限定单据范围，再取最近三十条明细。 */
    List<MaterialPricingVO> history(@Param("input") MaterialPricingMatchDTO input,
            @Param("kind") String kind, @Param("scope") ResolvedDataScope scope);
}
