package com.diluxue.diplus.boot.module.business.basic.warehouse.dao;

import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseRuleEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 默认仓库规则持久化及变更日志。
 * @author Codex
 * @since 2026/12/28
 */
@Mapper
public interface BasicWarehouseRuleDao extends BaseMapper<BasicWarehouseRuleEntity>, DataChangeLogSnapshotProvider {

    /** 规则选仓和保存只识别有效分类及已启用的物料类型。 */
    Boolean activeCategoryAccessory(@Param("id") Long id, @Param("lock") boolean lock);

    /** 按当前物料类型字典过滤分类，未选业务时允许所有有效分类。 */
    java.util.List<com.diluxue.diplus.base.common.domain.SelectOptionVO> categoryOptions(
            @Param("selected") Long selected, @Param("keyword") String keyword, @Param("goods") String goods);

    /** 在已授权仓库范围内先过滤真实商品用途，再按优先级和匹配维度返回唯一候选。 */
    java.util.List<com.diluxue.diplus.base.common.domain.SelectOptionVO> recommend(
            @Param("business") String business, @Param("department") Long department,
            @Param("category") Long category, @Param("types") java.util.Set<Integer> types,
            @Param("scope") com.diluxue.diplus.base.common.domain.ResolvedDataScope scope);

    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_RULE_VALUE;
    }

    @Override
    default BasicWarehouseRuleEntity snapshot(Long targetDataId) {
        // 通过实体读取，避免输出 VO 的当前查看权影响实际审计差异。
        return selectById(targetDataId);
    }

}
