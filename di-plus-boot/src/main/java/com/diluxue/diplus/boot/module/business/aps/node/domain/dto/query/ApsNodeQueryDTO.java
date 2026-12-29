package com.diluxue.diplus.boot.module.business.aps.node.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 排产档案生产节点分页、导出与下拉候选共用查询参数。
 *
 * <p>列表按 {@code name} 模糊与 {@code orderType} 精确筛选；候选查询通过 {@code applicableOrderType}
 * 按通用或同类型（{@code order_type IS NULL OR order_type = :applicableOrderType}）过滤，
 * 并通过 {@code excludeSubProcess} 排除子流程节点（类型 7）。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(
        resource = ApsNodeEntity.RESOURCE,
        value = {
                "name",
                "shortName",
                "externalId",
                "nodeType",
                "orderType",
                "sortOrder",
                "remark",
                "sourceType",
                "dateType",
                "dateSource",
                "termType",
                "materialSource",
                "mainMaterialFlag",
                "closeNeedQtyFlag",
                "processGroupType",
                "sendType",
                "processMatchType",
                "onlineFlag",
                "reportNodeCode",
                "reachRate",
                "fullCapacityRate",
                "previousDayRate",
                "finishPercentType",
                "qtySource",
                "actualRateType",
                "handoverQtyType",
                "manualFinishFlag",
                "orderClosedFlag",
                "mergeFlag",
                "byFinishQtyFlag",
                "preciseTimeFlag",
                "releaseStockType",
                "createByName:createBy",
                "createTime",
                "updateByName:updateBy",
                "updateTime"
        }
)
public class ApsNodeQueryDTO extends ExtensionQuery {

    /** 节点名称模糊筛选。 */
    @Schema(description = "节点名称")
    @Size(max = 100, groups = {Default.class, PageParam.Filter.class}, message = "节点名称最多 100 字符")
    private String name;

    /**
     * 列表适用订单类型精确筛选（0 订单、1 板单）。
     *
     * @see ApsNodeEntity.OrderType
     */
    @Schema(description = "适用订单类型精确筛选：0订单、1板单")
    @CheckEnum(value = ApsNodeEntity.OrderType.class, groups = {Default.class, PageParam.Filter.class}, message = "适用订单类型取值不合法")
    private Integer orderType;

    /**
     * 候选适用订单类型筛选（0 大货、1 样板、2 面料生产订单；匹配通用或同类型节点）。
     */
    @Schema(description = "候选适用订单类型：0大货、1样板、2面料生产订单")
    @Min(value = 0, groups = {Default.class, PageParam.Filter.class}, message = "候选适用订单类型取值不合法")
    @Max(value = 2, groups = {Default.class, PageParam.Filter.class}, message = "候选适用订单类型取值不合法")
    private Integer applicableOrderType;

    /** 是否排除子流程类型（node_type = 7），供流程子节点候选使用。 */
    @Schema(description = "是否排除子流程节点（类型 7）")
    private Boolean excludeSubProcess;

    /**
     * 将本表基础筛选条件组装为单表 LambdaQueryWrapper，并附加默认稳定排序。
     *
     * <p>执行流程：步骤一 -> 绑定名称模糊、列表精确订单类型、候选适用类型与排除子流程条件 ->
     * 步骤二 -> 追加默认展示序（sortOrder 升序、createTime 降序、id 降序）返回。</p>
     *
     * @return 单表查询条件包装器
     */
    public LambdaQueryWrapper<ApsNodeEntity> toWrapper() {
        // 去除首尾空白后仅对非空名称追加模糊查询条件
        String trimmedName = StringUtils.stripToNull(this.name);
        LambdaQueryWrapper<ApsNodeEntity> wrapper = Wrappers.lambdaQuery(ApsNodeEntity.class);
        if (trimmedName != null) {
            wrapper.like(ApsNodeEntity::getName, trimmedName);
        }
        // 列表按订单类型精确筛选
        if (this.orderType != null) {
            wrapper.eq(ApsNodeEntity::getOrderType, this.orderType);
        }
        // 候选按适用类型筛选（通用 NULL 或同订单类型）
        if (this.applicableOrderType != null) {
            Integer target = this.applicableOrderType;
            wrapper.and(group -> group.isNull(ApsNodeEntity::getOrderType)
                    .or()
                    .eq(ApsNodeEntity::getOrderType, target));
        }
        // 流程子节点候选排除节点类型 7（保留 node_type 为 NULL 的普通节点）
        if (Boolean.TRUE.equals(this.excludeSubProcess)) {
            wrapper.and(group -> group.isNull(ApsNodeEntity::getNodeType)
                    .or()
                    .ne(ApsNodeEntity::getNodeType, ApsNodeEntity.NodeType.SUB_PROCESS.getValue()));
        }
        // 统一默认排序：序号升序、同号创建时间降序、同刻主键降序
        wrapper.orderByAsc(ApsNodeEntity::getSortOrder)
                .orderByDesc(ApsNodeEntity::getCreateTime, ApsNodeEntity::getId);
        return wrapper;
    }
}
