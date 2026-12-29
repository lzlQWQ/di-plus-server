package com.diluxue.diplus.boot.module.business.process.operation.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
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
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 工序档案编辑请求参数。
 *
 * <p>{@code id} 与 {@code version} 归属默认校验组；其余 46 项可由表单修改的业务属性归属 {@link FieldAccess.Update} 校验组；
 * {@code operationPrice} 为服务端只读计算列、{@code status} 仅经启停专用动作写入，均不在此契约接收。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_OPERATION, purpose = FieldResource.Purpose.UPDATE)
public class ProcessOperationUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 工序主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "工序 ID 不能为空")
    @Positive(message = "工序 ID 必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /** 所属工序分类 ID。 */
    @Schema(description = "所属工序分类 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class, message = "所属工序分类不能为空")
    @Positive(groups = FieldAccess.Update.class, message = "所属工序分类 ID 必须为正数")
    private Long categoryId;

    /** 所属工序组 ID。 */
    @Schema(description = "所属工序组 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class, message = "所属工序组不能为空")
    @Positive(groups = FieldAccess.Update.class, message = "所属工序组 ID 必须为正数")
    private Long groupId;

    /** 工序编码（按修改权编辑，改码后标记为手填）。 */
    @Schema(description = "工序编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "工序编码不能为空")
    @Size(groups = FieldAccess.Update.class, max = 64, message = "工序编码最多 64 字符")
    private String code;

    /** 工序名称。 */
    @Schema(description = "工序名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "工序名称不能为空")
    @Size(groups = FieldAccess.Update.class, max = 200, message = "工序名称最多 200 字符")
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

    /** 工序代码。 */
    @Schema(description = "工序代码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 50, message = "工序代码最多 50 字符")
    private String operationMark;

    /** 关联部位有序 ID 列表。 */
    @Schema(description = "关联部位 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<@NotNull(groups = FieldAccess.Update.class, message = "部位 ID 不能为空")
            @Positive(groups = FieldAccess.Update.class, message = "部位 ID 必须为正数") Long> partIds;

    /** 基准单价。 */
    @Schema(description = "基准单价")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "基准单价不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 6, fraction = 4, message = "基准单价最多 6 位整数和 4 位小数")
    private BigDecimal benchmarkPrice;

    /** 工价。 */
    @Schema(description = "工价")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "工价不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 6, fraction = 4, message = "工价最多 6 位整数和 4 位小数")
    private BigDecimal price;

    /** 打单价。 */
    @Schema(description = "打单价")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "打单价不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 8, fraction = 2, message = "打单价最多 8 位整数和 2 位小数")
    private BigDecimal dozenPrice;

    /** 工时。 */
    @Schema(description = "工时")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "工时不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 8, fraction = 6, message = "工时最多 8 位整数和 6 位小数")
    private BigDecimal workHours;

    /**
     * 工价录入方式。
     *
     * @see ProcessEnums.InputPriceType
     */
    @Schema(description = "工价录入方式：0调整幅度、1录入单价、2调整比例、3倍率")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ProcessEnums.InputPriceType.class, message = "工价录入方式取值不合法")
    private Integer inputPriceType;

    /** 工艺指示。 */
    @Schema(description = "工艺指示")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "工艺指示最多 500 字符")
    private String craft;

    /** 工艺指示（英文）。 */
    @Schema(description = "工艺指示（英文）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "英文工艺指示最多 500 字符")
    private String craftEn;

    /** 工艺描述。 */
    @Schema(description = "工艺描述")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 200, message = "工艺描述最多 200 字符")
    private String processDesc;

    /** 前置工序 ID。 */
    @Schema(description = "前置工序 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "前置工序 ID 必须为正数")
    private Long preOperationId;

    /**
     * 交接点（3 车缝、4 外发加工、5 尾部）。
     *
     * @see ProcessEnums.OperationSendType
     */
    @Schema(description = "交接点：3车缝、4外发加工、5尾部")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ProcessEnums.OperationSendType.class, message = "交接点取值不合法")
    private Integer sendType;

    /**
     * 分组完工（zj/zt/wc/bz）。
     *
     * @see ProcessEnums.GroupCompletion
     */
    @Schema(description = "分组完工：zj专机、zt整烫、wc尾查、bz包装")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ProcessEnums.GroupCompletion.class, message = "分组完工取值不合法")
    private String groupCompletion;

    /**
     * 数量来源（0 版单裤筒数量）。
     *
     * @see ProcessEnums.QtySource
     */
    @Schema(description = "数量来源：0版单裤筒数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ProcessEnums.QtySource.class, message = "数量来源取值不合法")
    private Integer qtySource;

    /** 止口。 */
    @Schema(description = "止口")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "止口不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 8, fraction = 2, message = "止口最多 8 位整数和 2 位小数")
    private BigDecimal seamAllowance;

    /** 用针。 */
    @Schema(description = "用针")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "用针不能小于 0")
    private Integer usingNeedle;

    /** 针数。 */
    @Schema(description = "针数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 50, message = "针数最多 50 字符")
    private String needleCount;

    /** 面线/底线。 */
    @Schema(description = "面线/底线")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 50, message = "面线/底线最多 50 字符")
    private String upperBottomThread;

    /** 组末工序。 */
    @Schema(description = "组末工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "组末工序取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "组末工序取值不合法")
    private Integer isGroupLast;

    /** 检验工序。 */
    @Schema(description = "检验工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "检验工序取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "检验工序取值不合法")
    private Integer isInspect;

    /** 整床完工。 */
    @Schema(description = "整床完工：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "整床完工取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "整床完工取值不合法")
    private Integer isWholeBedComplete;

    /** 整单完工。 */
    @Schema(description = "整单完工：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "整单完工取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "整单完工取值不合法")
    private Integer isWholeOrderComplete;

    /** 裁剪工序。 */
    @Schema(description = "裁剪工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "裁剪工序取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "裁剪工序取值不合法")
    private Integer isCut;

    /** 关键工序。 */
    @Schema(description = "关键工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "关键工序取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "关键工序取值不合法")
    private Integer isKeyOperation;

    /** 最末工序。 */
    @Schema(description = "最末工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "最末工序取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "最末工序取值不合法")
    private Integer isFinalOperation;

    /** 线外工序。 */
    @Schema(description = "线外工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "线外工序取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "线外工序取值不合法")
    private Integer isOffline;

    /** 配套裁剪。 */
    @Schema(description = "配套裁剪：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "配套裁剪取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "配套裁剪取值不合法")
    private Integer isMatchingCut;

    /** 默认工序。 */
    @Schema(description = "默认工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "默认工序取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "默认工序取值不合法")
    private Integer isDefaultOperation;

    /** 织造工序。 */
    @Schema(description = "织造工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "织造工序取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "织造工序取值不合法")
    private Integer isKnitting;

    /** 大包工序。 */
    @Schema(description = "大包工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "大包工序取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "大包工序取值不合法")
    private Integer isBigPackage;

    /** 上线工序。 */
    @Schema(description = "上线工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "上线工序取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "上线工序取值不合法")
    private Integer isOnline;

    /** 编辑单价。 */
    @Schema(description = "编辑单价：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "编辑单价取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "编辑单价取值不合法")
    private Integer isEditPrice;

    /** 是否 GST 下发。 */
    @Schema(description = "是否 GST 下发：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否 GST 下发取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否 GST 下发取值不合法")
    private Integer isGstIssued;

    /** 是否有视频。 */
    @Schema(description = "是否有视频：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否有视频取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否有视频取值不合法")
    private Integer hasVideo;

    /** 特殊工序。 */
    @Schema(description = "特殊工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "特殊工序取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "特殊工序取值不合法")
    private Integer isSpecial;

    /** 生成面料出库单。 */
    @Schema(description = "生成面料出库单：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "生成面料出库单取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "生成面料出库单取值不合法")
    private Integer isGenerateFabricOut;

    /** 分类内排序号。 */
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
