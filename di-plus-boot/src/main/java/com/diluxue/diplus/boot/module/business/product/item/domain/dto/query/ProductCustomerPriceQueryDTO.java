package com.diluxue.diplus.boot.module.business.product.item.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductPriceSourceEnum;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import java.time.LocalDate;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 客户授权价、等级价和可选规格的共同筛选条件。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers({"itemCode","itemName","colorName","sizeName","brandName","subItemCode","barcode",
        "customerName","po","priceType","price","approvedFlag","effectiveFrom","effectiveTo","remark",
        "approveTime","createTime","updateTime"})
public class ProductCustomerPriceQueryDTO extends ExtensionQuery {

    /** 规格选择不连接客户价表，禁止按客户、金额或审核状态筛选和排序。 */
    @PageParam.Headers({"itemCode","itemName","colorName","sizeName","brandName","subItemCode","barcode"})
    public static class Sku extends ProductCustomerPriceQueryDTO {
    }

    /** customer 客户授权价，tier 价格类型等级价；规格选择不传，见 {@link ProductPriceSourceEnum}。 */
    @Pattern(regexp = "customer|tier", groups = {Default.class, Filter.class})
    private String kind;

    /** 所属款号。 */
    @Positive(groups = {Default.class, Filter.class})
    @SerializeAsString
    private Long itemId;

    /** 指定的货品规格。 */
    @Positive(groups = {Default.class, Filter.class})
    @SerializeAsString
    private Long skuId;

    /** 精确匹配款色。 */
    @Size(max = 160, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String colorName;

    /** 精确匹配尺码。 */
    @Size(max = 160, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sizeName;

    /** 精确匹配规格条码。 */
    @Size(max = 160, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String barcode;

    /** 款号包含的文字。 */
    @Size(max = 160, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;

    /** 具体客户。 */
    @Positive(groups = {Default.class, Filter.class})
    @SerializeAsString
    private Long customerId;

    /** 客户档案价格类型字典值。 */
    @Size(max = 64, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String priceType;

    /** 指定日期，起止日均包含。 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate effectiveDate;

    /** 审核状态。 */
    private Boolean approvedFlag;
}
