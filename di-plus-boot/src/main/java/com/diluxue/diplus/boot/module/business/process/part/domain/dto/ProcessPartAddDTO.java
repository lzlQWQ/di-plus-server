package com.diluxue.diplus.boot.module.business.process.part.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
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
 * 部位档案新增请求参数。
 *
 * <p>仅 {@code partType} 与 {@code name} 为新建必填项（{@code requiredOnCreate = true}）；
 * {@code code} 留空自动发 PT 码；{@code status} 新建固定启用且仅经启停动作写入，不在此契约接收。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_PART, purpose = FieldResource.Purpose.CREATE)
public class ProcessPartAddDTO {
    /** 随本次创建在相同事务内按动态字段新增权逐项校验。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /**
     * 部位类型（1 裁床部位、2 工序部位、3 来料部位、5 整件部位；必填）。
     *
     * @see ProcessEnums.PartType
     */
    @Schema(description = "部位类型：1裁床部位、2工序部位、3来料部位、5整件部位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "部位类型不能为空")
    @CheckEnum(value = ProcessEnums.PartType.class, message = "部位类型取值不合法")
    private Integer partType;

    /** 上级部位 ID（留空或 0 表示顶级部位，须同部位类型）。 */
    @Schema(description = "上级部位 ID（0 或留空为顶级）")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "上级部位 ID 不能为负数")
    private Long parentId;

    /** 部位编码（留空自动发 PT 码并锁定）。 */
    @Schema(description = "部位编码（留空自动发 PT 码）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "部位编码最多 64 字符")
    private String code;

    /** 编码简称（最长 30 字符）。 */
    @Schema(description = "编码简称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 30, message = "编码简称最多 30 字符")
    private String shortCode;

    /** 部位名称（必填）。 */
    @Schema(description = "部位名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "部位名称不能为空")
    @Size(max = 100, message = "部位名称最多 100 字符")
    private String name;

    /** 英文名称。 */
    @Schema(description = "英文名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "英文名称最多 200 字符")
    private String nameEn;

    /** 繁体名称。 */
    @Schema(description = "繁体名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "繁体名称最多 200 字符")
    private String nameTw;

    /** 越南名称。 */
    @Schema(description = "越南名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "越南名称最多 200 字符")
    private String nameVi;

    /** 日本名称。 */
    @Schema(description = "日本名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "日本名称最多 200 字符")
    private String nameJa;

    /** 默认工序 ID（仅限启用态未删除工序，不反向写入 process_operation_part）。 */
    @Schema(description = "默认工序 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "默认工序 ID 必须为正数")
    private Long defaultOperationId;

    /**
     * 是否为辅料 BOM 默认部位（0 否、1 是；默认 0）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否为辅料BOM默认部位：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "是否为辅料BOM默认部位取值不合法")
    @Max(value = 1, message = "是否为辅料BOM默认部位取值不合法")
    private Integer isAccessoryBomPart;

    /**
     * 部位标识（1 数码印、2 素片）。
     *
     * @see ProcessEnums.PartIdentification
     */
    @Schema(description = "部位标识：1数码印、2素片")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(value = ProcessEnums.PartIdentification.class, message = "部位标识取值不合法")
    private Integer partIdentification;

    /** 同级排序号（留空取同类型同级最大排序号加 1）。 */
    @Schema(description = "排序号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "排序号不能小于 0")
    private Integer sortOrder;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 255, message = "备注最多 255 字符")
    private String remark;
}
