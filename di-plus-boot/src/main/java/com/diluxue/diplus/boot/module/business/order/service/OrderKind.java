package com.diluxue.diplus.boot.module.business.order.service;

import com.diluxue.diplus.boot.module.business.order.controller.admin.*;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.boot.module.business.design.controller.admin.PageRecordController;
import java.util.Map;
import java.util.function.Supplier;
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
    /** 申购复用物料明细，编号、授权及范围与对应采购单隔离。 */
    FABRIC_REQUISITION("fabricRequisition", "面料申购单", DataScopeTypeEnum.FABRIC_REQUISITION, BizOrderTypeEnum.FABRIC_REQUISITION),
    ACCESSORY_REQUISITION("accessoryRequisition", "辅料申购单", DataScopeTypeEnum.ACCESSORY_REQUISITION, BizOrderTypeEnum.ACCESSORY_REQUISITION),
    PRODUCTION_ORDER("productionOrder", "生产订单", DataScopeTypeEnum.PRODUCTION_ORDER, BizOrderTypeEnum.PRODUCTION_ORDER);

    public final String resource;
    public final String title;
    public final DataScopeTypeEnum scope;
    public final BizOrderTypeEnum number;

    /** 根据控制器绑定的类型 -> 确定是否走申购状态机。 */
    public boolean requisition() {
        return this == FABRIC_REQUISITION || this == ACCESSORY_REQUISITION;
    }

    /** 根据单据类型 -> 仅辅料采购和申购可用辅料档案。 */
    public boolean accessory() {
        return this == ACCESSORY_PURCHASE || this == ACCESSORY_REQUISITION;
    }

    /** 仅供同步转单使用，调用方不能由请求体指定目标。 */
    private static final ThreadLocal<OrderKind> TARGET = new ThreadLocal<>();

    /**
     * 转单前保存来源 → 在目标的字段、数据范围及审计上下文执行业务 → 无论成功失败恢复原上下文。
     * @param work 已核验目标操作权限的服务端操作
     * @param <T> 操作的返回类型
     * @return 业务操作结果
     */
    public <T> T withTarget(Supplier<T> work) {
        var previous = TARGET.get();
        TARGET.set(this);
        try {
            return work.get();
        } finally {
            if (previous == null) TARGET.remove();
            else TARGET.set(previous);
        }
    }

    public static OrderKind current() {
        if (TARGET.get() != null) return TARGET.get();
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs
                && attrs.getRequest().getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE) instanceof HandlerMethod handler) {
            Class<?> type = handler.getBeanType();
            // 仅 Webhook 明细选择及发送入口按 Spring 已匹配的路径变量切换单据权限，忽略请求体和查询参数。
            if (PageRecordController.class.isAssignableFrom(type) && PageRecordController.bindsResource(handler.getMethod())
                    && attrs.getRequest().getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> variables) {
                for (OrderKind kind : values()) {
                    if (kind.resource.equals(variables.get("kind"))) return kind;
                }
            }
            if (FabricPurchaseController.class.isAssignableFrom(type)) return FABRIC_PURCHASE;
            if (AccessoryPurchaseController.class.isAssignableFrom(type)) return ACCESSORY_PURCHASE;
            // 根据实际入口选择申购范围，客户端无法改写业务类别。
            if (FabricRequisitionController.class.isAssignableFrom(type)) return FABRIC_REQUISITION;
            if (AccessoryRequisitionController.class.isAssignableFrom(type)) return ACCESSORY_REQUISITION;
            if (ProductionOrderController.class.isAssignableFrom(type)) return PRODUCTION_ORDER;
        }
        return null;
    }
}
