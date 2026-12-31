package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 对外款号筛选，不包含套装内建款。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "productItem", value = {"images", "code", "name", "setFlag", "splitBrandFlag", "designNo", "productYear", "tagPrice", "outPrice", "volume", "disabledFlag", "orderAllowedFlag", "orderAllowedTime", "formalTime", "createByName:createBy", "updateByName:updateBy", "createTime"})
public class ProductItemQueryDTO extends PageParam {
    /** 动态筛选，JSON 对象，按字段编码指定字符串数组。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String extensionFilter;


    /** 款号或款名关键字。 */
    @Size(max = 160)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;

    /** 按条码精确定位款号。 */
    @Size(max = 150)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String barcode;

    /** 分类。 */
    @SerializeAsString
    private Long categoryId;

    /** 风格。 */
    @SerializeAsString
    private Long styleId;

    /** 指定加工厂。 */
    @SerializeAsString
    private Long factoryId;

    /** 品牌。 */
    @SerializeAsString
    private Long brandId;

    /** 关联客户。 */
    @SerializeAsString
    private Long customerId;

    /** 尺码组。 */
    @SerializeAsString
    private Long sizeGroupId;

    /** 按款号启停筛选。 */
    private Boolean disabledFlag;

    /** 按当前是否允许下单筛选，不传则不限制。 */
    private Boolean orderAllowedFlag;

    /** false 正式款，true 设计款。未指定时保留已有查询范围内的全部款号。 */
    private Boolean designFlag;

    /** 订单选择窗口的目标单据。保存仍须在原单事务重新校验。 */
    @jakarta.validation.constraints.Pattern(regexp = "PRODUCTION|SAMPLE|SALES", message = "请选择有效的下单场景")
    private String orderScene;

    /** 按套装标记筛选。 */
    private Boolean setFlag;
    /** 已填写含零体积，未填写仅匹配空值。 */
    private Boolean hasVolume;
}
