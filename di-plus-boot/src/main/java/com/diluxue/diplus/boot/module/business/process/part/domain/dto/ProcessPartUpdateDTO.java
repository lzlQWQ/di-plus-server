package com.diluxue.diplus.boot.module.business.process.part.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 部位档案编辑请求参数。
 *
 * <p>{@code partType} 不可变更、{@code status} 仅经启停动作写入，均不在此契约接收（提交将由字段请求拦截器拒绝）。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_PART, purpose = FieldResource.Purpose.UPDATE)
public class ProcessPartUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 部位主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "部位 ID 不能为空")
    @Positive(message = "部位 ID 必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /** 上级部位 ID（同类型树，0 表示顶级）。 */
    @Schema(description = "上级部位 ID（0 为顶级）")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(groups = FieldAccess.Update.class, message = "上级部位 ID 不能为负数")
    private Long parentId;

    /** 部位编码（按修改权编辑，改码后标记为手填）。 */
    @Schema(description = "部位编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "部位编码不能为空")
    @Size(groups = FieldAccess.Update.class, max = 64, message = "部位编码最多 64 字符")
    private String code;

    /** 编码简称。 */
    @Schema(description = "编码简称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 30, message = "编码简称最多 30 字符")
    private String shortCode;

    /** 部位名称。 */
    @Schema(description = "部位名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "部位名称不能为空")
    @Size(groups = FieldAccess.Update.class, max = 100, message = "部位名称最多 100 字符")
    private String name;

    /** 英文名称。 */
    @Schema(description = "英文名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 200, message = "英文名称最多 200 字符")
    private String nameEn;

    /** 繁体名称。 */
    @Schema(description = "繁体名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 200, message = "繁体名称最多 200 字符")
    private String nameTw;

    /** 越南名称。 */
    @Schema(description = "越南名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 200, message = "越南名称最多 200 字符")
    private String nameVi;

    /** 日本名称。 */
    @Schema(description = "日本名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 200, message = "日本名称最多 200 字符")
    private String nameJa;

    /** 默认工序 ID（仅新选校验启用，不反向写 process_operation_part）。 */
    @Schema(description = "默认工序 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "默认工序 ID 必须为正数")
    private Long defaultOperationId;

    /** 是否为辅料 BOM 默认部位。 */
    @Schema(description = "是否为辅料BOM默认部位：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否为辅料BOM默认部位取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否为辅料BOM默认部位取值不合法")
    private Integer isAccessoryBomPart;

    /**
     * 部位标识（1 数码印、2 素片）。
     *
     * @see ProcessEnums.PartIdentification
     */
    @Schema(description = "部位标识：1数码印、2素片")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ProcessEnums.PartIdentification.class, message = "部位标识取值不合法")
    private Integer partIdentification;

    /** 同级排序号。 */
    @Schema(description = "排序号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "排序号不能小于 0")
    private Integer sortOrder;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 255, message = "备注最多 255 字符")
    private String remark;
}
