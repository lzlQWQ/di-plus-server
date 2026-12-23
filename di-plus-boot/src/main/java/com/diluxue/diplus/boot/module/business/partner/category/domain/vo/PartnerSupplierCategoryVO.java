package com.diluxue.diplus.boot.module.business.partner.category.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 供应商分类受控展示视图，静态绑定 {@code partnerSupplierCategory} 字段权限资源。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@FieldResource(value = "partnerSupplierCategory", name = "供应商分类", purpose = FieldResource.Purpose.OUTPUT)
public class PartnerSupplierCategoryVO extends PartnerCategoryVO {
}
