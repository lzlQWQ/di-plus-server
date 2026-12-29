package com.diluxue.diplus.boot.module.business.aps.period.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 排产档案生产周期主档列表、详情、行结构、工作簿与订单选方案共用视图对象，
 * 定义 {@code apsPeriod} 完整字段权限目录。
 *
 * <p>包含 10 项主档可写字段（含 {@code rows}、{@code children} 两个明细父组）与 4 项只读审计字段；
 * 来源流程名称/适用订单类型与款号分类名称跨资源复用原字段查看权，不重复定义权限项。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@FieldResource(value = ApsPeriodEntity.RESOURCE, name = "生产周期", purpose = FieldResource.Purpose.OUTPUT)
public class ApsPeriodVO implements UserService.AuditRow, PageDesignService.Row {

    /** 生产周期雪花主键 ID（定位属性，不单独授权）。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 生产周期乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 来源生产流程乐观锁版本号（用于周期行保存防流程结构并发冲突及订单预览版本依据）。 */
    @Schema(description = "来源生产流程版本号")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer workflowVersion;

    /** 已授权主档动态字段值映射。 */
    @Schema(description = "动态字段值")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 周期名称（必填，公司内唯一）。 */
    @Schema(description = "周期名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "周期名称", editable = true, order = 1)
    private String name;

    /** 关联生产流程主键 ID。 */
    @Schema(description = "生产流程 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产流程", editable = true, order = 2)
    private Long workflowId;

    /** 来源生产流程名称回显（跨资源复用 {@code apsWorkflow.name} 查看权，服务层同步核对来源范围）。 */
    @Schema(description = "生产流程名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE, value = "name")
    private String workflowName;

    /**
     * 来源流程适用订单类型回显（跨资源复用 {@code apsWorkflow.orderType} 查看权）。
     *
     * @see ApsWorkflowEntity.OrderType
     */
    @Schema(description = "适用订单类型：0订单流程、1样板流程、2面料生产订单流程")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsWorkflowEntity.RESOURCE, value = "orderType")
    private Integer orderType;

    /** 机动周期天数（非负整数）。 */
    @Schema(description = "机动周期天数")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "机动期", editable = true, order = 3)
    private Integer flexibleDays;

    /** 面料入库预警天数。 */
    @Schema(description = "面料入库预警天数")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面料入库预警周期", editable = true, order = 4)
    private Integer fabricWarningDays;

    /** 辅料入库预警天数。 */
    @Schema(description = "辅料入库预警天数")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "辅料入库预警周期", editable = true, order = 5)
    private Integer accessoryWarningDays;

    /** 适用款号分类主键 ID 列表（仅返回当前用户可见范围内的分类主键）。 */
    @Schema(description = "款号分类 ID 列表")
    @SerializeElementsAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号分类", editable = true, order = 6)
    private List<Long> categoryIds;

    /** 适用款号分类名称回显列表（跨资源复用 {@code productCategory.name} 查看权）。 */
    @Schema(description = "款号分类名称列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ApsPeriodEntity.RESOURCE_PRODUCT_CATEGORY, value = "name")
    private List<String> categoryNames;

    /** 到期提前/临期天数。 */
    @Schema(description = "临期天数")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "临期天数", editable = true, order = 7)
    private Integer expiryLeadDays;

    /**
     * 禁用状态（0 启用、1 禁用；仅限专用启禁用操作修改）。
     *
     * @see ApsPeriodEntity.DisabledFlag
     */
    @Schema(description = "禁用状态：0启用、1禁用")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "禁用状态", editable = true, order = 8)
    private Integer disabledFlag;

    /** 周期明细行列表（定义 {@code apsPeriod.rows} 父组权限）。 */
    @Schema(description = "周期节点明细列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "周期明细", editable = true, order = 9)
    private List<ApsPeriodRowVO> rows;

    /** 周期子节点平铺列表（定义 {@code apsPeriod.children} 父组权限并供明细工作簿直接读取）。 */
    @Schema(description = "周期子节点平铺列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "周期子节点", editable = true, order = 10)
    private List<ApsPeriodRowVO.Child> children;

    /** 创建人 ID（仅超级管理员详情且有查看权时保留，普通视图由 {@code UserService.fillAuditNames} 清除）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 11)
    private Long createBy;

    /** 创建人姓名（映射 {@code createBy} 只读查看权）。 */
    @Schema(description = "创建人姓名")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（只读审计字段）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 12)
    private LocalDateTime createTime;

    /** 更新人 ID（仅超级管理员详情且有查看权时保留）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 13)
    private Long updateBy;

    /** 更新人姓名（映射 {@code updateBy} 只读查看权）。 */
    @Schema(description = "更新人姓名")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（只读审计字段）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 14)
    private LocalDateTime updateTime;
}
