package com.diluxue.diplus.boot.module.business.order.service;

import com.diluxue.diplus.boot.module.business.order.controller.admin.*;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;
import lombok.RequiredArgsConstructor;

/** 由服务端实际命中的控制器绑定单据、数据范围、编号和字段权限。 */
@RequiredArgsConstructor
public enum OrderKind {
    FABRIC_PURCHASE("fabricPurchase", "面料采购单", DataScopeTypeEnum.FABRIC_PURCHASE, BizOrderTypeEnum.FABRIC_PURCHASE),
    ACCESSORY_PURCHASE("accessoryPurchase", "辅料采购单", DataScopeTypeEnum.ACCESSORY_PURCHASE, BizOrderTypeEnum.ACCESSORY_PURCHASE),
    PRODUCTION_ORDER("productionOrder", "生产订单", DataScopeTypeEnum.PRODUCTION_ORDER, BizOrderTypeEnum.PRODUCTION_ORDER);

    public final String resource;
    public final String title;
    public final DataScopeTypeEnum scope;
    public final BizOrderTypeEnum number;

    public static OrderKind current() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs
                && attrs.getRequest().getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE) instanceof HandlerMethod handler) {
            Class<?> type = handler.getBeanType();
            if (FabricPurchaseController.class.isAssignableFrom(type)) return FABRIC_PURCHASE;
            if (AccessoryPurchaseController.class.isAssignableFrom(type)) return ACCESSORY_PURCHASE;
            if (ProductionOrderController.class.isAssignableFrom(type)) return PRODUCTION_ORDER;
        }
        return null;
    }
}
