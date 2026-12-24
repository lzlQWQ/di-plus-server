package com.diluxue.diplus.boot.module.business.process.group.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.process.group.dao.ProcessGroupDao;
import com.diluxue.diplus.boot.module.business.process.group.domain.entity.ProcessGroupEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 工序组档案数据变更审计快照提供器（业务类型编码 406）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Component
@RequiredArgsConstructor
public class ProcessGroupSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final ProcessGroupDao processGroupDao;

    /**
     * 判断是否支持指定审计业务类型编码。
     *
     * <p>执行流程：步骤一 -> 比对传入业务类型编码是否等于工序组常量 406 并返回结果。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 等于 406 返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        // 仅承接工序组档案业务类型 406，防止与其他模块冲突
        return businessType == DataChangeLogBusinessTypeEnum.PROCESS_GROUP_VALUE;
    }

    /**
     * 按主键只读查询工序组审计快照。
     *
     * <p>执行流程：步骤一 -> 主键为空返回 null -> 步骤二 -> 单表只读投影目标工序组 ->
     * 步骤三 -> 不存在返回 null，存在则组装带中文标签的快照对象返回。</p>
     *
     * @param targetDataId 工序组主键 ID
     * @return 工序组审计快照，不存在返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        // 单表最小只读投影目标工序组核心业务属性，不触发写副作用
        ProcessGroupEntity entity = processGroupDao.selectOne(Wrappers.<ProcessGroupEntity>lambdaQuery()
                .select(
                        ProcessGroupEntity::getId,
                        ProcessGroupEntity::getCode,
                        ProcessGroupEntity::getAutoCode,
                        ProcessGroupEntity::getName,
                        ProcessGroupEntity::getNameEn,
                        ProcessGroupEntity::getNameTw,
                        ProcessGroupEntity::getNameVi,
                        ProcessGroupEntity::getNameJa,
                        ProcessGroupEntity::getType,
                        ProcessGroupEntity::getSortOrder,
                        ProcessGroupEntity::getIsHanging,
                        ProcessGroupEntity::getIsDefaultGroupDefaultOp,
                        ProcessGroupEntity::getLogisticsPoint,
                        ProcessGroupEntity::getIsSewingPrice,
                        ProcessGroupEntity::getRemark,
                        ProcessGroupEntity::getVersion
                )
                .eq(ProcessGroupEntity::getId, targetDataId));
        if (entity == null) {
            return null;
        }
        // 转换为带 @DataChangeLogFieldLabel 的只读快照对象供审计切面计算差异
        GroupAuditSnapshot snapshot = new GroupAuditSnapshot();
        snapshot.setId(entity.getId());
        snapshot.setCode(entity.getCode());
        snapshot.setAutoCode(entity.getAutoCode());
        snapshot.setName(entity.getName());
        snapshot.setNameEn(entity.getNameEn());
        snapshot.setNameTw(entity.getNameTw());
        snapshot.setNameVi(entity.getNameVi());
        snapshot.setNameJa(entity.getNameJa());
        snapshot.setType(entity.getType());
        snapshot.setSortOrder(entity.getSortOrder());
        snapshot.setIsHanging(entity.getIsHanging());
        snapshot.setIsDefaultGroupDefaultOp(entity.getIsDefaultGroupDefaultOp());
        snapshot.setLogisticsPoint(entity.getLogisticsPoint());
        snapshot.setIsSewingPrice(entity.getIsSewingPrice());
        snapshot.setRemark(entity.getRemark());
        snapshot.setVersion(entity.getVersion());
        return snapshot;
    }

    /** 工序组档案结构化审计快照模型。 */
    @Data
    static final class GroupAuditSnapshot {

        /** 主键 ID。 */
        @DataChangeLogFieldLabel("主键ID")
        private Long id;

        /** 工序组编码。 */
        @DataChangeLogFieldLabel("工序组编码")
        private String code;

        /** 自动编号标记。 */
        @DataChangeLogFieldLabel("自动编号标记")
        private Integer autoCode;

        /** 工序组名称。 */
        @DataChangeLogFieldLabel("工序组名称")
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

        /** 工序组类型。 */
        @DataChangeLogFieldLabel("工序组类型")
        private Integer type;

        /** 排序号。 */
        @DataChangeLogFieldLabel("排序号")
        private Integer sortOrder;

        /** 是否吊挂。 */
        @DataChangeLogFieldLabel("是否吊挂")
        private Integer isHanging;

        /** 默认工序组默认工序。 */
        @DataChangeLogFieldLabel("默认工序组默认工序")
        private Integer isDefaultGroupDefaultOp;

        /** 物流点。 */
        @DataChangeLogFieldLabel("物流点")
        private Integer logisticsPoint;

        /** 是否产量计划车缝价。 */
        @DataChangeLogFieldLabel("是否产量计划车缝价")
        private Integer isSewingPrice;

        /** 备注。 */
        @DataChangeLogFieldLabel("备注")
        private String remark;

        /** 乐观锁版本号。 */
        @DataChangeLogFieldLabel("版本号")
        private Integer version;
    }
}
