package com.diluxue.diplus.boot.module.business.process.operation.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 工序档案新增请求参数。
 *
 * <p>仅 {@code categoryId}、{@code groupId}、{@code name} 为新建必填项（{@code requiredOnCreate = true}）；
 * {@code code} 留空自动发 PO 码；{@code operationPrice} 由服务端只读计算、{@code status} 仅经启停动作写入，均不在此契约接收。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_OPERATION, purpose = FieldResource.Purpose.CREATE)
public class ProcessOperationAddDTO {
    /** 随本次创建在相同事务内按动态字段新增权逐项校验。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 所属工序分类 ID（必填）。 */
    @Schema(description = "所属工序分类 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "所属工序分类不能为空")
    @Positive(message = "所属工序分类 ID 必须为正数")
    private Long categoryId;

    /** 所属工序组 ID（必填）。 */
    @Schema(description = "所属工序组 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "所属工序组不能为空")
    @Positive(message = "所属工序组 ID 必须为正数")
    private Long groupId;

    /** 工序编码（留空自动发 PO 码并锁定）。 */
    @Schema(description = "工序编码（留空自动发 PO 码）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "工序编码最多 64 字符")
    private String code;

    /** 工序名称（必填）。 */
    @Schema(description = "工序名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "工序名称不能为空")
    @Size(max = 200, message = "工序名称最多 200 字符")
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

    /** 工序代码。 */
    @Schema(description = "工序代码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "工序代码最多 50 字符")
    private String operationMark;

    /** 关联部位有序 ID 列表（新建仅允许启用态未删除部位）。 */
    @Schema(description = "关联部位 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<@NotNull(message = "部位 ID 不能为空") @Positive(message = "部位 ID 必须为正数") Long> partIds;

    /** 基准单价（非负，最多 6 位整数、4 位小数）。 */
    @Schema(description = "基准单价")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0", message = "基准单价不能小于 0")
    @Digits(integer = 6, fraction = 4, message = "基准单价最多 6 位整数和 4 位小数")
    private BigDecimal benchmarkPrice;

    /** 工价（非负，最多 6 位整数、4 位小数）。 */
    @Schema(description = "工价")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0", message = "工价不能小于 0")
    @Digits(integer = 6, fraction = 4, message = "工价最多 6 位整数和 4 位小数")
    private BigDecimal price;

    /** 打单价（非负，最多 8 位整数、2 位小数）。 */
    @Schema(description = "打单价")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0", message = "打单价不能小于 0")
    @Digits(integer = 8, fraction = 2, message = "打单价最多 8 位整数和 2 位小数")
    private BigDecimal dozenPrice;

    /** 工时（非负，最多 8 位整数、6 位小数）。 */
    @Schema(description = "工时")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0", message = "工时不能小于 0")
    @Digits(integer = 8, fraction = 6, message = "工时最多 8 位整数和 6 位小数")
    private BigDecimal workHours;

    /**
     * 工价录入方式（0 调整幅度、1 录入单价、2 调整比例、3 倍率；默认 1）。
     *
     * @see ProcessEnums.InputPriceType
     */
    @Schema(description = "工价录入方式：0调整幅度、1录入单价、2调整比例、3倍率")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(value = ProcessEnums.InputPriceType.class, message = "工价录入方式取值不合法")
    private Integer inputPriceType;

    /** 工艺指示。 */
    @Schema(description = "工艺指示")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "工艺指示最多 500 字符")
    private String craft;

    /** 工艺指示（英文）。 */
    @Schema(description = "工艺指示（英文）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "英文工艺指示最多 500 字符")
    private String craftEn;

    /** 工艺描述。 */
    @Schema(description = "工艺描述")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "工艺描述最多 200 字符")
    private String processDesc;

    /** 前置工序 ID。 */
    @Schema(description = "前置工序 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "前置工序 ID 必须为正数")
    private Long preOperationId;

    /**
     * 交接点（3 车缝、4 外发加工、5 尾部）。
     *
     * @see ProcessEnums.OperationSendType
     */
    @Schema(description = "交接点：3车缝、4外发加工、5尾部")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(value = ProcessEnums.OperationSendType.class, message = "交接点取值不合法")
    private Integer sendType;

    /**
     * 分组完工（zj/zt/wc/bz）。
     *
     * @see ProcessEnums.GroupCompletion
     */
    @Schema(description = "分组完工：zj专机、zt整烫、wc尾查、bz包装")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(value = ProcessEnums.GroupCompletion.class, message = "分组完工取值不合法")
    private String groupCompletion;

    /**
     * 数量来源（0 版单裤筒数量）。
     *
     * @see ProcessEnums.QtySource
     */
    @Schema(description = "数量来源：0版单裤筒数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(value = ProcessEnums.QtySource.class, message = "数量来源取值不合法")
    private Integer qtySource;

    /** 止口（非负，最多 8 位整数、2 位小数）。 */
    @Schema(description = "止口")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0", message = "止口不能小于 0")
    @Digits(integer = 8, fraction = 2, message = "止口最多 8 位整数和 2 位小数")
    private BigDecimal seamAllowance;

    /** 用针（非负整数）。 */
    @Schema(description = "用针")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "用针不能小于 0")
    private Integer usingNeedle;

    /** 针数。 */
    @Schema(description = "针数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "针数最多 50 字符")
    private String needleCount;

    /** 面线/底线。 */
    @Schema(description = "面线/底线")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "面线/底线最多 50 字符")
    private String upperBottomThread;

    /** 组末工序（默认 0）。 */
    @Schema(description = "组末工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "组末工序取值不合法")
    @Max(value = 1, message = "组末工序取值不合法")
    private Integer isGroupLast;

    /** 检验工序（默认 0）。 */
    @Schema(description = "检验工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "检验工序取值不合法")
    @Max(value = 1, message = "检验工序取值不合法")
    private Integer isInspect;

    /** 整床完工（默认 0）。 */
    @Schema(description = "整床完工：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "整床完工取值不合法")
    @Max(value = 1, message = "整床完工取值不合法")
    private Integer isWholeBedComplete;

    /** 整单完工（默认 0）。 */
    @Schema(description = "整单完工：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "整单完工取值不合法")
    @Max(value = 1, message = "整单完工取值不合法")
    private Integer isWholeOrderComplete;

    /** 裁剪工序（默认 0）。 */
    @Schema(description = "裁剪工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "裁剪工序取值不合法")
    @Max(value = 1, message = "裁剪工序取值不合法")
    private Integer isCut;

    /** 关键工序（默认 0）。 */
    @Schema(description = "关键工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "关键工序取值不合法")
    @Max(value = 1, message = "关键工序取值不合法")
    private Integer isKeyOperation;

    /** 最末工序（默认 0）。 */
    @Schema(description = "最末工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "最末工序取值不合法")
    @Max(value = 1, message = "最末工序取值不合法")
    private Integer isFinalOperation;

    /** 线外工序（默认 0）。 */
    @Schema(description = "线外工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "线外工序取值不合法")
    @Max(value = 1, message = "线外工序取值不合法")
    private Integer isOffline;

    /** 配套裁剪（默认 0）。 */
    @Schema(description = "配套裁剪：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "配套裁剪取值不合法")
    @Max(value = 1, message = "配套裁剪取值不合法")
    private Integer isMatchingCut;

    /** 默认工序（默认 1）。 */
    @Schema(description = "默认工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "默认工序取值不合法")
    @Max(value = 1, message = "默认工序取值不合法")
    private Integer isDefaultOperation;

    /** 织造工序（默认 0）。 */
    @Schema(description = "织造工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "织造工序取值不合法")
    @Max(value = 1, message = "织造工序取值不合法")
    private Integer isKnitting;

    /** 大包工序（默认 0）。 */
    @Schema(description = "大包工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "大包工序取值不合法")
    @Max(value = 1, message = "大包工序取值不合法")
    private Integer isBigPackage;

    /** 上线工序（默认 0）。 */
    @Schema(description = "上线工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "上线工序取值不合法")
    @Max(value = 1, message = "上线工序取值不合法")
    private Integer isOnline;

    /** 编辑单价（默认 1）。 */
    @Schema(description = "编辑单价：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "编辑单价取值不合法")
    @Max(value = 1, message = "编辑单价取值不合法")
    private Integer isEditPrice;

    /** 是否 GST 下发（默认 0）。 */
    @Schema(description = "是否 GST 下发：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "是否 GST 下发取值不合法")
    @Max(value = 1, message = "是否 GST 下发取值不合法")
    private Integer isGstIssued;

    /** 是否有视频（默认 0）。 */
    @Schema(description = "是否有视频：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "是否有视频取值不合法")
    @Max(value = 1, message = "是否有视频取值不合法")
    private Integer hasVideo;

    /** 特殊工序（默认 0）。 */
    @Schema(description = "特殊工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "特殊工序取值不合法")
    @Max(value = 1, message = "特殊工序取值不合法")
    private Integer isSpecial;

    /** 生成面料出库单（默认 0）。 */
    @Schema(description = "生成面料出库单：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "生成面料出库单取值不合法")
    @Max(value = 1, message = "生成面料出库单取值不合法")
    private Integer isGenerateFabricOut;

    /** 分类内排序号（留空自动取所属分类最大排序号加 1）。 */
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
