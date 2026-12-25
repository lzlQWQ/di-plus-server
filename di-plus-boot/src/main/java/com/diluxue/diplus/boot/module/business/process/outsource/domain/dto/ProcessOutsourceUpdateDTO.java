package com.diluxue.diplus.boot.module.business.process.outsource.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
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
 * 外发工序编辑请求参数。
 *
 * <p>{@code id} 与 {@code version} 在默认组校验定位与乐观锁版本；其余受控业务字段归属
 * {@link FieldAccess.Update} 校验组，在事务锁行后经 {@code fieldAccess.merge} 合并差异校验。
 * 编辑禁止变更 {@code outsourceType}，自动编码记录禁止修改 {@code code}。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, purpose = FieldResource.Purpose.UPDATE)
public class ProcessOutsourceUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 外发工序主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "外发工序主键 ID 不能为空")
    @Positive(message = "外发工序主键 ID 必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /**
     * 加工类型编码（仅允许省略或传原值；尝试变更为其他类型时服务层拒绝）。
     *
     * @see ProcessEnums.OutsourceType
     */
    @Schema(description = "加工类型（编辑不可修改）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class, message = "加工类型不能为空")
    private Integer outsourceType;

    /** 外发工序编码（自动编码记录锁定不可修改，手填编码编辑时不可置空）。 */
    @Schema(description = "编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "编码不能为空")
    @Size(groups = FieldAccess.Update.class, max = 64, message = "编码最多 64 字符")
    private String code;

    /** 外发工序名称。 */
    @Schema(description = "名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "外发工序名称不能为空")
    @Size(groups = FieldAccess.Update.class, max = 100, message = "名称最多 100 字符")
    private String name;

    /** 加工厂分类字典项 ID（支持传 {@code null} 清空）。 */
    @Schema(description = "加工厂分类 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "加工厂分类 ID 必须为正数")
    private Long factoryTypeId;

    /**
     * 交接点编码（1–6；面料加工固定为 6 不可改）。
     *
     * @see ProcessEnums.OutsourceSendType
     */
    @Schema(description = "交接点：1裁床、2裁片加工、3车缝、4外发加工、5尾部、6面料加工")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class, message = "交接点不能为空")
    private Integer sendType;

    /** 工价（支持传 {@code null} 清空）。 */
    @Schema(description = "工价")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "工价不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 6, fraction = ProcessEnums.SCALE_PRICE,
            message = "工价最多 6 位整数和 4 位小数")
    private BigDecimal price;

    /**
     * 业务类型编码（1–6；切为非 4 时自动清空特殊工艺类型）。
     *
     * @see ProcessEnums.OutsourceBusinessType
     */
    @Schema(description = "业务类型：1印花、2绣花、3水洗、4特殊工艺、5生成生产订单、6生成面料生产订单")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Integer businessType;

    /**
     * 特殊工艺类型编码（1–4；仅 {@code businessType = 4} 时允许非空）。
     *
     * @see ProcessEnums.SpecialProcessType
     */
    @Schema(description = "特殊工艺类型：1印花档案、2绣花档案、3水洗档案、4其他加工档案")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Integer specialProcessType;

    /** 有序关联工序组 ID 列表（省略保留原值，传 {@code []} 清空）。 */
    @Schema(description = "关联工序组 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = ProcessEnums.MAX_BATCH_SIZE, message = "关联工序组最多选择 200 项")
    private List<@Positive(groups = FieldAccess.Update.class, message = "工序组 ID 必须为正数") Long> groupIds;

    /** 有序关联工序 ID 列表（省略保留原值含历史停用项，传 {@code []} 清空）。 */
    @Schema(description = "关联工序 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = ProcessEnums.MAX_BATCH_SIZE, message = "关联工序最多选择 200 项")
    private List<@Positive(groups = FieldAccess.Update.class, message = "工序 ID 必须为正数") Long> operationIds;

    /**
     * 启停状态（0 停用，1 启用）。
     *
     * @see ProcessEnums.EnableStatus
     */
    @Schema(description = "启停状态：0停用、1启用")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "启停状态取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "启停状态取值不合法")
    private Integer status;

    /**
     * 是否外厂裁剪（0 否，1 是；仅外发加工允许置 1）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否外厂裁剪：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否外厂裁剪取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否外厂裁剪取值不合法")
    private Integer isOutsourceCut;

    /**
     * 是否整件缝制（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否整件缝制：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否整件缝制取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否整件缝制取值不合法")
    private Integer isWholeSew;

    /**
     * 是否整件外发（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否整件外发：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否整件外发取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否整件外发取值不合法")
    private Integer isWholeOutsource;

    /**
     * 按二次发卡回收（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "按二次发卡回收：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "按二次发卡回收取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "按二次发卡回收取值不合法")
    private Integer backBySecondCard;

    /**
     * 是否外协入库（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否外协入库：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否外协入库取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否外协入库取值不合法")
    private Integer isOutsourcingIn;

    /**
     * 是否扫码入库时过滤（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否扫码入库时过滤：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否扫码入库时过滤取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否扫码入库时过滤取值不合法")
    private Integer isScanInFilter;

    /**
     * 默认报价单（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "默认报价单：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "默认报价单取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "默认报价单取值不合法")
    private Integer defaultQuote;

    /**
     * 默认款号报价单（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "默认款号报价单：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "默认款号报价单取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "默认款号报价单取值不合法")
    private Integer defaultItemQuote;

    /**
     * 默认订单报价单（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "默认订单报价单：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "默认订单报价单取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "默认订单报价单取值不合法")
    private Integer defaultOrderQuote;

    /** 备注（支持传 {@code null} 或空串清空）。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 255, message = "备注最多 255 字符")
    private String remark;
}
