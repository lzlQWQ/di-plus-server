package com.diluxue.diplus.boot.module.business.aps.period.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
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
 * 排产档案生产周期新增请求参数。
 *
 * <p>{@code name} 与 {@code workflowId} 标记 {@code requiredOnCreate = true}；
 * 新建时可携带来源流程版本 {@code workflowVersion}、初始适用款号分类 {@code categoryIds}、
 * 初始化行覆盖参数 {@code rows} 与主档动态字段 {@code extensions}，禁用状态固定初始化为启用（0）不开放提交。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@FieldResource(value = ApsPeriodEntity.RESOURCE, purpose = FieldResource.Purpose.CREATE)
public class ApsPeriodAddDTO {

    /** 随新建同事务保存的主档动态字段值映射（审计忽略原文）。 */
    @Schema(description = "动态字段值")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 可选页面设计发布版本（传入时服务端共享锁核验与当前发布版本一致）。 */
    @Schema(description = "页面设计发布版本")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Min(value = 0, message = "页面设计版本不合法")
    private Integer designRevision;

    /** 可选来源生产流程版本号（传入时在锁流程后核验一致，防止流程并发变动）。 */
    @Schema(description = "来源生产流程版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @PositiveOrZero(message = "来源流程版本号不能小于 0")
    private Integer workflowVersion;

    /** 周期名称（必填，公司内未删除记录唯一）。 */
    @Schema(description = "周期名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "周期名称不能为空")
    @Size(max = 160, message = "周期名称最多 160 字符")
    private String name;

    /** 关联生产流程主键 ID（必填，仅允许含主排产节点的流程）。 */
    @Schema(description = "生产流程 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "生产流程不能为空")
    @Positive(message = "生产流程 ID 必须为正数")
    private Long workflowId;

    /** 机动周期天数（非负整数，默认 0）。 */
    @Schema(description = "机动周期天数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "机动期不能小于 0")
    private Integer flexibleDays;

    /** 面料入库预警天数（非负整数，可空）。 */
    @Schema(description = "面料入库预警天数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "面料入库预警天数不能小于 0")
    private Integer fabricWarningDays;

    /** 辅料入库预警天数（非负整数，可空）。 */
    @Schema(description = "辅料入库预警天数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "辅料入库预警天数不能小于 0")
    private Integer accessoryWarningDays;

    /** 到期提前/临期天数（非负整数，可空）。 */
    @Schema(description = "临期天数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "临期天数不能小于 0")
    private Integer expiryLeadDays;

    /** 初始适用款号分类主键 ID 列表（多选，仅允许当前用户可见范围内的有效分类）。 */
    @Schema(description = "适用款号分类 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = ApsPeriodEntity.MAX_BATCH_SIZE, message = "适用款号分类最多选择 200 项")
    private List<@NotNull(message = "款号分类 ID 不能为空") @Positive(message = "款号分类 ID 必须为正数") Long> categoryIds;

    /** 可选初始化节点参数覆盖列表（省略时按流程全量行自动套用默认 0/1/0、类型 7 并行及子项默认勾选 0/0/0）。 */
    @Schema(description = "初始化周期节点参数列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = ApsPeriodEntity.MAX_BATCH_SIZE, message = "初始化节点参数最多提交 200 项")
    @Valid
    private List<@NotNull(message = "周期节点参数不能为空") ApsPeriodRowDTO> rows;
}
