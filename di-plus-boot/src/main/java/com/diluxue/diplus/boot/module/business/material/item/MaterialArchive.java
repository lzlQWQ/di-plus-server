package com.diluxue.diplus.boot.module.business.material.item;

import com.diluxue.diplus.boot.module.business.material.item.controller.admin.MaterialAccessoryController;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.business.design.controller.admin.PageRecordController;
import java.util.Map;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

/** 根据 Spring 匹配的控制器决定档案边界，忽略客户端传入的类型。 */
public enum MaterialArchive {
    FABRIC("materialItem", "material:item:", DataScopeTypeEnum.MATERIAL_ITEM),
    ACCESSORY("materialAccessory", "material:accessory:", DataScopeTypeEnum.MATERIAL_ACCESSORY);

    public final String resource;
    public final String permission;
    public final DataScopeTypeEnum scope;

    MaterialArchive(String resource, String permission, DataScopeTypeEnum scope) {
        this.resource = resource;
        this.permission = permission;
        this.scope = scope;
    }

    public static MaterialArchive of(Boolean accessory) {
        return Boolean.TRUE.equals(accessory) ? ACCESSORY : FABRIC;
    }

    private static final ThreadLocal<MaterialArchive> IMPORT_TARGET = new ThreadLocal<>();

    /** 仅供已逐类复核操作和字段权限的订单用料建档调用。事务异常同样恢复原档案上下文。 */
    public <T> T withImportTarget(java.util.function.Supplier<T> work) {
        var previous = IMPORT_TARGET.get();
        IMPORT_TARGET.set(this);
        try {
            return work.get();
        } finally {
            if (previous == null) IMPORT_TARGET.remove();
            else IMPORT_TARGET.set(previous);
        }
    }

    public static MaterialArchive current() {
        if (IMPORT_TARGET.get() != null) return IMPORT_TARGET.get();
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs
                && attrs.getRequest().getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE) instanceof HandlerMethod target
                && (MaterialAccessoryController.class.isAssignableFrom(target.getBeanType())
                    // 仅已匹配的 Webhook 路径可以按业务模块切换档案边界，禁止请求体覆盖。
                    || PageRecordController.class.isAssignableFrom(target.getBeanType())
                        && PageRecordController.bindsResource(target.getMethod())
                        && attrs.getRequest().getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> variables
                        && ACCESSORY.resource.equals(variables.get("kind")))) return ACCESSORY;
        return FABRIC;
    }

    public boolean accessory() {
        return this == ACCESSORY;
    }
}
