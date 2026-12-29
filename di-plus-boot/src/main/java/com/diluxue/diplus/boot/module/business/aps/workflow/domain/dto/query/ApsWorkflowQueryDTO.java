package com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 排产档案生产流程主档分页、候选选项、流程行与推算共用查询参数。
 *
 * <p>左侧主档按 {@code name} 模糊与 {@code orderType} 精确筛选；下拉候选可通过 {@code requireMainRow}
 * 仅返回包含主排产节点的流程（供生产周期引用）；右侧流程节点明细按 {@code workflowId} 与 {@code nodeId} 筛选，
 * 推算设置按 {@code workflowId}、{@code startType} 与 {@code startRowId} 筛选。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(
        resource = ApsWorkflowEntity.RESOURCE,
        value = {
                "name",
                "orderType",
                "reverseDateType",
                "startDateCalc",
                "orderClass",
                "billTag",
                "reportType",
                "forwardDateType",
                "delayDayType",
                "createByName:createBy",
                "createTime",
                "updateByName:updateBy",
                "updateTime"
        }
)
public class ApsWorkflowQueryDTO extends ExtensionQuery {

    /** 流程名称模糊筛选。 */
    @Schema(description = "流程名称")
    @Size(max = 255, groups = {Default.class, PageParam.Filter.class}, message = "流程名称最多 255 字符")
    private String name;

    /**
     * 适用订单类型精确筛选（0 订单流程、1 样板流程、2 面料生产订单流程）。
     *
     * @see ApsWorkflowEntity.OrderType
     */
    @Schema(description = "适用订单类型：0订单流程、1样板流程、2面料生产订单流程")
    @CheckEnum(value = ApsWorkflowEntity.OrderType.class, groups = {Default.class, PageParam.Filter.class}, message = "适用订单类型取值不合法")
    private Integer orderType;

    /** 下拉候选是否要求流程已配置主排产节点（供生产周期建档筛选）。 */
    @Schema(description = "是否仅返回含主排产节点的流程")
    private Boolean requireMainRow;

    /** 目标生产流程主键 ID（明细行、推算及导出接口绑定）。 */
    @Schema(description = "生产流程 ID")
    @SerializeAsString
    @Positive(groups = {Default.class, PageParam.Filter.class}, message = "生产流程 ID 必须为正数")
    private Long workflowId;

    /** 右侧节点明细按生产节点主键精确筛选。 */
    @Schema(description = "生产节点 ID")
    @SerializeAsString
    @Positive(groups = {Default.class, PageParam.Filter.class}, message = "生产节点 ID 必须为正数")
    private Long nodeId;

    /** 右侧节点明细按生产节点名称模糊筛选。 */
    @Schema(description = "生产节点名称")
    @Size(max = 100, groups = {Default.class, PageParam.Filter.class}, message = "生产节点名称最多 100 字符")
    private String nodeName;

    /**
     * 推算查询起点类别筛选（1 流程行、2 开单日期、3 倒排基准日期）。
     *
     * @see ApsWorkflowEntity.CalcStartType
     */
    @Schema(description = "推算起点类别：1流程节点、2开单日期、3倒排基准日期")
    @CheckEnum(value = ApsWorkflowEntity.CalcStartType.class, groups = {Default.class, PageParam.Filter.class}, message = "推算起点类别取值不合法")
    private Integer startType;

    /** 推算查询起点流程行主键 ID（{@code startType=1} 时生效）。 */
    @Schema(description = "推算起点流程行 ID")
    @SerializeAsString
    @Positive(groups = {Default.class, PageParam.Filter.class}, message = "推算起点流程行 ID 必须为正数")
    private Long startRowId;

    /**
     * 将本表基础筛选条件组装为单表 LambdaQueryWrapper，并附加默认稳定排序。
     *
     * <p>执行流程：步骤一 -> 绑定名称模糊与订单类型精确筛选条件 ->
     * 步骤二 -> 追加创建时间降序、主键降序稳定排序后返回。</p>
     *
     * @return 单表查询条件包装器
     */
    public LambdaQueryWrapper<ApsWorkflowEntity> toWrapper() {
        String trimmedName = StringUtils.stripToNull(this.name);
        LambdaQueryWrapper<ApsWorkflowEntity> wrapper = Wrappers.lambdaQuery(ApsWorkflowEntity.class);
        if (trimmedName != null) {
            wrapper.like(ApsWorkflowEntity::getName, trimmedName);
        }
        if (this.orderType != null) {
            wrapper.eq(ApsWorkflowEntity::getOrderType, this.orderType);
        }
        wrapper.orderByDesc(ApsWorkflowEntity::getCreateTime, ApsWorkflowEntity::getId);
        return wrapper;
    }
}
