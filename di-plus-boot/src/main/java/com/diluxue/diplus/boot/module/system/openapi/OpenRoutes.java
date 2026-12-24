package com.diluxue.diplus.boot.module.system.openapi;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.controller.admin.SupplyController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.*;
import java.util.stream.Stream;

/** 实际映射和授权清单使用同一来源。仅业务域受控入口，系统管理、登录和内部支撑默认排除。 */
@Component
public class OpenRoutes {
    private final RequestMappingHandlerMapping mappings;

    public OpenRoutes(@Lazy @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings) {
        this.mappings = mappings;
    }

    public record Route(String key, String group, String title, List<String> permissions, boolean any) {
        boolean allowed(List<String> granted) {
            return granted != null && !permissions.isEmpty() &&
                    (any ? permissions.stream().anyMatch(granted::contains) : granted.containsAll(permissions));
        }
    }

    public List<Route> catalog() {
        Map<String,Route> all = new TreeMap<>();
        mappings.getHandlerMethods().forEach((mapping, method) -> {
            for (var verb : mapping.getMethodsCondition().getMethods()) {
                for (String path : mapping.getPatternValues()) {
                    if (method.getBeanType() == SupplyController.class) {
                        for (var kind : SupplyKind.values()) {
                            for (String action : path.contains("{transition}") ?
                                    List.of("approve","void","disable","enable","reverse","post") : List.of("")) {
                                Route r = describe(method, verb.name(), path, kind.name(), action);
                                if (r != null) all.put(r.key(), r);
                            }
                        }
                    } else {
                        Route r = describe(method, verb.name(), path, "", "");
                        if (r != null) all.put(r.key(), r);
                    }
                }
            }
        });
        return List.copyOf(all.values());
    }

    public Route resolve(HttpServletRequest request, HandlerMethod method) {
        Object path = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        Map<?,?> vars = (Map<?,?>) request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        return describe(method,request.getMethod(),String.valueOf(path),
                vars == null ? "" : Objects.toString(vars.get("kind"),""),
                vars == null ? "" : Objects.toString(vars.get("transition"),""));
    }

    private Route describe(HandlerMethod method,String verb,String path,String kind,String action) {
        Class<?> type = method.getBeanType();
        if (!type.getPackageName().startsWith("com.diluxue.diplus.boot.module.business.") ||
                !path.startsWith("/admin/") || !List.of("GET","PUT","POST","DELETE","PATCH").contains(verb)) return null;
        String key = verb + " " + path;
        if (type == SupplyController.class) {
            SupplyKind k = Stream.of(SupplyKind.values()).filter(v -> v.name().equals(kind)).findFirst().orElse(null);
            if (k == null) return null;
            if (method.getMethod().getName().equals("queryReferences") && k != SupplyKind.Warehouse && k != SupplyKind.Subject) return null;
            String op = switch (method.getMethod().getName()) {
                case "executeTransition" -> action;
                case "querySnapshot", "queryVersions" -> "transfer";
                case "queryInventory" -> "inventory";
                default -> verb.equals("GET") ? "query" : verb.equals("POST") ? "add" : "update";
            };
            if ("inventory".equals(op) && k != SupplyKind.Inbound || "transfer".equals(op) && k != SupplyKind.Bom
                    || "post".equals(op) && !k.posting || "reverse".equals(op) && k.archive()
                    || ("enable".equals(op) || "disable".equals(op)) && !k.archive()) return null;
            key = key.replace("{kind}",kind).replace("{transition}",action);
            String title = switch (op) {
                case "query" -> path.endsWith("/page") ? "列表" : path.contains("options") ? "选项" : "详情";
                case "transfer" -> "版本带入";
                case "add" -> "新建";
                case "update" -> "修改";
                case "inventory" -> "库存台账";
                case "approve" -> "审核";
                case "void" -> "作废";
                case "post" -> "过账";
                case "reverse" -> "冲销";
                case "enable" -> "启用";
                case "disable" -> "停用";
                default -> null;
            };
            return title == null ? null : new Route(key,k.title,title,List.of(k.permission+op),false);
        }
        var grant = method.getMethodAnnotation(SaCheckPermission.class);
        if (grant == null || grant.value().length == 0 || grant.orRole().length > 0) return null;
        var operation = method.getMethodAnnotation(Operation.class);
        var tag = type.getAnnotation(Tag.class);
        return new Route(key, tag == null ? grant.value()[0].replaceFirst(":[^:]+$","") : tag.name(),
                operation == null ? method.getMethod().getName() : operation.summary(),
                List.of(grant.value()),grant.mode() == SaMode.OR);
    }
}