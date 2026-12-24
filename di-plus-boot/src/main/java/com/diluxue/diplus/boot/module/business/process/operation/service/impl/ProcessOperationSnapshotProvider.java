package com.diluxue.diplus.boot.module.business.process.operation.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationPartDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationPartEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * 工序档案数据变更审计快照提供器（业务类型编码 403）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Component
@RequiredArgsConstructor
public class ProcessOperationSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final ProcessOperationDao processOperationDao;
    private final ProcessOperationPartDao processOperationPartDao;

    /**
     * 判断是否支持指定审计业务类型编码。
     *
     * <p>执行流程：步骤一 -> 比较传入编码是否等于工序档案常量 403 并返回结果。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 等于 403 返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        // 仅承接工序档案业务类型 403
        return businessType == DataChangeLogBusinessTypeEnum.PROCESS_OPERATION_VALUE;
    }

    /**
     * 按主键只读查询工序档案及有序关联部位快照。
     *
     * <p>执行流程：步骤一 -> 主键为空返回 null -> 步骤二 -> 只读查询目标工序及按 sort_order 排序的有效部位关联 ->
     * 步骤三 -> 组装带中文标签的审计快照对象返回。</p>
     *
     * @param targetDataId 工序主键 ID
     * @return 工序审计快照，不存在返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        ProcessOperationEntity entity = processOperationDao.selectById(targetDataId);
        if (entity == null) {
            return null;
        }
        List<Long> partIds = processOperationPartDao.selectList(Wrappers.lambdaQuery(ProcessOperationPartEntity.class)
                        .select(ProcessOperationPartEntity::getPartId)
                        .eq(ProcessOperationPartEntity::getOperationId, targetDataId)
                        .orderByAsc(ProcessOperationPartEntity::getSortOrder, ProcessOperationPartEntity::getId))
                .stream()
                .map(ProcessOperationPartEntity::getPartId)
                .toList();

        OperationAuditSnapshot snapshot = new OperationAuditSnapshot();
        snapshot.setId(entity.getId());
        snapshot.setCategoryId(entity.getCategoryId());
        snapshot.setGroupId(entity.getGroupId());
        snapshot.setCode(entity.getCode());
        snapshot.setAutoCode(entity.getAutoCode());
        snapshot.setName(entity.getName());
        snapshot.setNameEn(entity.getNameEn());
        snapshot.setNameTw(entity.getNameTw());
        snapshot.setNameVi(entity.getNameVi());
        snapshot.setNameJa(entity.getNameJa());
        snapshot.setOperationMark(entity.getOperationMark());
        snapshot.setPartIds(partIds);
        snapshot.setBenchmarkPrice(entity.getBenchmarkPrice());
        snapshot.setOperationPrice(entity.getOperationPrice());
        snapshot.setPrice(entity.getPrice());
        snapshot.setDozenPrice(entity.getDozenPrice());
        snapshot.setWorkHours(entity.getWorkHours());
        snapshot.setInputPriceType(entity.getInputPriceType());
        snapshot.setCraft(entity.getCraft());
        snapshot.setCraftEn(entity.getCraftEn());
        snapshot.setProcessDesc(entity.getProcessDesc());
        snapshot.setPreOperationId(entity.getPreOperationId());
        snapshot.setSendType(entity.getSendType());
        snapshot.setGroupCompletion(entity.getGroupCompletion());
        snapshot.setQtySource(entity.getQtySource());
        snapshot.setSeamAllowance(entity.getSeamAllowance());
        snapshot.setUsingNeedle(entity.getUsingNeedle());
        snapshot.setNeedleCount(entity.getNeedleCount());
        snapshot.setUpperBottomThread(entity.getUpperBottomThread());
        snapshot.setIsGroupLast(entity.getIsGroupLast());
        snapshot.setIsInspect(entity.getIsInspect());
        snapshot.setIsWholeBedComplete(entity.getIsWholeBedComplete());
        snapshot.setIsWholeOrderComplete(entity.getIsWholeOrderComplete());
        snapshot.setIsCut(entity.getIsCut());
        snapshot.setIsKeyOperation(entity.getIsKeyOperation());
        snapshot.setIsFinalOperation(entity.getIsFinalOperation());
        snapshot.setIsOffline(entity.getIsOffline());
        snapshot.setIsMatchingCut(entity.getIsMatchingCut());
        snapshot.setIsDefaultOperation(entity.getIsDefaultOperation());
        snapshot.setIsKnitting(entity.getIsKnitting());
        snapshot.setIsBigPackage(entity.getIsBigPackage());
        snapshot.setIsOnline(entity.getIsOnline());
        snapshot.setIsEditPrice(entity.getIsEditPrice());
        snapshot.setIsGstIssued(entity.getIsGstIssued());
        snapshot.setHasVideo(entity.getHasVideo());
        snapshot.setIsSpecial(entity.getIsSpecial());
        snapshot.setIsGenerateFabricOut(entity.getIsGenerateFabricOut());
        snapshot.setSortOrder(entity.getSortOrder());
        snapshot.setStatus(entity.getStatus());
        snapshot.setCheckState(entity.getCheckState());
        snapshot.setRemark(entity.getRemark());
        snapshot.setVersion(entity.getVersion());
        return snapshot;
    }

    /** 工序档案结构化审计快照模型。 */
    @Data
    static final class OperationAuditSnapshot {

        /** 主键 ID。 */
        @DataChangeLogFieldLabel("主键ID")
        private Long id;

        /** 所属分类 ID。 */
        @DataChangeLogFieldLabel("所属分类ID")
        private Long categoryId;

        /** 所属工序组 ID。 */
        @DataChangeLogFieldLabel("所属工序组ID")
        private Long groupId;

        /** 工序编码。 */
        @DataChangeLogFieldLabel("工序编码")
        private String code;

        /** 自动编号标记。 */
        @DataChangeLogFieldLabel("自动编号标记")
        private Integer autoCode;

        /** 工序名称。 */
        @DataChangeLogFieldLabel("工序名称")
        private String name;

        /** 英文名称。 */
        @DataChangeLogFieldLabel("英文名称")
        private String nameEn;

        /** 繁体名称。 */
        @DataChangeLogFieldLabel("繁体名称")
        private String nameTw;

        /** 越南名称。 */
        @DataChangeLogFieldLabel("越南名称")
        private String nameVi;

        /** 日本名称。 */
        @DataChangeLogFieldLabel("日本名称")
        private String nameJa;

        /** 工序代码。 */
        @DataChangeLogFieldLabel("工序代码")
        private String operationMark;

        /** 关联部位 ID 列表。 */
        @DataChangeLogFieldLabel("关联部位ID")
        private List<Long> partIds;

        /** 基准单价。 */
        @DataChangeLogFieldLabel("基准单价")
        private BigDecimal benchmarkPrice;

        /** 工序单价。 */
        @DataChangeLogFieldLabel("工序单价")
        private BigDecimal operationPrice;

        /** 工价。 */
        @DataChangeLogFieldLabel("工价")
        private BigDecimal price;

        /** 打单价。 */
        @DataChangeLogFieldLabel("打单价")
        private BigDecimal dozenPrice;

        /** 工时。 */
        @DataChangeLogFieldLabel("工时")
        private BigDecimal workHours;

        /** 工价录入方式。 */
        @DataChangeLogFieldLabel("工价录入方式")
        private Integer inputPriceType;

        /** 工艺指示。 */
        @DataChangeLogFieldLabel("工艺指示")
        private String craft;

        /** 工艺指示英文。 */
        @DataChangeLogFieldLabel("工艺指示英文")
        private String craftEn;

        /** 工艺描述。 */
        @DataChangeLogFieldLabel("工艺描述")
        private String processDesc;

        /** 前置工序 ID。 */
        @DataChangeLogFieldLabel("前置工序ID")
        private Long preOperationId;

        /** 交接点。 */
        @DataChangeLogFieldLabel("交接点")
        private Integer sendType;

        /** 分组完工。 */
        @DataChangeLogFieldLabel("分组完工")
        private String groupCompletion;

        /** 数量来源。 */
        @DataChangeLogFieldLabel("数量来源")
        private Integer qtySource;

        /** 止口。 */
        @DataChangeLogFieldLabel("止口")
        private BigDecimal seamAllowance;

        /** 用针。 */
        @DataChangeLogFieldLabel("用针")
        private Integer usingNeedle;

        /** 针数。 */
        @DataChangeLogFieldLabel("针数")
        private String needleCount;

        /** 面线/底线。 */
        @DataChangeLogFieldLabel("面线/底线")
        private String upperBottomThread;

        /** 组末工序。 */
        @DataChangeLogFieldLabel("组末工序")
        private Integer isGroupLast;

        /** 检验工序。 */
        @DataChangeLogFieldLabel("检验工序")
        private Integer isInspect;

        /** 整床完工。 */
        @DataChangeLogFieldLabel("整床完工")
        private Integer isWholeBedComplete;

        /** 整单完工。 */
        @DataChangeLogFieldLabel("整单完工")
        private Integer isWholeOrderComplete;

        /** 裁剪工序。 */
        @DataChangeLogFieldLabel("裁剪工序")
        private Integer isCut;

        /** 关键工序。 */
        @DataChangeLogFieldLabel("关键工序")
        private Integer isKeyOperation;

        /** 最末工序。 */
        @DataChangeLogFieldLabel("最末工序")
        private Integer isFinalOperation;

        /** 线外工序。 */
        @DataChangeLogFieldLabel("线外工序")
        private Integer isOffline;

        /** 配套裁剪。 */
        @DataChangeLogFieldLabel("配套裁剪")
        private Integer isMatchingCut;

        /** 默认工序。 */
        @DataChangeLogFieldLabel("默认工序")
        private Integer isDefaultOperation;

        /** 织造工序。 */
        @DataChangeLogFieldLabel("织造工序")
        private Integer isKnitting;

        /** 大包工序。 */
        @DataChangeLogFieldLabel("大包工序")
        private Integer isBigPackage;

        /** 上线工序。 */
        @DataChangeLogFieldLabel("上线工序")
        private Integer isOnline;

        /** 编辑单价。 */
        @DataChangeLogFieldLabel("编辑单价")
        private Integer isEditPrice;

        /** 是否 GST 下发。 */
        @DataChangeLogFieldLabel("是否GST下发")
        private Integer isGstIssued;

        /** 是否有视频。 */
        @DataChangeLogFieldLabel("是否有视频")
        private Integer hasVideo;

        /** 特殊工序。 */
        @DataChangeLogFieldLabel("特殊工序")
        private Integer isSpecial;

        /** 生成面料出库单。 */
        @DataChangeLogFieldLabel("生成面料出库单")
        private Integer isGenerateFabricOut;

        /** 排序号。 */
        @DataChangeLogFieldLabel("排序号")
        private Integer sortOrder;

        /** 启停状态。 */
        @DataChangeLogFieldLabel("启停状态")
        private Integer status;

        /** 审核状态。 */
        @DataChangeLogFieldLabel("审核状态")
        private Integer checkState;

        /** 备注。 */
        @DataChangeLogFieldLabel("备注")
        private String remark;

        /** 版本号。 */
        @DataChangeLogFieldLabel("版本号")
        private Integer version;
    }
}
