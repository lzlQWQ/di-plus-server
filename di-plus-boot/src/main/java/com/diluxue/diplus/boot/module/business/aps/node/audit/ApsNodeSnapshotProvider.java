package com.diluxue.diplus.boot.module.business.aps.node.audit;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 排产档案生产节点数据变更审计快照提供器（业务类型编码 801）。
 *
 * <p>仅按主键只读提取固定主表属性与多选关联主键（不记录动态字段原文及越权资料），供数据变更切面生成结构化差异。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Component
@RequiredArgsConstructor
public class ApsNodeSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final ApsNodeDao apsNodeDao;

    /**
     * 判断是否承接指定数据变更业务类型。
     *
     * <p>执行流程：步骤一 -> 比较传入编码是否等于 {@code APS_NODE_VALUE(801)} 并返回。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 匹配返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        // 仅承接生产节点业务类型 801，确保每种类型唯一对应一个快照提供器
        return businessType == DataChangeLogBusinessTypeEnum.APS_NODE_VALUE;
    }

    /**
     * 按主键只读查询生产节点当前完整审计快照（含多选关联主键列表，不含动态字段原文）。
     *
     * <p>执行流程：步骤一 -> 主键为空直接返回 null ->
     * 步骤二 -> 只读查询 aps_node 未删除主行与 aps_node_ref 有效关联行 ->
     * 步骤三 -> 转换为带中文标签的不可变语义快照对象返回。</p>
     *
     * @param targetDataId 生产节点主键 ID
     * @return 结构化审计快照；记录不存在时返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        // 单表只读读取生产节点业务属性，不附带写副作用
        ApsNodeEntity entity = apsNodeDao.selectOne(Wrappers.lambdaQuery(ApsNodeEntity.class)
                .eq(ApsNodeEntity::getId, targetDataId));
        if (entity == null) {
            return null;
        }
        // 读取当前节点有效多选关联主键并按用途归类
        List<ApsNodeDao.RefRow> refs = apsNodeDao.queryRefs(List.of(targetDataId));
        List<Long> sendFactoryIds = new ArrayList<>();
        List<Long> receiveFactoryIds = new ArrayList<>();
        List<Long> belongFactoryIds = new ArrayList<>();
        List<Long> materialCategoryIds = new ArrayList<>();
        List<Long> externalProcessIds = new ArrayList<>();
        if (refs != null) {
            for (ApsNodeDao.RefRow ref : refs) {
                if (ref.getRefType() == null || ref.getRefId() == null) {
                    continue;
                }
                if (ApsNodeEntity.RefType.SEND_FACTORY.equalsValue(ref.getRefType())) {
                    sendFactoryIds.add(ref.getRefId());
                } else if (ApsNodeEntity.RefType.RECEIVE_FACTORY.equalsValue(ref.getRefType())) {
                    receiveFactoryIds.add(ref.getRefId());
                } else if (ApsNodeEntity.RefType.BELONG_FACTORY.equalsValue(ref.getRefType())) {
                    belongFactoryIds.add(ref.getRefId());
                } else if (ApsNodeEntity.RefType.FABRIC_CATEGORY.equalsValue(ref.getRefType())
                        || ApsNodeEntity.RefType.ACCESSORY_CATEGORY.equalsValue(ref.getRefType())) {
                    materialCategoryIds.add(ref.getRefId());
                } else if (ApsNodeEntity.RefType.ROUTE_EXTERNAL_PROCESS.equalsValue(ref.getRefType())) {
                    externalProcessIds.add(ref.getRefId());
                }
            }
        }

        NodeAuditSnapshot snapshot = new NodeAuditSnapshot();
        snapshot.setId(entity.getId());
        snapshot.setName(entity.getName());
        snapshot.setShortName(entity.getShortName());
        snapshot.setExternalId(entity.getExternalId());
        snapshot.setNodeType(entity.getNodeType());
        snapshot.setOrderType(entity.getOrderType());
        snapshot.setSortOrder(entity.getSortOrder());
        snapshot.setRemark(entity.getRemark());
        snapshot.setSourceType(entity.getSourceType());
        snapshot.setDateType(entity.getDateType());
        snapshot.setDateSource(entity.getDateSource());
        snapshot.setTermType(entity.getTermType());
        snapshot.setMaterialSource(entity.getMaterialSource());
        snapshot.setMainMaterialFlag(entity.getMainMaterialFlag());
        snapshot.setCloseNeedQtyFlag(entity.getCloseNeedQtyFlag());
        snapshot.setProcessGroupType(entity.getProcessGroupType());
        snapshot.setProcessGroupId(entity.getProcessGroupId());
        snapshot.setSendType(entity.getSendType());
        snapshot.setExternalProcessId(entity.getExternalProcessId());
        snapshot.setExternalProcessIds(externalProcessIds);
        snapshot.setProcessId(entity.getProcessId());
        snapshot.setProcessMatchType(entity.getProcessMatchType());
        snapshot.setOnlineFlag(entity.getOnlineFlag());
        snapshot.setSendFactoryIds(sendFactoryIds);
        snapshot.setReceiveFactoryIds(receiveFactoryIds);
        snapshot.setBelongFactoryIds(belongFactoryIds);
        snapshot.setMaterialCategoryIds(materialCategoryIds);
        snapshot.setReportNodeCode(entity.getReportNodeCode());
        snapshot.setReachRate(entity.getReachRate());
        snapshot.setFullCapacityRate(entity.getFullCapacityRate());
        snapshot.setPreviousDayRate(entity.getPreviousDayRate());
        snapshot.setFinishPercentType(entity.getFinishPercentType());
        snapshot.setQtySource(entity.getQtySource());
        snapshot.setActualRateType(entity.getActualRateType());
        snapshot.setHandoverQtyType(entity.getHandoverQtyType());
        snapshot.setManualFinishFlag(entity.getManualFinishFlag());
        snapshot.setOrderClosedFlag(entity.getOrderClosedFlag());
        snapshot.setMergeFlag(entity.getMergeFlag());
        snapshot.setByFinishQtyFlag(entity.getByFinishQtyFlag());
        snapshot.setPreciseTimeFlag(entity.getPreciseTimeFlag());
        snapshot.setReleaseStockType(entity.getReleaseStockType());
        snapshot.setVersion(entity.getVersion());
        return snapshot;
    }

    /** 生产节点结构化审计快照模型。 */
    @Data
    static final class NodeAuditSnapshot {

        /** 主键 ID。 */
        @DataChangeLogFieldLabel("主键ID")
        private Long id;

        /** 节点名称。 */
        @DataChangeLogFieldLabel("节点名称")
        private String name;

        /** 简称。 */
        @DataChangeLogFieldLabel("简称")
        private String shortName;

        /** 外部ID。 */
        @DataChangeLogFieldLabel("外部ID")
        private Integer externalId;

        /** 节点类型。 */
        @DataChangeLogFieldLabel("节点类型")
        private Integer nodeType;

        /** 适用订单类型。 */
        @DataChangeLogFieldLabel("适用订单类型")
        private Integer orderType;

        /** 序号。 */
        @DataChangeLogFieldLabel("序号")
        private Integer sortOrder;

        /** 备注。 */
        @DataChangeLogFieldLabel("备注")
        private String remark;

        /** 数据来源。 */
        @DataChangeLogFieldLabel("数据来源")
        private Integer sourceType;

        /** 日期类型。 */
        @DataChangeLogFieldLabel("日期类型")
        private Integer dateType;

        /** 日期来源。 */
        @DataChangeLogFieldLabel("日期来源")
        private Integer dateSource;

        /** 期限类型。 */
        @DataChangeLogFieldLabel("期限类型")
        private Integer termType;

        /** 物料来源。 */
        @DataChangeLogFieldLabel("物料来源")
        private Integer materialSource;

        /** 主料范围。 */
        @DataChangeLogFieldLabel("主料或全部")
        private Integer mainMaterialFlag;

        /** 结案取需求数。 */
        @DataChangeLogFieldLabel("结案取需求数")
        private Integer closeNeedQtyFlag;

        /** 工序组类型。 */
        @DataChangeLogFieldLabel("工序组类型")
        private Integer processGroupType;

        /** 工序组主键。 */
        @DataChangeLogFieldLabel("工序组")
        private Long processGroupId;

        /** 车间交接点。 */
        @DataChangeLogFieldLabel("交接点")
        private Integer sendType;

        /** 单选加工工序主键。 */
        @DataChangeLogFieldLabel("单选加工工序")
        private Long externalProcessId;

        /** 多选加工工序主键列表。 */
        @DataChangeLogFieldLabel("多选加工工序")
        private List<Long> externalProcessIds;

        /** 生产工序主键。 */
        @DataChangeLogFieldLabel("生产工序")
        private Long processId;

        /** 生产工序匹配方式。 */
        @DataChangeLogFieldLabel("生产工序匹配方式")
        private Integer processMatchType;

        /** 上线工序标志。 */
        @DataChangeLogFieldLabel("上线工序")
        private Integer onlineFlag;

        /** 发出部门主键列表。 */
        @DataChangeLogFieldLabel("发出部门")
        private List<Long> sendFactoryIds;

        /** 接收部门主键列表。 */
        @DataChangeLogFieldLabel("接收部门")
        private List<Long> receiveFactoryIds;

        /** 归属部门主键列表。 */
        @DataChangeLogFieldLabel("归属部门")
        private List<Long> belongFactoryIds;

        /** 物料分类主键列表。 */
        @DataChangeLogFieldLabel("物料分类")
        private List<Long> materialCategoryIds;

        /** 上报节点编码。 */
        @DataChangeLogFieldLabel("订单或样板节点")
        private String reportNodeCode;

        /** 达成率百分比。 */
        @DataChangeLogFieldLabel("达成率%")
        private BigDecimal reachRate;

        /** 产能全算占比下限。 */
        @DataChangeLogFieldLabel("产能全算")
        private BigDecimal fullCapacityRate;

        /** 产能算前一天占比上限。 */
        @DataChangeLogFieldLabel("产能算前一天")
        private BigDecimal previousDayRate;

        /** 实际完成率类型。 */
        @DataChangeLogFieldLabel("实际完成率类型")
        private Integer finishPercentType;

        /** 数量来源。 */
        @DataChangeLogFieldLabel("数量来源")
        private Integer qtySource;

        /** 实际达成率类型。 */
        @DataChangeLogFieldLabel("实际达成率类型")
        private Integer actualRateType;

        /** 交接数量口径。 */
        @DataChangeLogFieldLabel("交接数量口径")
        private Integer handoverQtyType;

        /** 手填完成数标志。 */
        @DataChangeLogFieldLabel("手填完成数")
        private Integer manualFinishFlag;

        /** 订单结案标志。 */
        @DataChangeLogFieldLabel("订单结案")
        private Integer orderClosedFlag;

        /** 按款/单标志。 */
        @DataChangeLogFieldLabel("按款/单")
        private Integer mergeFlag;

        /** 当前进度是否考虑完工数量标志。 */
        @DataChangeLogFieldLabel("当前进度是否考虑完工数量")
        private Integer byFinishQtyFlag;

        /** 采集时分秒标志。 */
        @DataChangeLogFieldLabel("采集时分秒")
        private Integer preciseTimeFlag;

        /** 库存释放方式。 */
        @DataChangeLogFieldLabel("库存释放方式")
        private Integer releaseStockType;

        /** 版本号。 */
        @DataChangeLogFieldLabel("版本号")
        private Integer version;
    }
}
