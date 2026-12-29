package com.diluxue.diplus.boot.module.business.aps.workflow.audit;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.aps.workflow.dao.ApsWorkflowDao;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 排产档案生产流程数据变更审计快照提供器（业务类型编码 802）。
 *
 * <p>仅按主键只读提取固定主档属性与明细行计数摘要，不记录动态字段原文及受限来源资料，
 * 供数据变更切面在提交前后生成安全结构化差异。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Component
@RequiredArgsConstructor
public class ApsWorkflowSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final ApsWorkflowDao apsWorkflowDao;

    /**
     * 判断是否承接生产流程业务类型（802）。
     *
     * @param businessType 审计业务类型编码
     * @return 匹配返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.APS_WORKFLOW_VALUE;
    }

    /**
     * 按主键只读查询生产流程当前固定属性审计快照（不含动态字段原文）。
     *
     * @param targetDataId 生产流程主键 ID
     * @return 结构化审计快照，不存在时返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        ApsWorkflowEntity entity = apsWorkflowDao.selectOne(Wrappers.lambdaQuery(ApsWorkflowEntity.class)
                .eq(ApsWorkflowEntity::getId, targetDataId));
        if (entity == null) {
            return null;
        }
        List<ApsWorkflowDao.RowRecord> rows = apsWorkflowDao.queryRows(targetDataId);
        List<ApsWorkflowDao.CalcRecord> calcs = apsWorkflowDao.queryCalculations(targetDataId, null, null);

        WorkflowAuditSnapshot snapshot = new WorkflowAuditSnapshot();
        snapshot.setId(entity.getId());
        snapshot.setName(entity.getName());
        snapshot.setOrderType(entity.getOrderType());
        snapshot.setReverseDateType(entity.getReverseDateType());
        snapshot.setStartDateCalc(entity.getStartDateCalc());
        snapshot.setOrderClass(entity.getOrderClass());
        snapshot.setBillTag(entity.getBillTag());
        snapshot.setReportType(entity.getReportType());
        snapshot.setForwardDateType(entity.getForwardDateType());
        snapshot.setDelayDayType(entity.getDelayDayType());
        snapshot.setRowCount(rows == null ? 0 : rows.size());
        snapshot.setCalculationCount(calcs == null ? 0 : calcs.size());
        snapshot.setVersion(entity.getVersion());
        return snapshot;
    }

    /** 生产流程结构化审计快照模型。 */
    @Data
    static final class WorkflowAuditSnapshot {

        @DataChangeLogFieldLabel("主键ID")
        private Long id;

        @DataChangeLogFieldLabel("流程名称")
        private String name;

        @DataChangeLogFieldLabel("适用订单类型")
        private Integer orderType;

        @DataChangeLogFieldLabel("倒排依据")
        private Integer reverseDateType;

        @DataChangeLogFieldLabel("开始日期算法")
        private Integer startDateCalc;

        @DataChangeLogFieldLabel("订单类别")
        private String orderClass;

        @DataChangeLogFieldLabel("单据标签")
        private Integer billTag;

        @DataChangeLogFieldLabel("汇报方式")
        private Integer reportType;

        @DataChangeLogFieldLabel("正排依据")
        private Integer forwardDateType;

        @DataChangeLogFieldLabel("延期天数口径")
        private Integer delayDayType;

        @DataChangeLogFieldLabel("流程节点数")
        private Integer rowCount;

        @DataChangeLogFieldLabel("推算目标数")
        private Integer calculationCount;

        @DataChangeLogFieldLabel("版本号")
        private Integer version;
    }
}
