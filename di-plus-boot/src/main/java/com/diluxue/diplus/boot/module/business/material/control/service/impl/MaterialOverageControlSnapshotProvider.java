package com.diluxue.diplus.boot.module.business.material.control.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.material.control.dao.MaterialOverageControlDao;
import com.diluxue.diplus.boot.module.business.material.control.domain.entity.MaterialOverageControlEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 物料超数控制数据变更审计快照提供器（业务类型编码 202）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Component
@RequiredArgsConstructor
public class MaterialOverageControlSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final MaterialOverageControlDao materialOverageControlDao;

    /**
     * 判断是否支持指定审计业务类型编码。
     *
     * <p>执行流程：步骤一 -> 仅当业务类型编码等于 202（MATERIAL_OVERAGE_CONTROL）时返回 true。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 等于 202 返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        // 仅承接物料超数控制业务类型 202
        return businessType == DataChangeLogBusinessTypeEnum.MATERIAL_OVERAGE_CONTROL_VALUE;
    }

    /**
     * 按主键只读查询物料超数控制规则快照，用于数据变更审计比对。
     *
     * <p>执行流程：步骤一 -> 主键为空返回 null -> 步骤二 -> 单表只读查询目标规则核心业务与审核字段 ->
     * 步骤三 -> 不存在返回 null，存在则组装带中文标签的只读快照对象返回。</p>
     *
     * @param targetDataId 规则主键 ID
     * @return 带中文标签的审计快照对象，不存在返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        // 只读投影当前有效规则全部业务与审核列，不附带任何写副作用
        MaterialOverageControlEntity entity = materialOverageControlDao.selectOne(
                Wrappers.<MaterialOverageControlEntity>lambdaQuery()
                        .select(
                                MaterialOverageControlEntity::getId,
                                MaterialOverageControlEntity::getBillType,
                                MaterialOverageControlEntity::getProviderId,
                                MaterialOverageControlEntity::getMateType,
                                MaterialOverageControlEntity::getMaterialId,
                                MaterialOverageControlEntity::getCategoryId,
                                MaterialOverageControlEntity::getDataType,
                                MaterialOverageControlEntity::getSuperNumberType,
                                MaterialOverageControlEntity::getSortOrder,
                                MaterialOverageControlEntity::getMinQty,
                                MaterialOverageControlEntity::getMaxQty,
                                MaterialOverageControlEntity::getControlType,
                                MaterialOverageControlEntity::getOverRate,
                                MaterialOverageControlEntity::getOverQty,
                                MaterialOverageControlEntity::getOverLimit,
                                MaterialOverageControlEntity::getRemark,
                                MaterialOverageControlEntity::getCheckState,
                                MaterialOverageControlEntity::getCheckBy,
                                MaterialOverageControlEntity::getCheckTime,
                                MaterialOverageControlEntity::getVersion
                        )
                        .eq(MaterialOverageControlEntity::getId, targetDataId));
        if (entity == null) {
            return null;
        }
        // 构造带 @DataChangeLogFieldLabel 的只读快照对象
        OverageControlAuditSnapshot snapshot = new OverageControlAuditSnapshot();
        snapshot.setId(entity.getId());
        snapshot.setBillType(entity.getBillType());
        snapshot.setProviderId(entity.getProviderId());
        snapshot.setMateType(entity.getMateType());
        snapshot.setMaterialId(entity.getMaterialId());
        snapshot.setCategoryId(entity.getCategoryId());
        snapshot.setDataType(entity.getDataType());
        snapshot.setSuperNumberType(entity.getSuperNumberType());
        snapshot.setSortOrder(entity.getSortOrder());
        snapshot.setMinQty(entity.getMinQty());
        snapshot.setMaxQty(entity.getMaxQty());
        snapshot.setControlType(entity.getControlType());
        snapshot.setOverRate(entity.getOverRate());
        snapshot.setOverQty(entity.getOverQty());
        snapshot.setOverLimit(entity.getOverLimit());
        snapshot.setRemark(entity.getRemark());
        snapshot.setCheckState(entity.getCheckState());
        snapshot.setCheckBy(entity.getCheckBy());
        snapshot.setCheckTime(entity.getCheckTime());
        snapshot.setVersion(entity.getVersion());
        return snapshot;
    }

    /**
     * 物料超数控制结构化审计快照模型。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    static final class OverageControlAuditSnapshot {

        /** 规则主键 ID。 */
        @DataChangeLogFieldLabel("主键 ID")
        private Long id;

        /** 控制主体编码。 */
        @DataChangeLogFieldLabel("控制主体")
        private Integer billType;

        /** 供应商 ID。 */
        @DataChangeLogFieldLabel("供应商")
        private Long providerId;

        /** 物料维度编码。 */
        @DataChangeLogFieldLabel("物料维度")
        private Integer mateType;

        /** 物料 ID。 */
        @DataChangeLogFieldLabel("物料")
        private Long materialId;

        /** 物料分类 ID。 */
        @DataChangeLogFieldLabel("物料分类")
        private Long categoryId;

        /** 单据类别编码。 */
        @DataChangeLogFieldLabel("单据类别")
        private Integer dataType;

        /** 超数类型编码。 */
        @DataChangeLogFieldLabel("超数类型")
        private Integer superNumberType;

        /** 排序序号。 */
        @DataChangeLogFieldLabel("序号")
        private Integer sortOrder;

        /** 最小数量（不包含）。 */
        @DataChangeLogFieldLabel("最小数量")
        private BigDecimal minQty;

        /** 最大数量（包含）。 */
        @DataChangeLogFieldLabel("最大数量")
        private BigDecimal maxQty;

        /** 控制方式编码。 */
        @DataChangeLogFieldLabel("控制方式")
        private Integer controlType;

        /** 超数率（%）。 */
        @DataChangeLogFieldLabel("超数率(%)")
        private BigDecimal overRate;

        /** 超数值。 */
        @DataChangeLogFieldLabel("超数值")
        private BigDecimal overQty;

        /** 超数上限。 */
        @DataChangeLogFieldLabel("超数上限")
        private BigDecimal overLimit;

        /** 备注。 */
        @DataChangeLogFieldLabel("备注")
        private String remark;

        /** 审核状态编码。 */
        @DataChangeLogFieldLabel("审核状态")
        private Integer checkState;

        /** 审核人 ID。 */
        @DataChangeLogFieldLabel("审核人")
        private Long checkBy;

        /** 审核时间。 */
        @DataChangeLogFieldLabel("审核时间")
        private LocalDateTime checkTime;

        /** 乐观锁版本号。 */
        @DataChangeLogFieldLabel("版本号")
        private Integer version;
    }
}
