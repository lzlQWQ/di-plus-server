package com.diluxue.diplus.boot.module.business.material.control.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.material.control.constant.MaterialOverageControlEnums;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 物料超数控制主输出视图对象，定义 {@code materialControl} 完整字段权限目录。
 *
 * <p>包含 15 项可授予查看与修改的业务字段、7 项仅可授予查看的审核与审计字段；
 * 具体物料关联的编码/名称在服务层按面料（{@code materialItem} / 201 范围）与辅料（{@code materialAccessory} / 202 范围）
 * 独立校验，越界或无权行隐藏受限编码/名称并标记 {@code materialReadonly = true}。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL, name = "物料超数控制", purpose = FieldResource.Purpose.OUTPUT)
public class MaterialOverageControlVO implements UserService.AuditRow {

    /** 规则主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "规则主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号（不单独受字段权限控制）。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /**
     * 控制主体编码：1 供应商、2 物料。
     *
     * @see MaterialOverageControlEnums.BillType
     */
    @Schema(description = "控制主体：1供应商、2物料")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "控制主体", editable = true, order = 1)
    private Integer billType;

    /** 供应商主键 ID（0 表示不按供应商）。 */
    @Schema(description = "供应商 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商", editable = true, order = 2)
    private Long providerId;

    /** 供应商编码（跨资源复用 {@code partnerSupplier.code} 查看权）。 */
    @Schema(description = "供应商编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "partnerSupplier", value = "code")
    private String providerCode;

    /** 供应商名称（跨资源复用 {@code partnerSupplier.name} 查看权）。 */
    @Schema(description = "供应商名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "partnerSupplier", value = "name")
    private String providerName;

    /**
     * 物料维度编码：1 按物料、2 按物料分类。
     *
     * @see MaterialOverageControlEnums.MateType
     */
    @Schema(description = "物料维度：1按物料、2按物料分类")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料维度", editable = true, order = 3)
    private Integer mateType;

    /** 物料主键 ID（0 表示全物料兜底或按分类）。 */
    @Schema(description = "物料 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = true, order = 4)
    private Long materialId;

    /** 物料编码（沿用 {@code materialId} 查看权并在服务层按 201/202 范围与面辅料编码权裁剪）。 */
    @Schema(description = "物料编码")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    private String materialCode;

    /** 物料名称（沿用 {@code materialId} 查看权并在服务层按 201/202 范围与面辅料名称权裁剪）。 */
    @Schema(description = "物料名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    private String materialName;

    /** 关联具体物料的品类标记：0 面料、1 辅料，全物料/分类/受限时置空省略。 */
    @Schema(description = "具体物料品类标记：0面料、1辅料")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer accessoryFlag;

    /** 物料关联只读保护标志：当账号对具体物料无查看权或超出 201/202 数据范围时为 true。 */
    @Schema(description = "物料关联是否只读受保护")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean materialReadonly;

    /** 物料分类主键 ID（0 表示按物料或全物料兜底）。 */
    @Schema(description = "物料分类 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料分类", editable = true, order = 5)
    private Long categoryId;

    /** 物料分类编码（跨资源复用 {@code materialCategory.code} 查看权）。 */
    @Schema(description = "物料分类编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "materialCategory", value = "code")
    private String categoryCode;

    /** 物料分类名称（跨资源复用 {@code materialCategory.name} 查看权）。 */
    @Schema(description = "物料分类名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "materialCategory", value = "name")
    private String categoryName;

    /** 物料分类品类标记：0 面料、1 辅料，未绑定分类时为空。 */
    @Schema(description = "物料分类品类标记：0面料、1辅料")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer categoryAccessoryFlag;

    /**
     * 单据类别编码（1–12）。
     *
     * @see MaterialOverageControlEnums.DataType
     */
    @Schema(description = "单据类别：1–12")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据类别", editable = true, order = 6)
    private Integer dataType;

    /**
     * 超数类型编码：1 按明细数量、2 按分类合计、3 按明细汇总。
     *
     * @see MaterialOverageControlEnums.SuperNumberType
     */
    @Schema(description = "超数类型：1按明细数量、2按分类合计、3按明细汇总")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "超数类型", editable = true, order = 7)
    private Integer superNumberType;

    /** 展示排序序号。 */
    @Schema(description = "序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "序号", editable = true, order = 8)
    private Integer sortOrder;

    /** 最小数量（不包含，全局序列化为 JSON 字符串）。 */
    @Schema(description = "最小数量（不包含）")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最小数量", editable = true, order = 9)
    private BigDecimal minQty;

    /** 最大数量（包含，全局序列化为 JSON 字符串）。 */
    @Schema(description = "最大数量（包含）")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最大数量", editable = true, order = 10)
    private BigDecimal maxQty;

    /**
     * 控制方式编码：1 物料数量、2 比例、3 订单数量。
     *
     * @see MaterialOverageControlEnums.ControlType
     */
    @Schema(description = "控制方式：1物料数量、2比例、3订单数量")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "控制方式", editable = true, order = 11)
    private Integer controlType;

    /** 超数率（%，全局序列化为 JSON 字符串）。 */
    @Schema(description = "超数率(%)")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "超数率", editable = true, order = 12)
    private BigDecimal overRate;

    /** 超数值（全局序列化为 JSON 字符串）。 */
    @Schema(description = "超数值")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "超数值", editable = true, order = 13)
    private BigDecimal overQty;

    /** 超数上限（可空表示不封顶，非空大于 0，全局序列化为 JSON 字符串）。 */
    @Schema(description = "超数上限")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "超数上限", editable = true, order = 14)
    private BigDecimal overLimit;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 15)
    private String remark;

    /**
     * 审核状态编码（系统只读）：0 待审核、1 已审核。
     *
     * @see MaterialOverageControlEnums.CheckState
     */
    @Schema(description = "审核状态：0待审核、1已审核")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核状态", editable = false, order = 16)
    private Integer checkState;

    /** 审核人用户主键 ID（系统只读，列表默认置空避免泄露人员主键）。 */
    @Schema(description = "审核人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核人", editable = false, order = 17)
    private Long checkBy;

    /** 审核人姓名（沿用 {@code checkBy} 查看权）。 */
    @Schema(description = "审核人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "checkBy")
    private String checkByName;

    /** 审核时间（系统只读）。 */
    @Schema(description = "审核时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 18)
    private LocalDateTime checkTime;

    /** 创建人用户主键 ID（系统只读，列表默认置空）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 19)
    private Long createBy;

    /** 创建人姓名（沿用 {@code createBy} 查看权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 20)
    private LocalDateTime createTime;

    /** 更新人用户主键 ID（系统只读，列表默认置空）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 21)
    private Long updateBy;

    /** 更新人姓名（沿用 {@code updateBy} 查看权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 22)
    private LocalDateTime updateTime;
}
