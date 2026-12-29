package com.diluxue.diplus.boot.module.business.product.priceratio.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;

/**
 * 价格系数分页、详情共用的授权输出。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "productPriceRatio", name = "价格系数", purpose = FieldResource.Purpose.OUTPUT)
public class ProductPriceRatioVO implements PageDesignService.Row, UserService.AuditRow {

    /** 参数主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 系数编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "系数编码", editable = true, order = 1)
    private String code;

    /** 环节。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "环节", editable = true, order = 2)
    private String link;

    /** 通知类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "通知类型", editable = true, order = 3)
    private String noticeType;

    /** 订单类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单类型", editable = true, order = 4)
    private String orderType;

    /** 派工类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "派工类型", editable = true, order = 5)
    private String dispatchType;

    /** 适用车间仓库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用车间仓库", editable = true, order = 6)
    private Long warehouseId;

    /** 款号分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号分类", editable = true, order = 7)
    private Long categoryId;

    /** 价格系数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "价格系数", editable = true, order = 8)
    private BigDecimal multiple;

    /** 数量下限（不含）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量下限（不含）", editable = true, order = 9)
    private BigDecimal minQty;

    /** 数量上限（含）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量上限（含）", editable = true, order = 10)
    private BigDecimal maxQty;

    /** 生效日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日期", editable = true, order = 11)
    private LocalDate effectiveDate;

    /** 特殊类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "特殊类型", editable = true, order = 12)
    private Integer specialType;

    /** 状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 13)
    private Integer state;

    /** 系统发号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Boolean autoCode;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 15)
    private LocalDateTime createTime;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 16)
    private LocalDateTime updateTime;

    /** 仓库名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouseId")
    private String warehouseName;

    /** 款号分类名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
    private String categoryName;
    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 41)
    private Long createBy;

    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 42)
    private Long updateBy;

    /** 更新人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 按发布版本提交的动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 派工单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "派工单", editable = false, order = 60)
    @SerializeAsString
    private Long dispatchId;

    /** 计价规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计价规格", editable = false, order = 61)
    @SerializeAsString
    private Long skuId;

    /** 计价数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计价数量", editable = false, order = 62)
    private BigDecimal quantity;

    /** 计价出货价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计价出货价", editable = false, order = 63)
    private BigDecimal basePrice;

    /** 调整单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调整单价", editable = false, order = 64)
    private BigDecimal adjustPrice;

    /** 计价金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计价金额", editable = false, order = 65)
    private BigDecimal amount;

    /** 新增填写权与编辑权独立。 */
    @FieldResource(value = "productPriceRatioCreate", name = "价格系数·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 派工单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "派工单", editable = true, order = 160)
        private Boolean dispatchId;

        /** 计价规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计价规格", editable = true, order = 161)
        private Boolean skuId;

        /** 计价数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计价数量", editable = true, order = 162)
        private Boolean quantity;

        /** 系数编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "系数编码", editable = true, order = 101)
        private Boolean code;

        /** 环节。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "环节", editable = true, order = 102)
        private Boolean link;

        /** 通知类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "通知类型", editable = true, order = 103)
        private Boolean noticeType;

        /** 订单类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单类型", editable = true, order = 104)
        private Boolean orderType;

        /** 派工类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "派工类型", editable = true, order = 105)
        private Boolean dispatchType;

        /** 适用车间仓库。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用车间仓库", editable = true, order = 106)
        private Boolean warehouseId;

        /** 款号分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号分类", editable = true, order = 107)
        private Boolean categoryId;

        /** 价格系数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "价格系数", editable = true, order = 108)
        private Boolean multiple;

        /** 数量下限（不含）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量下限（不含）", editable = true, order = 109)
        private Boolean minQty;

        /** 数量上限（含）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量上限（含）", editable = true, order = 110)
        private Boolean maxQty;

        /** 生效日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日期", editable = true, order = 111)
        private Boolean effectiveDate;

        /** 特殊类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "特殊类型", editable = true, order = 112)
        private Boolean specialType;
    }

    /** 计算结果只在校验完整输入来源和全部参与字段后生成。 */
    public record Result(BigDecimal basePrice, BigDecimal multiple, BigDecimal adjustPrice, BigDecimal amount) {}

    /** 计价反查仅在复核派工、规格、价格、系数及原值各列后返回。 */
    @Data
    public static class Charge {
        /** 计价主键。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        private Long id;

        /** 派工单。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        private Long dispatchId;

        /** 计价规格。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        private Long skuId;

        /** 计价数量。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal quantity;

        /** 计价出货价。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal basePrice;

        /** 调整单价。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal adjustPrice;

        /** 计价金额。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal amount;

        /** 价格系数记录。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        private Long ratioId;

        /** 计价规格版本。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Integer skuVersion;

        /** 价格系数。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal multiple;
    }
}