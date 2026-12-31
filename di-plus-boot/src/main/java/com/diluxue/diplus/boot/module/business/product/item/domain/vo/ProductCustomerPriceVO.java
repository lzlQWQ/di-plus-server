package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductPriceSourceEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 客户授权价及等级价输出，按所属规格及客户复核权限。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "productCustomerPrice", purpose = FieldResource.Purpose.OUTPUT, name = "客户及等级价")
public class ProductCustomerPriceVO {

    /** 授权款号来源字段，不写入定价记录。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 定价记录。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 货品规格。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", editable = false, order = 3)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long skuId;

    /** 候选规格的版本，防止在用户选择后发生换配。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer skuVersion;

    /** 款号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = false, order = 4)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long itemId;

    /** 款号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String itemCode;

    /** 款名。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款名", editable = false, order = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String itemName;

    /** 款色。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色", editable = false, order = 7)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String colorName;

    /** 销售转产用款色编码，只读内部映射，不从客户价或销售接口输出。 */
    @com.fasterxml.jackson.annotation.JsonIgnore
    @Schema(hidden = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "colorName")
    private String sourceColorCode;

    /** 标准颜色的只读来源键，未绑定、无权或失效不返回。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "colorName")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(hidden = true)
    private Long colorId;

    /** 尺码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 8)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sizeName;

    /** 标准尺码的只读来源键，未绑定、无权或失效不返回。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sizeName")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(hidden = true)
    private Long sizeId;

    /** 品牌。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品牌", editable = false, order = 9)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String brandName;

    /** 品牌档案的只读来源键，未绑定、无权或失效不返回。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "brandName")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(hidden = true)
    private Long brandId;

    /** 子款号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "子款号", editable = false, order = 10)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String subItemCode;

    /** 条码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码", editable = false, order = 11)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String barcode;

    /** 客户。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = false, order = 12)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long customerId;

    /** 客户。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "customerId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String customerName;

    /** 价格类型。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "价格类型", editable = false, order = 14)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String priceType;

    /** 沿用销售明细 PO 权限，限定客户价适用范围。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "salesOrder")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String po;

    /** 单价（元）。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价（元）", editable = true, order = 15)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal price;

    /** 生效日期。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日期", editable = true, order = 16)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate effectiveFrom;

    /** 截止日期（含）。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止日期（含）", editable = true, order = 17)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate effectiveTo;

    /** 备注。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;

    /** 审核状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核状态", editable = false, order = 19)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean approvedFlag;

    /** 审核时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 20)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime approveTime;

    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 21)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime createTime;

    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 22)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime updateTime;

    /** 取价来源，见 {@link ProductPriceSourceEnum}。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "取价来源", editable = false, order = 23)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String source;

    /** 专属变更摘要，明细需额外核准价格、审核状态及时间。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "price")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<History> history;

    /** 变更记录不公开员工身份和审计请求内容。 */
    public record History(LocalDateTime time, String operation) {}

    /** 只在授权详情返回最近的改价前原值，不适用于历史回填。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Previous> previousPrices;

    /** 历史按实际列复用当前价格授权，读取时再次裁剪。 */
    @Data
    @FieldResource(value = "productCustomerPrice", purpose = FieldResource.Purpose.OUTPUT)
    public static class Previous {
        /** 销售明细 PO。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "salesOrder")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String po;

        /** 客户或等级价，元。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal price;

        /** 原生效日期。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private LocalDate effectiveFrom;

        /** 原失效日期。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private LocalDate effectiveTo;

        /** 实际改价时间。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private LocalDateTime changeTime;
    }

    /** 首次定价和修改现有价格分别授权。 */
    @FieldResource(value = "productCustomerPriceCreate", purpose = FieldResource.Purpose.OUTPUT, name = "客户及等级价·新增")
    public static class Create {
        /** 货品规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", editable = true, order = 1)
        private Boolean skuId;

        /** 客户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 2)
        private Boolean customerId;

        /** 价格类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "价格类型", editable = true, order = 3)
        private Boolean priceType;

        /** 单价（元）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价（元）", editable = true, order = 4)
        private Boolean price;

        /** 生效日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日期", editable = true, order = 5)
        private Boolean effectiveFrom;

        /** 截止日期（含）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止日期（含）", editable = true, order = 6)
        private Boolean effectiveTo;

        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
        private Boolean remark;
    }
}
