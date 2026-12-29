package com.diluxue.diplus.boot.module.business.aps.node.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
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
import java.util.Map;

/**
 * 排产档案生产节点编辑请求参数。
 *
 * <p>{@code id} 与 {@code version} 归属默认校验组；40 项可写字段归属 {@link FieldAccess.Update} 校验组，
 * 在锁行后经 {@code fieldAccess.merge(original, input)} 区分未提交与显式清空并合并校验。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@FieldResource(value = ApsNodeEntity.RESOURCE, purpose = FieldResource.Purpose.UPDATE)
public class ApsNodeUpdateDTO {

    /** 动态字段增量补丁（省略保留原值，空数组表示清空）。 */
    @Schema(description = "动态字段值")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 可选页面设计发布版本（传入时服务端共享锁核验与当前发布版本一致）。 */
    @Schema(description = "页面设计发布版本")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Min(value = 0, message = "页面设计版本不合法")
    private Integer designRevision;

    /** 生产节点主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "生产节点 ID 不能为空")
    @Positive(message = "生产节点 ID 必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /** 节点名称（显式提交时不可为空）。 */
    @Schema(description = "节点名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "节点名称不能为空")
    @Size(groups = FieldAccess.Update.class, max = 100, message = "节点名称最多 100 字符")
    private String name;

    /** 简称。 */
    @Schema(description = "简称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 20, message = "简称最多 20 字符")
    private String shortName;

    /** 外部ID（普通整数，允许负值）。 */
    @Schema(description = "外部ID")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Integer externalId;

    /**
     * 节点类型（可空，0–8）。
     *
     * @see ApsNodeEntity.NodeType
     */
    @Schema(description = "节点类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.NodeType.class, message = "节点类型取值不合法")
    private Integer nodeType;

    /**
     * 适用订单类型（NULL 通用、0 订单、1 板单）。
     *
     * @see ApsNodeEntity.OrderType
     */
    @Schema(description = "适用订单类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.OrderType.class, message = "适用订单类型取值不合法")
    private Integer orderType;

    /** 序号。 */
    @Schema(description = "序号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "序号不能小于 0")
    private Integer sortOrder;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 255, message = "备注最多 255 字符")
    private String remark;

    /**
     * 数据来源（53 种来源编码）。
     *
     * @see ApsNodeEntity.SourceType
     */
    @Schema(description = "数据来源")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.SourceType.class, message = "数据来源取值不合法")
    private Integer sourceType;

    /**
     * 日期类型（1 最早、2 最晚、6 明细日期仅限来源 23）。
     *
     * @see ApsNodeEntity.DateType
     */
    @Schema(description = "日期类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.DateType.class, message = "日期类型取值不合法")
    private Integer dateType;

    /**
     * 日期来源（1～12）。
     *
     * @see ApsNodeEntity.DateSource
     */
    @Schema(description = "日期来源")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.DateSource.class, message = "日期来源取值不合法")
    private Integer dateSource;

    /**
     * 期限类型（1 前期物料、2 中期物料、3 后期物料）。
     *
     * @see ApsNodeEntity.TermType
     */
    @Schema(description = "期限类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.TermType.class, message = "期限类型取值不合法")
    private Integer termType;

    /**
     * 物料来源（1 采购、3 客供）。
     *
     * @see ApsNodeEntity.MaterialSource
     */
    @Schema(description = "物料来源")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.MaterialSource.class, message = "物料来源取值不合法")
    private Integer materialSource;

    /**
     * 主料范围（仅来源 11/12/13/14：0 全部、1 主料）。
     *
     * @see ApsNodeEntity.MainMaterialFlag
     */
    @Schema(description = "主料范围")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.MainMaterialFlag.class, message = "主料范围取值不合法")
    private Integer mainMaterialFlag;

    /**
     * 待办结案取需求数量（仅来源 11/12：0 否、1 是）。
     *
     * @see ApsNodeEntity#FLAG_NO
     * @see ApsNodeEntity#FLAG_YES
     */
    @Schema(description = "结案取需求数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "结案取需求数取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "结案取需求数取值不合法")
    private Integer closeNeedQtyFlag;

    /**
     * 工序组类型（仅来源 3：1 裁床、2 车缝、3 尾部）。
     *
     * @see ApsNodeEntity.ProcessGroupType
     */
    @Schema(description = "工序组类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.ProcessGroupType.class, message = "工序组类型取值不合法")
    private Integer processGroupType;

    /** 工序组主键 ID（仅来源 3）。 */
    @Schema(description = "工序组 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "工序组 ID 必须为正数")
    private Long processGroupId;

    /**
     * 车间交接点（仅来源 4：1～7）。
     *
     * @see ApsNodeEntity.SendType
     */
    @Schema(description = "车间交接点")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.SendType.class, message = "车间交接点取值不合法")
    private Integer sendType;

    /** 单选加工工序主键 ID（外发工序，仅来源 3/4/6/18/20/21）。 */
    @Schema(description = "单选加工工序 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "加工工序 ID 必须为正数")
    private Long externalProcessId;

    /** 多选加工工序主键 ID 列表（仅来源 40 工艺路线）。 */
    @Schema(description = "多选加工工序 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = ApsNodeEntity.MAX_BATCH_SIZE, message = "加工工序最多选择 200 项")
    private List<@NotNull(groups = FieldAccess.Update.class, message = "加工工序 ID 不能为空")
            @Positive(groups = FieldAccess.Update.class, message = "加工工序 ID 必须为正数") Long> externalProcessIds;

    /** 生产工序主键 ID（仅来源 3/32）。 */
    @Schema(description = "生产工序 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "生产工序 ID 必须为正数")
    private Long processId;

    /**
     * 生产工序匹配方式（仅来源 3/32：0 编号、1 名称）。
     *
     * @see ApsNodeEntity.ProcessMatchType
     */
    @Schema(description = "生产工序匹配方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.ProcessMatchType.class, message = "生产工序匹配方式取值不合法")
    private Integer processMatchType;

    /**
     * 上线工序标志（0 否、1 是；仅来源 3 可为 1）。
     *
     * @see ApsNodeEntity#FLAG_NO
     * @see ApsNodeEntity#FLAG_YES
     */
    @Schema(description = "上线工序")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "上线工序取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "上线工序取值不合法")
    private Integer onlineFlag;

    /** 发出部门主键 ID 列表（加工厂多选，仅来源 4）。 */
    @Schema(description = "发出部门 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = ApsNodeEntity.MAX_BATCH_SIZE, message = "发出部门最多选择 200 项")
    private List<@NotNull(groups = FieldAccess.Update.class, message = "发出部门 ID 不能为空")
            @Positive(groups = FieldAccess.Update.class, message = "发出部门 ID 必须为正数") Long> sendFactoryIds;

    /** 接收部门主键 ID 列表（加工厂多选，仅来源 4）。 */
    @Schema(description = "接收部门 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = ApsNodeEntity.MAX_BATCH_SIZE, message = "接收部门最多选择 200 项")
    private List<@NotNull(groups = FieldAccess.Update.class, message = "接收部门 ID 不能为空")
            @Positive(groups = FieldAccess.Update.class, message = "接收部门 ID 必须为正数") Long> receiveFactoryIds;

    /** 归属部门主键 ID 列表（加工厂多选，通用）。 */
    @Schema(description = "归属部门 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = ApsNodeEntity.MAX_BATCH_SIZE, message = "归属部门最多选择 200 项")
    private List<@NotNull(groups = FieldAccess.Update.class, message = "归属部门 ID 不能为空")
            @Positive(groups = FieldAccess.Update.class, message = "归属部门 ID 必须为正数") Long> belongFactoryIds;

    /** 物料分类主键 ID 列表（13/36 面料、14/37 辅料）。 */
    @Schema(description = "物料分类 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = ApsNodeEntity.MAX_BATCH_SIZE, message = "物料分类最多选择 200 项")
    private List<@NotNull(groups = FieldAccess.Update.class, message = "物料分类 ID 不能为空")
            @Positive(groups = FieldAccess.Update.class, message = "物料分类 ID 必须为正数") Long> materialCategoryIds;

    /** 订单或样板上报节点编码（来源 19 取 order_report_node，来源 20 取 sample_node）。 */
    @Schema(description = "上报节点编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "上报节点编码最多 64 字符")
    private String reportNodeCode;

    /** 达成率百分比（0～100 含两端，最多 2 位小数）。 */
    @Schema(description = "达成率%")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0.00", message = "达成率不能小于 0")
    @DecimalMax(groups = FieldAccess.Update.class, value = "100.00", message = "达成率不能大于 100")
    @Digits(groups = FieldAccess.Update.class, integer = 3, fraction = 2, message = "达成率最多保留 2 位小数")
    private BigDecimal reachRate;

    /** 当天产能全算的占比下限（非负，最多 4 位小数）。 */
    @Schema(description = "产能全算")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "产能全算占比不能小于 0")
    @DecimalMax(groups = FieldAccess.Update.class, value = "9999.9999", message = "产能全算占比超出上限")
    @Digits(groups = FieldAccess.Update.class, integer = 4, fraction = 4, message = "产能全算占比最多保留 4 位小数")
    private BigDecimal fullCapacityRate;

    /** 产能计入前一天的占比上限（非负，最多 4 位小数）。 */
    @Schema(description = "产能算前一天")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "产能算前一天占比不能小于 0")
    @DecimalMax(groups = FieldAccess.Update.class, value = "9999.9999", message = "产能算前一天占比超出上限")
    @Digits(groups = FieldAccess.Update.class, integer = 4, fraction = 4, message = "产能算前一天占比最多保留 4 位小数")
    private BigDecimal previousDayRate;

    /**
     * 实际完成率类型（0 订单数、1 裁剪数、2 成品入库数、3 成品出库数）。
     *
     * @see ApsNodeEntity.FinishPercentType
     */
    @Schema(description = "实际完成率类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.FinishPercentType.class, message = "实际完成率类型取值不合法")
    private Integer finishPercentType;

    /**
     * 数量来源（仅来源 40：0～7）。
     *
     * @see ApsNodeEntity.QtySource
     */
    @Schema(description = "数量来源")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.QtySource.class, message = "数量来源取值不合法")
    private Integer qtySource;

    /**
     * 实际达成率类型（仅来源 5/17：1 订单数、2 裁剪数）。
     *
     * @see ApsNodeEntity.ActualRateType
     */
    @Schema(description = "实际达成率类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.ActualRateType.class, message = "实际达成率类型取值不合法")
    private Integer actualRateType;

    /**
     * 交接数量口径（仅来源 4：0 片数、1 件数）。
     *
     * @see ApsNodeEntity.HandoverQtyType
     */
    @Schema(description = "交接数量口径")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.HandoverQtyType.class, message = "交接数量口径取值不合法")
    private Integer handoverQtyType;

    /**
     * 手填完成数标志（0 否、1 是）。
     *
     * @see ApsNodeEntity#FLAG_NO
     * @see ApsNodeEntity#FLAG_YES
     */
    @Schema(description = "手填完成数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "手填完成数取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "手填完成数取值不合法")
    private Integer manualFinishFlag;

    /**
     * 订单结案标志（0 否、1 是）。
     *
     * @see ApsNodeEntity#FLAG_NO
     * @see ApsNodeEntity#FLAG_YES
     */
    @Schema(description = "订单结案")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "订单结案取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "订单结案取值不合法")
    private Integer orderClosedFlag;

    /**
     * 按款/单合并标志（0 否、1 是）。
     *
     * @see ApsNodeEntity#FLAG_NO
     * @see ApsNodeEntity#FLAG_YES
     */
    @Schema(description = "按款/单")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "按款/单取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "按款/单取值不合法")
    private Integer mergeFlag;

    /**
     * 当前进度是否考虑完工数量标志（0 否、1 是）。
     *
     * @see ApsNodeEntity#FLAG_NO
     * @see ApsNodeEntity#FLAG_YES
     */
    @Schema(description = "当前进度是否考虑完工数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "当前进度是否考虑完工数量取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "当前进度是否考虑完工数量取值不合法")
    private Integer byFinishQtyFlag;

    /**
     * 采集时分秒标志（0 否、1 是）。
     *
     * @see ApsNodeEntity#FLAG_NO
     * @see ApsNodeEntity#FLAG_YES
     */
    @Schema(description = "采集时分秒")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "采集时分秒取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "采集时分秒取值不合法")
    private Integer preciseTimeFlag;

    /**
     * 库存释放方式（0 面辅料、1 面料、2 辅料）。
     *
     * @see ApsNodeEntity.ReleaseStockType
     */
    @Schema(description = "库存释放方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @CheckEnum(groups = FieldAccess.Update.class, value = ApsNodeEntity.ReleaseStockType.class, message = "库存释放方式取值不合法")
    private Integer releaseStockType;
}
