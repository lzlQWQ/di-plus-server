package com.diluxue.diplus.boot.module.business.partner.category.domain.dto;

import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 加工厂分类新增请求参数，静态绑定 {@code partnerFactoryCategory} 字段资源。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@FieldResource(value = "partnerFactoryCategory", purpose = FieldResource.Purpose.CREATE)
public class PartnerFactoryCategoryAddDTO extends PartnerCategoryAddDTO {
}
