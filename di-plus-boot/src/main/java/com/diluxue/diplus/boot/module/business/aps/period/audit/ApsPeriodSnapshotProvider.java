package com.diluxue.diplus.boot.module.business.aps.period.audit;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.aps.period.dao.ApsPeriodDao;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 排产档案生产周期数据变更审计快照提供器（业务类型编码 803）。
 *
 * <p>按主键只读提取生产周期固定主档属性与关联分类/参数行计数摘要，不记录动态字段原文及受限来源资料，
 * 供数据变更切面在事务提交前后生成安全结构化差异。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Component
@RequiredArgsConstructor
public class ApsPeriodSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final ApsPeriodDao apsPeriodDao;

    /**
     * 判断是否承接生产周期业务类型（803）。
     *
     * <p>执行流程：比对业务类型编码与 {@code APS_PERIOD_VALUE}（803）是否一致。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 匹配返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.APS_PERIOD_VALUE;
    }

    /**
     * 按主键只读查询生产周期当前固定属性审计快照（不含动态字段原文）。
     *
     * <p>执行流程：步骤一 -> 校验目标主键非空并查询未删除主档实体 ->
     * 步骤二 -> 读取有效适用分类数与周期参数行数 -> 步骤三 -> 组装脱敏结构化快照返回。</p>
     *
     * @param targetDataId 生产周期主键 ID
     * @return 结构化审计快照，不存在时返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        // 只读按主键查询生产周期主档实体，不触发业务权限副作用
        ApsPeriodEntity entity = apsPeriodDao.selectOne(Wrappers.lambdaQuery(ApsPeriodEntity.class)
                .eq(ApsPeriodEntity::getId, targetDataId));
        if (entity == null) {
            return null;
        }
        // 读取适用款号分类关联列表以统计分类绑定数量
        List<ApsPeriodDao.CategoryRecord> categories = apsPeriodDao.queryCategories(List.of(targetDataId));
        // 读取周期参数行列表以统计已配置节点数
        List<ApsPeriodDao.RowRecord> rows = apsPeriodDao.queryRows(targetDataId);

        // 构造固定字段与计数摘要快照，隔离受限动态字段原文
        PeriodAuditSnapshot snapshot = new PeriodAuditSnapshot();
        snapshot.setId(entity.getId());
        snapshot.setName(entity.getName());
        snapshot.setWorkflowId(entity.getWorkflowId());
        snapshot.setFlexibleDays(entity.getFlexibleDays());
        snapshot.setFabricWarningDays(entity.getFabricWarningDays());
        snapshot.setAccessoryWarningDays(entity.getAccessoryWarningDays());
        snapshot.setExpiryLeadDays(entity.getExpiryLeadDays());
        snapshot.setDisabledFlag(entity.getDisabledFlag());
        snapshot.setCategoryCount(categories == null ? 0 : categories.size());
        snapshot.setRowCount(rows == null ? 0 : rows.size());
        snapshot.setVersion(entity.getVersion());
        return snapshot;
    }

    /** 生产周期结构化审计快照模型。 */
    @Data
    static final class PeriodAuditSnapshot {

        /** 主键 ID。 */
        @DataChangeLogFieldLabel("主键ID")
        private Long id;

        /** 周期名称。 */
        @DataChangeLogFieldLabel("周期名称")
        private String name;

        /** 关联生产流程主键 ID。 */
        @DataChangeLogFieldLabel("生产流程ID")
        private Long workflowId;

        /** 机动周期天数。 */
        @DataChangeLogFieldLabel("机动期")
        private Integer flexibleDays;

        /** 面料入库预警天数。 */
        @DataChangeLogFieldLabel("面料入库预警周期")
        private Integer fabricWarningDays;

        /** 辅料入库预警天数。 */
        @DataChangeLogFieldLabel("辅料入库预警周期")
        private Integer accessoryWarningDays;

        /** 临期天数。 */
        @DataChangeLogFieldLabel("临期天数")
        private Integer expiryLeadDays;

        /** 禁用状态（0 启用、1 禁用）。 */
        @DataChangeLogFieldLabel("禁用状态")
        private Integer disabledFlag;

        /** 已绑定适用款号分类数量。 */
        @DataChangeLogFieldLabel("适用款号分类数")
        private Integer categoryCount;

        /** 已配置周期节点参数行数。 */
        @DataChangeLogFieldLabel("已配置节点数")
        private Integer rowCount;

        /** 乐观锁版本号。 */
        @DataChangeLogFieldLabel("版本号")
        private Integer version;
    }
}
