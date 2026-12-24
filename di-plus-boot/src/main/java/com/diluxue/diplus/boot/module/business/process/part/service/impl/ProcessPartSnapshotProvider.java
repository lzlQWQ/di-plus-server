package com.diluxue.diplus.boot.module.business.process.part.service.impl;

import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.process.part.dao.ProcessPartDao;
import com.diluxue.diplus.boot.module.business.process.part.domain.entity.ProcessPartEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 部位档案数据变更审计快照提供器（业务类型编码 404）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Component
@RequiredArgsConstructor
public class ProcessPartSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final ProcessPartDao processPartDao;

    /**
     * 判断是否支持指定审计业务类型编码。
     *
     * <p>执行流程：步骤一 -> 比较传入编码是否等于部位档案常量 404 并返回结果。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 等于 404 返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        // 仅承接部位档案业务类型 404
        return businessType == DataChangeLogBusinessTypeEnum.PROCESS_PART_VALUE;
    }

    /**
     * 按主键只读查询部位档案审计快照。
     *
     * <p>执行流程：步骤一 -> 主键为空返回 null -> 步骤二 -> 只读查询目标部位实体 ->
     * 步骤三 -> 组装带中文标签的快照对象返回。</p>
     *
     * @param targetDataId 部位主键 ID
     * @return 部位审计快照，不存在返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        ProcessPartEntity entity = processPartDao.selectById(targetDataId);
        if (entity == null) {
            return null;
        }
        PartAuditSnapshot snapshot = new PartAuditSnapshot();
        snapshot.setId(entity.getId());
        snapshot.setPartType(entity.getPartType());
        snapshot.setParentId(entity.getParentId());
        snapshot.setCode(entity.getCode());
        snapshot.setAutoCode(entity.getAutoCode());
        snapshot.setShortCode(entity.getShortCode());
        snapshot.setName(entity.getName());
        snapshot.setNameEn(entity.getNameEn());
        snapshot.setNameTw(entity.getNameTw());
        snapshot.setNameVi(entity.getNameVi());
        snapshot.setNameJa(entity.getNameJa());
        snapshot.setDefaultOperationId(entity.getDefaultOperationId());
        snapshot.setIsAccessoryBomPart(entity.getIsAccessoryBomPart());
        snapshot.setPartIdentification(entity.getPartIdentification());
        snapshot.setSortOrder(entity.getSortOrder());
        snapshot.setStatus(entity.getStatus());
        snapshot.setRemark(entity.getRemark());
        snapshot.setVersion(entity.getVersion());
        return snapshot;
    }

    /** 部位档案结构化审计快照模型。 */
    @Data
    static final class PartAuditSnapshot {

        /** 主键 ID。 */
        @DataChangeLogFieldLabel("主键ID")
        private Long id;

        /** 部位类型。 */
        @DataChangeLogFieldLabel("部位类型")
        private Integer partType;

        /** 上级部位 ID。 */
        @DataChangeLogFieldLabel("上级部位ID")
        private Long parentId;

        /** 部位编码。 */
        @DataChangeLogFieldLabel("部位编码")
        private String code;

        /** 自动编号标记。 */
        @DataChangeLogFieldLabel("自动编号标记")
        private Integer autoCode;

        /** 编码简称。 */
        @DataChangeLogFieldLabel("编码简称")
        private String shortCode;

        /** 部位名称。 */
        @DataChangeLogFieldLabel("部位名称")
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

        /** 默认工序 ID。 */
        @DataChangeLogFieldLabel("默认工序ID")
        private Long defaultOperationId;

        /** 是否辅料 BOM 默认部位。 */
        @DataChangeLogFieldLabel("是否辅料BOM默认部位")
        private Integer isAccessoryBomPart;

        /** 部位标识。 */
        @DataChangeLogFieldLabel("部位标识")
        private Integer partIdentification;

        /** 排序号。 */
        @DataChangeLogFieldLabel("排序号")
        private Integer sortOrder;

        /** 启停状态。 */
        @DataChangeLogFieldLabel("启停状态")
        private Integer status;

        /** 备注。 */
        @DataChangeLogFieldLabel("备注")
        private String remark;

        /** 版本号。 */
        @DataChangeLogFieldLabel("版本号")
        private Integer version;
    }
}
