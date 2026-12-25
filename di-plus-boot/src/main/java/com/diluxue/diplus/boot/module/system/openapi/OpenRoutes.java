package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.boot.module.business.design.controller.admin.PageRecordController;
import com.diluxue.diplus.boot.module.business.sample.controller.admin.SampleController;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import org.springframework.beans.factory.SmartInitializingSingleton;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.code.UserErrorCode;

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
public class OpenRoutes implements SmartInitializingSingleton {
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

    record Binding(Route route, HandlerMethod handler) {}
    private Map<String,Binding> bindings = Map.of();

    /** 只为有业务授权声明的处理方法注册同一处理链的外部入口。绝不转发任意路径。 */
    @Override
    public void afterSingletonsInstantiated() {
        Map<String,Binding> all = new TreeMap<>();
        mappings.getHandlerMethods().forEach((mapping, method) -> {
            for (var verb : mapping.getMethodsCondition().getMethods()) {
                for (String original : mapping.getPatternValues()) {
                    if (!original.startsWith("/admin/")) continue;
                    String path = "/openapi/" + original.substring("/admin/".length());
                    int before = all.size();
                    if (method.getBeanType() == PageRecordController.class) {
                        for (var module : PageModule.values()) {
                            Route r=describe(method,verb.name(),path,module.name(),"");
                            if (r!=null) all.put(r.key(),new Binding(r,method));
                        }
                    } else if (method.getBeanType() == SampleController.class) {
                        for (var sample : SampleKind.values()) {
                            for (String action : path.contains("{transition}") ? List.of("approve","void","return") : List.of("")) {
                                Route r=describe(method,verb.name(),path,sample.name(),action);
                                if(r!=null) all.put(r.key(),new Binding(r,method));
                            }
                        }
                    } else if (method.getBeanType() == SupplyController.class) {
                        for (var kind : SupplyKind.values()) {
                            for (String action : path.contains("{transition}") ?
                                    List.of("approve","void","disable","enable","reverse","post") : List.of("")) {
                                Route r = describe(method, verb.name(), path, kind.name(), action);
                                if (r != null) all.put(r.key(), new Binding(r,method));
                            }
                        }
                    } else {
                        Route r = describe(method, verb.name(), path, "", "");
                        if (r != null) all.put(r.key(), new Binding(r,method));
                    }
                    if (before != all.size()) {
                        mappings.registerMapping(mapping.mutate().paths(path).methods(verb).build(),
                                method.getBean(), method.getMethod());
                    }
                }
            }
        });
        bindings = Collections.unmodifiableMap(all);
    }

    public List<Route> catalog() {
        return bindings.values().stream().map(Binding::route).toList();
    }

    Binding binding(String key) {
        Binding binding = bindings.get(key);
        if (binding == null) throw new BusinessException(UserErrorCode.PARAM_ERROR,"未登记的开放接口");
        return binding;
    }

    public Route resolve(HttpServletRequest request, HandlerMethod method) {
        Object path = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        Map<?,?> vars = (Map<?,?>) request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        Route match = describe(method,request.getMethod(),String.valueOf(path),
                vars == null ? "" : Objects.toString(vars.get("kind"),""),
                vars == null ? "" : Objects.toString(vars.get("transition"),""));
        if (match == null) return null;
        Binding registered = bindings.get(match.key());
        return registered != null && registered.handler().getMethod().equals(method.getMethod()) ? registered.route() : null;
    }

