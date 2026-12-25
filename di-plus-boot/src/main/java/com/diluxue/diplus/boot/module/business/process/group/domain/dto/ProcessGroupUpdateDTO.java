package com.diluxue.diplus.boot.module.business.process.group.domain.dto;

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
 * 工序组档案编辑请求参数。
 *
 * <p>{@code id} 与 {@code version} 归属默认校验组；其余 13 项可改业务属性归属 {@link FieldAccess.Update} 校验组，
 * 在锁行后经 {@code fieldAccess.merge(original, input)} 合并并仅提交实际变化的字段。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_GROUP, purpose = FieldResource.Purpose.UPDATE)
public class ProcessGroupUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 工序组主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "工序组 ID 不能为空")
    @Positive(message = "工序组 ID 必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /** 工序组编码（自动编码锁定不可修改，手填编码显式提交时不可清空）。 */
    @Schema(description = "工序组编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "工序组编码不能为空")
    @Size(groups = FieldAccess.Update.class, max = 64, message = "工序组编码最多 64 字符")
    private String code;

    /** 工序组名称（显式提交时不可清空）。 */
    @Schema(description = "工序组名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "工序组名称不能为空")
    @Size(groups = FieldAccess.Update.class, max = 100, message = "工序组名称最多 100 字符")
    private String name;

    /** 英文名称。 */
    @Schema(description = "英文名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "英文名称最多 100 字符")
    private String nameEn;

    /** 繁体名称。 */
    @Schema(description = "繁体名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "繁体名称最多 100 字符")
    private String nameTw;

    /** 越南名称。 */
    @Schema(description = "越南名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "越南名称最多 100 字符")
    private String nameVi;

    /** 日本名称。 */
    @Schema(description = "日本名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "日本名称最多 100 字符")
    private String nameJa;

    /**
     * 工序组类型（1 裁剪、2 车缝、3 尾部；不含洗水）。
     *
     * @see ProcessEnums.GroupType
     */
    @Schema(description = "工序组类型：1裁剪、2车缝、3尾部")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ProcessEnums.GroupType.class, message = "工序组类型取值不合法")
    private Integer type;

    /** 排序号。 */
    @Schema(description = "排序号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "排序号不能小于 0")
    private Integer sortOrder;

    /**
     * 是否吊挂（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否吊挂：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否吊挂取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否吊挂取值不合法")
    private Integer isHanging;

    /**
     * 默认工序组默认工序（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "默认工序组默认工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "默认工序组默认工序取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "默认工序组默认工序取值不合法")
    private Integer isDefaultGroupDefaultOp;

    /**
     * 物流点（0 模板、1 零部件、2 充绒、3 无线外、4 压标、5 组装）。
     *
     * @see ProcessEnums.LogisticsPoint
     */
    @Schema(description = "物流点：0模板、1零部件、2充绒、3无线外、4压标、5组装")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ProcessEnums.LogisticsPoint.class, message = "物流点取值不合法")
    private Integer logisticsPoint;

    /**
     * 是否产量计划车缝价（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否产量计划车缝价：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否产量计划车缝价取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否产量计划车缝价取值不合法")
    private Integer isSewingPrice;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 255, message = "备注最多 255 字符")
    private String remark;
}
