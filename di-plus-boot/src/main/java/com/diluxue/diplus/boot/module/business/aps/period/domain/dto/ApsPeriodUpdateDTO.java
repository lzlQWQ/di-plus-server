package com.diluxue.diplus.boot.module.business.aps.period.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 排产档案生产周期主档编辑请求参数。
 *
 * <p>{@code id} 与 {@code version} 归属默认校验组；受控业务属性归属 {@link FieldAccess.Update} 校验组，
 * 款号分类按增删差异 {@code addedCategoryIds}/{@code removedCategoryIds} 提交以保护未提交及受限关系；
 * 禁用状态不在普通编辑接口开放，仅由专用启禁用端点维护。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@FieldResource(value = ApsPeriodEntity.RESOURCE, purpose = FieldResource.Purpose.UPDATE)
public class ApsPeriodUpdateDTO {

    /** 动态字段增量补丁（省略保留原值，空数组清空，审计忽略原文）。 */
    @Schema(description = "动态字段值")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 可选页面设计发布版本（传入时服务端共享锁核验）。 */
    @Schema(description = "页面设计发布版本")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Min(value = 0, message = "页面设计版本不合法")
    private Integer designRevision;

    /** 生产周期主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "生产周期 ID 不能为空")
    @Positive(message = "生产周期 ID 必须为正数")
    private Long id;

    /** 生产周期乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /** 可选来源生产流程版本号（更换流程时用于核对新流程版本）。 */
    @Schema(description = "来源生产流程版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @PositiveOrZero(message = "来源流程版本号不能小于 0")
    private Integer workflowVersion;

    /** 周期名称（显式提交时不可为空）。 */
    @Schema(description = "周期名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "周期名称不能为空")
    @Size(groups = FieldAccess.Update.class, max = 160, message = "周期名称最多 160 字符")
    private String name;

    /** 关联生产流程主键 ID（存在已有参数配置或订单绑定引用时禁止更换）。 */
    @Schema(description = "生产流程 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class, message = "生产流程不能为空")
    @Positive(groups = FieldAccess.Update.class, message = "生产流程 ID 必须为正数")
    private Long workflowId;

    /** 机动周期天数（非负整数）。 */
    @Schema(description = "机动周期天数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "机动期不能小于 0")
    private Integer flexibleDays;

    /** 面料入库预警天数（非负整数，显式传 null 可清空）。 */
    @Schema(description = "面料入库预警天数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "面料入库预警天数不能小于 0")
    private Integer fabricWarningDays;

    /** 辅料入库预警天数（非负整数，显式传 null 可清空）。 */
    @Schema(description = "辅料入库预警天数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "辅料入库预警天数不能小于 0")
    private Integer accessoryWarningDays;

    /** 到期提前/临期天数（非负整数，显式传 null 可清空）。 */
    @Schema(description = "临期天数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "临期天数不能小于 0")
    private Integer expiryLeadDays;

    /** 本次新增关联的款号分类 ID 列表（映射 {@code apsPeriod.categoryIds}，与移除列表互斥）。 */
    @Schema(description = "新增款号分类 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryIds")
    @Size(groups = FieldAccess.Update.class, max = ApsPeriodEntity.MAX_BATCH_SIZE, message = "单次最多新增 200 项款号分类")
    private List<@NotNull(groups = FieldAccess.Update.class, message = "款号分类 ID 不能为空")
            @Positive(groups = FieldAccess.Update.class, message = "款号分类 ID 必须为正数") Long> addedCategoryIds;

    /** 本次明确移除的款号分类 ID 列表（映射 {@code apsPeriod.categoryIds}，未列及受限既有分类保留）。 */
    @Schema(description = "移除款号分类 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryIds")
    @Size(groups = FieldAccess.Update.class, max = ApsPeriodEntity.MAX_BATCH_SIZE, message = "单次最多移除 200 项款号分类")
    private List<@NotNull(groups = FieldAccess.Update.class, message = "款号分类 ID 不能为空")
            @Positive(groups = FieldAccess.Update.class, message = "款号分类 ID 必须为正数") Long> removedCategoryIds;
}
