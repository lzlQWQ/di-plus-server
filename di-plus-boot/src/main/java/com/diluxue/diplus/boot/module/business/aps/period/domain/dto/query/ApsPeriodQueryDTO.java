package com.diluxue.diplus.boot.module.business.aps.period.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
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
 * 排产档案生产周期主档分页、候选选项、明细行、订单选方案与导出共用查询参数。
 *
 * <p>左侧主档按 {@code name}、来源流程 {@code orderType} 及 {@code disabledFlag} 筛选；
 * 右侧明细按 {@code periodId}、{@code nodeId}、{@code nodeName} 筛选；
 * 当 {@code forOrder = true} 时委托 {@code queryForOrder} 返回完整授权大货流程候选节点投影。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(
        resource = ApsPeriodEntity.RESOURCE,
        value = {
                "name",
                "workflowName:workflowId",
                "flexibleDays",
                "fabricWarningDays",
                "accessoryWarningDays",
                "expiryLeadDays",
                "disabledFlag",
                "createByName:createBy",
                "createTime",
                "updateByName:updateBy",
                "updateTime"
        }
)
public class ApsPeriodQueryDTO extends ExtensionQuery {

    /** 周期名称模糊筛选。 */
    @Schema(description = "周期名称")
    @Size(max = 160, groups = {Default.class, PageParam.Filter.class}, message = "周期名称最多 160 字符")
    private String name;

    /**
     * 来源流程适用订单类型精确筛选（0 订单流程、1 样板流程、2 面料生产订单流程）。
     *
     * @see ApsWorkflowEntity.OrderType
     */
    @Schema(description = "适用订单类型：0订单流程、1样板流程、2面料生产订单流程")
    @CheckEnum(value = ApsWorkflowEntity.OrderType.class, groups = {Default.class, PageParam.Filter.class}, message = "适用订单类型取值不合法")
    private Integer orderType;

    /**
     * 周期禁用状态精确筛选（0 启用、1 禁用）。
     *
     * @see ApsPeriodEntity.DisabledFlag
     */
    @Schema(description = "禁用状态：0启用、1禁用")
    @CheckEnum(value = ApsPeriodEntity.DisabledFlag.class, groups = {Default.class, PageParam.Filter.class}, message = "禁用状态取值不合法")
    private Integer disabledFlag;

    /** 下拉候选是否仅返回启用态生产周期（为 true 时限定 {@code disabledFlag = 0}）。 */
    @Schema(description = "是否仅返回启用态生产周期")
    private Boolean onlyEnabled;

    /** 目标生产周期主键 ID（明细行查询与导出接口绑定）。 */
    @Schema(description = "生产周期 ID")
    @SerializeAsString
    @Positive(groups = {Default.class, PageParam.Filter.class}, message = "生产周期 ID 必须为正数")
    private Long periodId;

    /** 右侧节点明细按生产节点主键精确筛选。 */
    @Schema(description = "生产节点 ID")
    @SerializeAsString
    @Positive(groups = {Default.class, PageParam.Filter.class}, message = "生产节点 ID 必须为正数")
    private Long nodeId;

    /** 右侧节点明细按生产节点名称模糊筛选。 */
    @Schema(description = "生产节点名称")
    @Size(max = 100, groups = {Default.class, PageParam.Filter.class}, message = "生产节点名称最多 100 字符")
    private String nodeName;

    /** 是否供生产订单选方案使用（为 true 时委托 {@code queryForOrder}，跳过分页和名称筛选）。 */
    @Schema(description = "是否供生产订单选方案使用")
    private Boolean forOrder;

    /**
     * 将本表基础筛选条件组装为单表 LambdaQueryWrapper，并附加默认稳定排序。
     *
     * <p>执行流程：步骤一 -> 绑定周期名称模糊与禁用状态精确条件 ->
     * 步骤二 -> 追加创建时间降序、主键降序稳定排序后返回。</p>
     *
     * @return 单表查询条件包装器
     */
    public LambdaQueryWrapper<ApsPeriodEntity> toWrapper() {
        // 去除首尾空白后的周期名称筛选关键词
        String trimmedName = StringUtils.stripToNull(this.name);
        // 构造单表 Lambda 查询包装器
        LambdaQueryWrapper<ApsPeriodEntity> wrapper = Wrappers.lambdaQuery(ApsPeriodEntity.class);
        if (trimmedName != null) {
            wrapper.like(ApsPeriodEntity::getName, trimmedName);
        }
        if (Boolean.TRUE.equals(this.onlyEnabled)) {
            wrapper.eq(ApsPeriodEntity::getDisabledFlag, ApsPeriodEntity.DisabledFlag.ENABLED.getValue());
        } else if (this.disabledFlag != null) {
            wrapper.eq(ApsPeriodEntity::getDisabledFlag, this.disabledFlag);
        }
        wrapper.orderByDesc(ApsPeriodEntity::getCreateTime, ApsPeriodEntity::getId);
        return wrapper;
    }
}
