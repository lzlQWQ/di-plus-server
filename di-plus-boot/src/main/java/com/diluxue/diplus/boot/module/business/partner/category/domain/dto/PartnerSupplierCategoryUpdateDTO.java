package com.diluxue.diplus.boot.module.business.partner.category.domain.dto;

import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 供应商分类编辑、移动、调序与删除请求参数，静态绑定 {@code partnerSupplierCategory} 字段资源。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@FieldResource(value = "partnerSupplierCategory", purpose = FieldResource.Purpose.UPDATE)
public class PartnerSupplierCategoryUpdateDTO extends PartnerCategoryUpdateDTO {
}
