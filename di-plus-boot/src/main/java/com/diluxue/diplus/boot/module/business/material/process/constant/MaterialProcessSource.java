package com.diluxue.diplus.boot.module.business.material.process.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 工序档案及每种原料、工艺来源的真实资源与权限。工艺文字不能作为工序主键。
 * @author Codex
 * @since 2026/12/31
 */
@Getter
@RequiredArgsConstructor
public enum MaterialProcessSource implements BaseEnum {
    /** 面料开发单。 */
    DEVELOPMENT("面料开发单", "materialDevelopment", "material:development:query", "GET /openapi/material/development/{id}"),
    /** 面料档案。 */
    FABRIC("面料档案", "materialItem", "material:item:query", "GET /openapi/material/item/{id}"),
    /** 辅料档案。 */
    ACCESSORY("辅料档案", "materialAccessory", "material:accessory:query", "GET /openapi/material/accessory/{id}"),
    /** 面料加工工序。 */
    OUTSOURCE("面料加工工序", "processOutsource", "process:outsource:query", "GET /openapi/process/outsource/{id}"),
    /** 款号档案。 */
    STYLE("款号档案", "productItem", "product:item:query", "GET /openapi/product/item/{id}"),
    /** 供应商。 */
    SUPPLIER("供应商", "partnerSupplier", "partner:supplier:query", "GET /openapi/partner/supplier/{id}"),
    /** 加工厂。 */
    FACTORY("加工厂", "partnerFactory", "partner:factory:query", "GET /openapi/partner/factory/{id}");

    /** 业务名称。 */
    private final String desc;
    /** 来源字段目录。 */
    private final String resource;
    /** 来源查询权限。 */
    private final String permission;
    /** 来源实际详情路径。 */
    private final String route;

    /** 来源类型编码 -> 仅使用本枚举定义的值。 */
    @Override
    public String getValue() {
        // 不接收外部传入的资源名称、路由或 SQL。
        return name();
    }
}
