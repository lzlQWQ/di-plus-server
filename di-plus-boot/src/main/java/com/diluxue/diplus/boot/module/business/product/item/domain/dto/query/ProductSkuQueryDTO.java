package com.diluxue.diplus.boot.module.business.product.item.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import java.time.LocalDate;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 货品条码与价格共用查询条件，表头权限随入口隔离，扩展筛选取自所属款号。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "productBarcode", value = {
        "itemCode:itemId", "itemName", "colorName:itemColorId", "sizeName:itemSizeId", "brandName:itemBrandId",
        "subItemCode", "subItemName", "brandItemCode", "oldBarcode", "externalBarcode", "barcodeApprovedFlag",
        "barcode", "disabledFlag", "priceApprovedFlag", "createTime", "updateTime"
})
public class ProductSkuQueryDTO extends ExtensionQuery {

    /** 规格主键，用于定位已有条码或价格。 */
    @Positive(groups = {Default.class, Filter.class})
    @SerializeAsString
    private Long id;

    /** 所属款号，用于限定同款的候选组合。 */
    @Positive(groups = {Default.class, Filter.class})
    @SerializeAsString
    private Long itemId;

    /** 候选搜索框的款号关键字，仅匹配款号编码。 */
    @Size(max = 160, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;

    /** 款号编码，按字面包含。 */
    @Size(max = 160, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String itemCode;

    /** 款名，按字面包含。 */
    @Size(max = 200, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String itemName;

    /** 本款颜色名称。 */
    @Size(max = 160, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String colorName;

    /** 本款尺码名称。 */
    @Size(max = 160, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sizeName;

    /** 当前有权查看的品牌名称。 */
    @Size(max = 160, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String brandName;

    /** 条码文本，保留前导零、大小写和分隔符。 */
    @Size(max = 150, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String barcode;

    /** 子款号。 */
    @Size(max = 64, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String subItemCode;

    /** 子款名。 */
    @Size(max = 128, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String subItemName;

    /** 品牌款号。 */
    @Size(max = 64, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String brandItemCode;

    /** 原条码。 */
    @Size(max = 64, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String oldBarcode;

    /** 外部码。 */
    @Size(max = 100, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String externalBarcode;

    /** 条码审核。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean barcodeApprovedFlag;

    /** 已生成规格的停用状态。 */
    private Boolean disabledFlag;

    /** 规格价格审核状态。 */
    private Boolean priceApprovedFlag;

    /** 仅在价格入口按包含首尾的生效区间匹配。 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate effectiveDate;

    /** 款号内置人员筛选前缀，与页面设计服务生成的筛选键一致。 */
    private static final String PERSON_PREFIX = "person_";

    /**
     * 执行流程：读取已授权条件 -> 排除内置人员列 -> 交给通用扩展值筛选片段。
     *
     * @return 仅保存于动态值表的筛选条件
     */
    @Override
    public List<PageDesignService.Filter> dynamicConditions() {
        // 内置人员直接来自款号表，不能再要求动态值表存在对应记录。
        return super.dynamicConditions().stream().filter(f -> !f.code().startsWith(PERSON_PREFIX)).toList();
    }

    /**
     * 执行流程：读取已授权条件 -> 提取内置人员列 -> 交给固定款号列映射。
     *
     * @return 款号内置人员筛选条件
     */
    public List<PageDesignService.Filter> staffConditions() {
        // 动态人员值沿用通用片段，只有内置人员使用款号表的关联列。
        return super.dynamicConditions().stream().filter(f -> f.code().startsWith(PERSON_PREFIX)).toList();
    }

    /**
     * 价格入口独立校验表头操作，避免条码查询借用金额字段筛选或排序。
     *
     * @author Codex
     * @since 2026/12/28
     */
    @PageParam.Headers(resource = "productPrice", value = {
            "itemCode:itemId", "itemName", "colorName:itemColorId", "sizeName:itemSizeId", "brandName:itemBrandId",
            "subItemCode", "subItemName", "brandItemCode", "oldBarcode", "externalBarcode", "barcodeApprovedFlag",
            "barcode", "disabledFlag", "priceApprovedFlag", "createTime", "updateTime",
            "tagPrice", "outPrice", "costPrice", "effectiveFrom", "effectiveTo"
    })
    public static class Price extends ProductSkuQueryDTO {
    }
}
