package com.diluxue.diplus.boot.module.business.process.outsource.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.entity.ProcessOutsourceEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * 外发工序数据变更审计快照提供器。
 *
 * <p>承接 {@link DataChangeLogBusinessTypeEnum#PROCESS_OUTSOURCE_VALUE}（405）变更前后只读快照投影，
 * 覆盖外发工序全部 21 项开放业务字段与乐观锁版本号，供审计切面计算结构化字段差异。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Component
@RequiredArgsConstructor
public class ProcessOutsourceSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final ProcessOutsourceDao processOutsourceDao;

    /**
     * 判断当前提供器是否支持外发工序审计业务类型（405）。
     *
     * <p>执行流程：步骤一 -> 比较传入编码是否等于外发工序编译期编码 405 并返回结果。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 等于 405 返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        // 仅承接外发工序（405）审计快照，避免与其他工序子模块冲突
        return businessType == DataChangeLogBusinessTypeEnum.PROCESS_OUTSOURCE_VALUE;
    }

    /**
     * 按主键读取外发工序当前完整业务快照（只读，无权限副作用）。
     *
     * <p>执行流程：步骤一 -> 目标主键为空时返回 null ->
     * 步骤二 -> 按主键查询未删除外发工序实体，不存在返回 null ->
     * 步骤三 -> 复制全部已标注中文名称的业务列到只读快照对象返回。</p>
     *
     * @param targetDataId 外发工序主键 ID
     * @return 外发工序审计快照对象；记录不存在返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        // 只读查询外发工序当前持久化行（不含已逻辑删除记录）
        ProcessOutsourceEntity entity = processOutsourceDao.selectOne(Wrappers.<ProcessOutsourceEntity>lambdaQuery()
                .eq(ProcessOutsourceEntity::getId, targetDataId));
        if (entity == null) {
            return null;
        }
        // 投影带中文标签的结构化审计快照对象供切面逐字段比对差异
        OutsourceAuditSnapshot snapshot = new OutsourceAuditSnapshot();
        snapshot.setId(entity.getId());
        snapshot.setOutsourceType(entity.getOutsourceType());
        snapshot.setCode(entity.getCode());
        snapshot.setAutoCode(entity.getAutoCode());
        snapshot.setName(entity.getName());
        snapshot.setFactoryTypeId(entity.getFactoryTypeId());
        snapshot.setSendType(entity.getSendType());
        snapshot.setPrice(entity.getPrice());
        snapshot.setBusinessType(entity.getBusinessType());
        snapshot.setSpecialProcessType(entity.getSpecialProcessType());
        snapshot.setGroupIds(entity.getGroupIds());
        snapshot.setOperationIds(entity.getOperationIds());
        snapshot.setStatus(entity.getStatus());
        snapshot.setIsOutsourceCut(entity.getIsOutsourceCut());
        snapshot.setIsWholeSew(entity.getIsWholeSew());
        snapshot.setIsWholeOutsource(entity.getIsWholeOutsource());
        snapshot.setBackBySecondCard(entity.getBackBySecondCard());
        snapshot.setIsOutsourcingIn(entity.getIsOutsourcingIn());
        snapshot.setIsScanInFilter(entity.getIsScanInFilter());
        snapshot.setDefaultQuote(entity.getDefaultQuote());
        snapshot.setDefaultItemQuote(entity.getDefaultItemQuote());
        snapshot.setDefaultOrderQuote(entity.getDefaultOrderQuote());
        snapshot.setRemark(entity.getRemark());
        snapshot.setVersion(entity.getVersion());
        return snapshot;
    }

    /**
     * 外发工序审计快照模型（全部字段声明中文审计标签）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    static final class OutsourceAuditSnapshot {

        /** 主键 ID。 */
        @SerializeAsString
        @DataChangeLogFieldLabel("主键ID")
        private Long id;

        /** 加工类型编码。 */
        @DataChangeLogFieldLabel("加工类型")
        private Integer outsourceType;

        /** 编码。 */
        @DataChangeLogFieldLabel("编码")
        private String code;

        /** 自动编号标记。 */
        @DataChangeLogFieldLabel("是否自动编码")
        private Integer autoCode;

        /** 名称。 */
        @DataChangeLogFieldLabel("名称")
        private String name;

        /** 加工厂分类 ID。 */
        @SerializeAsString
        @DataChangeLogFieldLabel("加工厂分类")
        private Long factoryTypeId;

        /** 交接点编码。 */
        @DataChangeLogFieldLabel("交接点")
        private Integer sendType;

        /** 工价。 */
        @DataChangeLogFieldLabel("工价")
        private BigDecimal price;

        /** 业务类型编码。 */
        @DataChangeLogFieldLabel("业务类型")
        private Integer businessType;

        /** 特殊工艺类型编码。 */
        @DataChangeLogFieldLabel("特殊工艺类型")
        private Integer specialProcessType;

        /** 关联工序组 ID 列表。 */
        @SerializeElementsAsString
        @DataChangeLogFieldLabel("关联工序组")
        private List<Long> groupIds;

        /** 关联工序 ID 列表。 */
        @SerializeElementsAsString
        @DataChangeLogFieldLabel("关联工序")
        private List<Long> operationIds;

        /** 启停状态。 */
        @DataChangeLogFieldLabel("启停状态")
        private Integer status;

        /** 是否外厂裁剪。 */
        @DataChangeLogFieldLabel("是否外厂裁剪")
        private Integer isOutsourceCut;

        /** 是否整件缝制。 */
        @DataChangeLogFieldLabel("是否整件缝制")
        private Integer isWholeSew;

        /** 是否整件外发。 */
        @DataChangeLogFieldLabel("是否整件外发")
        private Integer isWholeOutsource;

        /** 按二次发卡回收。 */
        @DataChangeLogFieldLabel("按二次发卡回收")
        private Integer backBySecondCard;

        /** 是否外协入库。 */
        @DataChangeLogFieldLabel("是否外协入库")
        private Integer isOutsourcingIn;

        /** 是否扫码入库时过滤。 */
        @DataChangeLogFieldLabel("是否扫码入库时过滤")
        private Integer isScanInFilter;

        /** 默认报价单。 */
        @DataChangeLogFieldLabel("默认报价单")
        private Integer defaultQuote;

        /** 默认款号报价单。 */
        @DataChangeLogFieldLabel("默认款号报价单")
        private Integer defaultItemQuote;

        /** 默认订单报价单。 */
        @DataChangeLogFieldLabel("默认订单报价单")
        private Integer defaultOrderQuote;

        /** 备注。 */
        @DataChangeLogFieldLabel("备注")
        private String remark;

        /** 乐观锁版本号。 */
        @DataChangeLogFieldLabel("版本号")
        private Integer version;
    }
}