    private Route describe(HandlerMethod method,String verb,String path,String kind,String action) {
        Class<?> type = method.getBeanType();
        if (!type.getPackageName().startsWith("com.diluxue.diplus.boot.module.business.") ||
                !path.startsWith("/openapi/") || !List.of("GET","PUT","POST","DELETE","PATCH").contains(verb)) return null;
        String key = verb + " " + path;
        if (type == PageRecordController.class) {
            var m=Stream.of(PageModule.values()).filter(v -> v.name().equals(kind)).findFirst().orElse(null);
            if (m==null || m.projection() && !"GET".equals(verb)) return null;
            if (path.endsWith("/webhook-rows") || path.endsWith("/webhook-sections")) return null;
            if (path.endsWith("/webhook-events")) {
                if (m.original() || m.projection()) return null;
                return new Route(key.replace("{kind}",kind),m.group(),m.title+"按钮通知",
                        List.of(m.queryPermission(),m.webhookPermission(),"system:webhook:send"),false);
            }
            var permissions=new ArrayList<String>();
            permissions.add(m.queryPermission());
            if (m.projection()) permissions.add(PageModule.valueOf(m.source).queryPermission());
            if (!"GET".equals(verb)) {
                permissions.add(m.updatePermission());
                if (m.supply()!=null && m.supply().requiresTransfer()) permissions.add(m.prefix+"transfer");
            }
            if (path.endsWith("/export")) {
                permissions.add(m.prefix+"export");
                if (m.projection()) permissions.add(PageModule.valueOf(m.source).prefix+"export");
            }
            if (path.endsWith("/import")) permissions.add(m.prefix+"import");
            return new Route(key.replace("{kind}",kind),m.group(),method.getMethodAnnotation(Operation.class).summary(),
                    List.copyOf(permissions),false);
        }
        if (type == SampleController.class) {
            var sample=Stream.of(SampleKind.values()).filter(k->k.name().equals(kind)).findFirst().orElse(null);
            if (sample==null) return null;
            String op=switch(method.getMethod().getName()) {
                case "queryPage","queryDetail","queryOptions" -> "query";
                case "createRecord" -> "add";
                case "updateRecord" -> "update";
                case "executeTransition" -> action;
                default -> "";
            };
            if (!Set.of("query","add","update","approve","void","return").contains(op)
                    || op.equals("return") && sample!=SampleKind.loan) return null;
            String title=switch(op){
                case "approve" -> "审核";
                case "void" -> "作废";
                case "return" -> "登记归还";
                default -> method.getMethodAnnotation(Operation.class).summary().replace("样衣业务单据",sample.title).replace("样衣单据",sample.title);
            };
            var permissions = new ArrayList<String>();
            permissions.add(sample.permission+op);
            if (!"query".equals(op)) permissions.add(sample.permission+"query");
            if (sample==SampleKind.wage && "approve".equals(op)) permissions.add(sample.permission+"amount");
            return new Route(key.replace("{kind}",kind).replace("{transition}",action),sample.title,title,
                    List.copyOf(permissions),false);
        }
        if (type == SupplyController.class) {
            SupplyKind k = Stream.of(SupplyKind.values()).filter(v -> v.name().equals(kind)).findFirst().orElse(null);
            if (k == null) return null;
            if (method.getMethod().getName().equals("queryReferences") && k != SupplyKind.Subject) return null;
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
                case "query" -> path.endsWith("/page") ? "列表" : path.endsWith("/{field}") ? "关联字段选项" : path.contains("options") ? "档案选项" : "详情";
                case "transfer" -> path.endsWith("/versions") ? "可选版本" : "版本快照";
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
            if (title == null) return null;
            // 动态单据的入口权限由业务服务组合校验，授权目录必须列出同样的必选项。
            var permissions = new ArrayList<String>();
            permissions.add(k.permission+op);
            if ("inventory".equals(op)) {
                permissions.add("basic:warehouse:query");
            } else if (!"query".equals(op)) {
                permissions.add(k.permission+"query");
                if (("add".equals(op) || "update".equals(op)) && k.requiresTransfer()) {
                    permissions.add(k.permission+"transfer");
                }
                if ("transfer".equals(op)) {
                    permissions.add("order:productionorder:query");
                    permissions.add("product:item:query");
                }
            }
            return new Route(key,k.title,title,List.copyOf(permissions),false);
        }
        var grant = method.getMethodAnnotation(SaCheckPermission.class);
        if (grant == null || grant.value().length == 0 || grant.orRole().length > 0) return null;
        var operation = method.getMethodAnnotation(Operation.class);
        var tag = type.getAnnotation(Tag.class);
        return new Route(key, tag == null ? grant.value()[0].replaceFirst(":[^:]+$","") : tag.name(),
                operation == null ? method.getMethod().getName() : operation.summary(),
                List.of(grant.value()),grant.mode() == SaMode.OR);
    }

    /** 分类统计与模块列表共用同一筛选条件，统计不包含接口正文。 */
    public record Group(String name, String category, long count) {}

    private String category(String key) {
        String[] path = key.split("/");
        return switch (path[2]) {
            case "pageFields" -> {
                var module=PageModule.valueOf(path[3]);
                String area=module.prefix.split(":")[0];
                yield category("GET /openapi/"+area+"/"+module.kind);
            }
            case "sample" -> path[3].equals("wage") ? "财务结算" : "报价与样衣";
            case "basic" -> "基础档案";
            case "product" -> "款号管理";
            case "material" -> "物料管理";
            case "order" -> "订单与采购";
            case "process" -> "工序档案";
            case "partner", "customer" -> "往来单位";
            case "supply" -> switch (SupplyKind.valueOf(path[3])) {
                case Payment, Settlement, Subject -> "财务结算";
                case Bom, Substitute, Schedule, Progress, Rate, Outsource, Accept -> "生产执行";
                default -> "仓储与库存";
            };
            default -> throw new IllegalStateException("请为新业务路径配置开放平台分类 " + key);
        };
    }

    public List<Group> groups(String keyword,String verb) {
        return filtered(keyword,verb).collect(java.util.stream.Collectors.groupingBy(Route::group)).entrySet().stream()
                .map(e -> new Group(e.getKey(),category(e.getValue().getFirst().key()),e.getValue().size()))
                .sorted(Comparator.comparing(Group::category).thenComparing(Group::name)).toList();
    }

    public List<Route> module(String group,String keyword,String verb) {
        return filtered(keyword,verb).filter(r -> r.group().equals(group)).toList();
    }

    private Stream<Route> filtered(String keyword,String verb) {
        String q = keyword.trim().toLowerCase(Locale.ROOT);
        return bindings.values().stream().map(Binding::route)
                .filter(r -> verb.isBlank() || r.key().startsWith(verb + " "))
                .filter(r -> q.isEmpty() || (r.key()+" "+r.title()+" "+r.group()+" "+category(r.key())+" "+String.join(" ",r.permissions()))
                        .toLowerCase(Locale.ROOT).contains(q));
    }
}
