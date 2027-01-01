package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.boot.module.business.cooperation.controller.admin.BuyReceiptTraceController;
import com.diluxue.diplus.boot.module.business.cooperation.controller.admin.CooperationAdjustmentController;
import com.diluxue.diplus.boot.module.business.cooperation.controller.admin.CooperationController;
import com.diluxue.diplus.boot.module.business.cooperation.controller.admin.CooperationExcelController;
import com.diluxue.diplus.boot.module.business.cooperation.controller.admin.CooperationRowController;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.design.controller.admin.PageRecordController;
import com.diluxue.diplus.boot.module.business.externalrecord.controller.admin.ExternalRecordController;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordModule;
import com.diluxue.diplus.boot.module.system.design.PrintPreviewService;
import com.diluxue.diplus.boot.module.business.finance.controller.admin.FinanceController;
import com.diluxue.diplus.boot.module.business.finance.controller.admin.FinanceExcelController;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.mps.controller.admin.MpsController;
import com.diluxue.diplus.boot.module.business.material.pricing.controller.admin.MaterialPricingController;
import com.diluxue.diplus.boot.module.business.mps.controller.admin.MpsExcelController;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.notice.controller.admin.NoticeController;
import com.diluxue.diplus.boot.module.business.notice.controller.admin.NoticeExcelController;
import com.diluxue.diplus.boot.module.business.notice.controller.admin.NoticeRowController;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.business.sales.controller.admin.SalesController;
import com.diluxue.diplus.boot.module.business.sales.controller.admin.SalesExcelController;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.business.sample.controller.admin.SampleController;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockDispatchController;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockExcelController;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockReportController;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockRowController;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportKind;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import org.springframework.beans.factory.SmartInitializingSingleton;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.code.UserErrorCode;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.controller.admin.DeliveryExcelController;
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
    /** 销售出库的价格、财务和签收分开授权，模板本身不授予任何动作。 */
    private static final Map<String, String> SALES_REVIEWS = Map.of("priceReview", "价格审核", "undoPriceReview", "撤销价格审核",
            "financeReview", "财务审核", "undoFinanceReview", "撤销财务审核", "receive", "签收", "undoReceive", "撤销签收");
    /** 调拨仅支持以下整批动作。强制审核、删单和反审核不能借用批量路径。 */
    private static final Map<String, String> TRANSFER_BATCHES = Map.of("approve", "批量审核", "post", "合并过账",
            "reverse", "批量冲销", "void", "批量作废");
    /** 询报价的状态动作逐条列出，未经登记的新动作不会继承任何开放授权。 */
    private static final Map<String, String> PRICING_ACTIONS = Map.of("submit", "批量提交", "withdraw", "批量撤回",
            "approve", "批量审核", "unapprove", "批量撤审", "finance", "批量财审",
            "unfinance", "批量撤销财审", "sync", "批量同步", "unsync", "批量撤销同步");
    private final RequestMappingHandlerMapping mappings;

    public OpenRoutes(@Lazy @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings) {
        this.mappings = mappings;
    }

    public record Route(String key, String group, String title, List<String> permissions, boolean any) {
        /** 档案同步接口只允许应用以自身账号调用。 */
        boolean isArchiveSync() {
            return key.contains(" /openapi/archive-sync/");
        }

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
                    if (method.getBeanType() == ExternalRecordController.class) {
                        // 无页面字段的档案和报表也可以单独登记外部已办，统一使用已办模块清单。
                        for (var module : ExternalRecordModule.values()) {
                            var route = describe(method, verb.name(), path, module.name(), "");
                            if (route != null) all.put(route.key(), new Binding(route, method));
                        }
                    } else if (method.getBeanType() == PageRecordController.class) {
                        for (var module : PageModule.values()) {
                            Route r=describe(method,verb.name(),path,module.name(),"");
                            if (r!=null) all.put(r.key(),new Binding(r,method));
                        }
                    } else if (cooperationController(method.getBeanType())) {
                        // 同一个 MVC 入口按单据与合法动作展开，根单不会注册过账或冲销。
                        for (var document : CooperationKind.values()) {
                            // 普通接口没有状态变量，只需登记一次。
                            for (String action : path.contains("{transition}") ? document.transitions() : List.of("")) {
                                // 登记实际处理器，运行时按同样的单据和动作重新识别。
                                Route route = describe(method, verb.name(), path, document.name(), action);
                                if (route != null) all.put(route.key(), new Binding(route, method));
                            }
                        }
                    } else if (financeController(method.getBeanType())) {
                        // 财务单据共用控制器，按真实单据逐个展开允许的动作，禁止复用未展开的授权键。
                        for (var document : FinanceKind.values()) {
                            // 对账动作和原单流转分别展开，作废核销绝不沿用作废原单的授权。
                            var actions = path.contains("{matchAction}") ? List.of("confirm", "withdraw", "void")
                                    : path.contains("{transition}") ? document.transitions() : List.of("");
                            for (String action : actions) {
                                // 注册与网关重新解析时使用同一套类型和路径校验。
                                var route = describe(method, verb.name(), path, document.name(), action);
                                if (route != null) all.put(route.key(), new Binding(route, method));
                            }
                        }
                    } else if (stockController(method.getBeanType())) {
                        // 原始映射保留正则，应用授权按实际单据和动作分别登记。
                        for (var document : StockKind.values()) {
                            for (String action : path.contains("{transition}") ? document.transitions() : List.of("")) {
                                var route = describe(method, verb.name(), path, document.name(), action);
                                if (route != null) all.put(route.key(), new Binding(route, method));
                            }
                        }
                    } else if (method.getBeanType() == StockReportController.class) {
                        // 仓库报表只有读取路径，不能复用单据动作。
                        for (var report : StockReportKind.values()) {
                            var route = describe(method, verb.name(), path, report.name(), "");
                            if (route != null) all.put(route.key(), new Binding(route, method));
                        }
                    } else if (noticeController(method.getBeanType())) {
                        // 面辅料共用控制器，逐个登记可用的单据、操作，授权键不保留 kind 或 transition。
                        for (var notice : NoticeKind.values()) {
                            // 只有状态操作展开动作，避免普通接口被重复登记。
                            for (String action : path.contains("{transition}") ? notice.transitions() : List.of("")) {
                                // 入口注册和真实请求执行共用白名单，禁止仅靠面辅料任一权限调用另一品类。
                                var route = describe(method, verb.name(), path, notice.name(), action);
                                if (route != null) all.put(route.key(), new Binding(route, method));
                            }
                        }
                    } else if (method.getBeanType() == MpsController.class && path.contains("{transition}")) {
                        // 制单流转只允许业务已登记动作。
                        for (String action : MpsService.TRANSITIONS) {
                            // 保留原 MVC 处理器，最终以具体动作授权。
                            var route = describe(method, verb.name(), path, "", action);
                            if (route != null) all.put(route.key(), new Binding(route, method));
                        }
                    } else if (method.getBeanType() == StockDispatchController.class
                            && path.equals("/openapi/stock/transfer/batch-transitions/{transition}")) {
                        // 使用和真实请求相同的解析方法，一个动作对应一个应用授权键。
                        for (String action : TRANSFER_BATCHES.keySet()) {
                            // 未经许可的请求方法不登记映射。
                            var route = describe(method, verb.name(), path, "", action);
                            if (route != null) all.put(route.key(), new Binding(route, method));
                        }
                    } else if (path.equals("/openapi/stock/sale/reviews/{review}")) {
                        for (String review : SALES_REVIEWS.keySet()) {
                            var route = describe(method, verb.name(), path, "", review);
                            if (route != null) all.put(route.key(), new Binding(route, method));
                        }
                    } else if (method.getBeanType() == MaterialPricingController.class && path.endsWith("/reviews/{action}")) {
                        for (String action : PRICING_ACTIONS.keySet()) {
                            var route = describe(method, verb.name(), path, "", action);
                            if (route != null) all.put(route.key(), new Binding(route, method));
                        }
                    } else if (method.getBeanType() == SalesController.class && path.contains("{transition}")) {
                        // 销售订单按服务允许的动作分别授权，不能复用未展开的流转模板。
                        for (String action : SalesService.TRANSITIONS) {
                            var route = describe(method, verb.name(), path, "", action);
                            if (route != null) all.put(route.key(), new Binding(route, method));
                        }
                    } else if (method.getBeanType() == SampleController.class) {
                        for (var sample : SampleKind.values()) {
                            for (String action : path.contains("{transition}") ? sample.transitions() : List.of("")) {
                                Route r=describe(method,verb.name(),path,sample.name(),action);
                                if(r!=null) all.put(r.key(),new Binding(r,method));
                            }
                        }
                    } else if (method.getBeanType() == SupplyController.class || method.getBeanType() == DeliveryExcelController.class) {
                        for (var kind : SupplyKind.values()) {
                            for (String action : path.contains("{transition}") ?
                                    List.of("approve","void","disable","enable","reverse","post",
                                            "forceApprove", "financeApprove", "financeReverse", "shortageCount",
                                            "submit", "unsubmit", "reject") : List.of("")) {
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
                vars == null ? "" : Objects.toString(vars.get(vars.containsKey("matchAction") ? "matchAction"
                        : vars.containsKey("review") ? "review"
                        : method.getBeanType() == MaterialPricingController.class ? "action" : "transition"), ""));
        if (match == null) return null;
        Binding registered = bindings.get(match.key());
        return registered != null && registered.handler().getMethod().equals(method.getMethod()) ? registered.route() : null;
    }

    private Route describe(HandlerMethod method,String verb,String path,String kind,String action) {
        Class<?> type = method.getBeanType();
        if (!type.getPackageName().startsWith("com.diluxue.diplus.boot.module.business.") ||
                !path.startsWith("/openapi/") || !List.of("GET","PUT","POST","DELETE","PATCH").contains(verb)) return null;
        // 公司自动化策略只能由管理端维护，不能因增加控制器权限注解而被登记。
        if (path.equals("/openapi/automation") || path.startsWith("/openapi/automation/")) return null;
        String key = verb + " " + path;
        // 批量扫码使用各方法的权限注解，不继承调拨过账或销售出库的授权。
        if (type == StockDispatchController.class && !Set.of("POST /openapi/stock/transfer/scan-previews",
                "POST /openapi/stock/transfer/frame-previews", "POST /openapi/stock/otherout/frame-previews").contains(key)) {
            if (key.equals("POST /openapi/stock/transfer/batch-transitions/{transition}")) {
                // 仅展开允许整批办理的动作，拒绝被构造的其他单张操作名。
                if (!TRANSFER_BATCHES.containsKey(action)) return null;
                return new Route(key.replace("{transition}", action), StockKind.transfer.title, TRANSFER_BATCHES.get(action),
                        List.of("stock:transfer:query", "basic:warehouse:query", "stock:transfer:" + action), false);
            }
            // 复核只作用于当前销售出库单。转单还须具备目标权限。
            if (key.equals("POST /openapi/stock/sale/reviews/{review}")) {
                if (!SALES_REVIEWS.containsKey(action)) return null;
                return new Route(key.replace("{review}", action), StockKind.sale.title, SALES_REVIEWS.get(action),
                        List.of("stock:sale:query", "basic:warehouse:query", "stock:sale:" + action), false);
            }
            String mode = switch (key) {
                case "POST /openapi/stock/allocate/shipments" -> "ship";
                case "POST /openapi/stock/allocate/packages" -> "pack";
                case "POST /openapi/stock/allocate/transfers" -> "relocate";
                default -> null;
            };
            if (mode == null) return null;
            var needed = new ArrayList<>(List.of("stock:allocate:query", "basic:warehouse:query", "stock:allocate:" + mode));
            needed.addAll(mode.equals("relocate")
                    ? List.of("stock:allocate:close", "stock:transfer:query", "stock:transfer:add")
                    : List.of("stock:sale:transfer", "stock:sale:query", "stock:sale:add"));
            return new Route(key, StockKind.allocate.title, method.getMethodAnnotation(Operation.class).summary(),
                    List.copyOf(needed), false);
        }
        // 已办记录使用独立的授权键。不能由页面字段写入权推断，也不开放后台的模块枚举。
        if (type == ExternalRecordController.class) {
            return externalRecordRoute(key, kind, method);
        }
        if (type == PageRecordController.class) {
            var m=Stream.of(PageModule.values()).filter(v -> v.name().equals(kind)).findFirst().orElse(null);
            if (m==null || m.projection() && !"GET".equals(verb)) return null;
            if (key.equals("GET /openapi/pageFields/{kind}/references")) {
                // 只读引用有独立路径。工作簿、打印或查询字段定义的授权均不能代替本路径。
                if (!m.references()) return null;
                Set<String> required = new LinkedHashSet<>();
                required.add(m.queryPermission());
                if (m.projection()) required.add(PageModule.valueOf(m.source).queryPermission());
                // 只声明连空列请求也必查的操作。关联对象二选一、逐行可见性及其他接口授权仍由业务服务判断。
                if (m.stock() != null || m == PageModule.productPriceRatio || m == PageModule.supplyInventory
                        || m == PageModule.stockIncoming || m == PageModule.pieceStock) required.add("basic:warehouse:query");
                switch (m) {
                    case annualAllocation -> required.add("annual:plan:query");
                    case productLabel -> required.addAll(List.of("product:item:query", "product:barcode:query"));
                    case productPriceRatio -> required.add("product:category:query");
                    case productPattern, productItemRoute, supplyBom, supplySubstitute -> required.add("product:item:query");
                    case partnerSupplierAddress -> required.add("partner:supplier:query");
                    case basicLocation -> required.add("basic:warehouse:query");
                    case attendanceRecord, workpaySheet, workHours -> required.add("personnel:employee:query");
                    case personnelCapacity -> required.add("personnel:team:query");
                    case stockIncoming -> required.add("customer:archive:query");
                    case pieceStock -> required.add("cutting:plan:query");
                    case workstationPlan -> required.add("mps:order:query");
                    case dispatchJob -> required.addAll(List.of("cutting:plan:query", "personnel:employee:query", "process:operation:query"));
                    case cuttingPlan -> required.addAll(List.of("mps:order:query", "order:productionorder:query", "product:item:query"));
                    default -> { /* 其余来源的行级权限在原业务服务中复核。 */ }
                }
                return new Route(key.replace("{kind}", kind), m.group(), m.title + "引用字段", List.copyOf(required), false);
            }
            if (key.equals("GET /openapi/pageFields/{kind}/print-preview")) {
                // 预览单独授权，只开放支持打印的业务模块。
                if (!PrintPreviewService.MODULES.contains(m)) return null;
                return new Route(key.replace("{kind}", kind), m.group(), m.title + "打印预览",
                        m.stock() == null ? List.of(m.queryPermission(), m.prefix + "print")
                                : List.of(m.queryPermission(), "basic:warehouse:query", m.prefix + "print"), false);
            }
            // 业务域独立维护的扩展只提供定义和以上获准的只读操作。
            if (m.extensionOnly() && !key.equals("GET /openapi/pageFields/{kind}/extensions")) return null;
            // 仅映射既有页面接口，原生管理端的审计历史及按钮选行不得跟随模块自动展开。
            if (!Set.of("GET /openapi/pageFields/{kind}/extensions", "GET /openapi/pageFields/{kind}/page",
                    "GET /openapi/pageFields/{kind}/export", "PUT /openapi/pageFields/{kind}/values",
                    "POST /openapi/pageFields/{kind}/import", "POST /openapi/pageFields/{kind}/webhook-events").contains(key)) return null;
            // 排产三档禁止通用写入和主档文件入口，开放目录同步排除，只保留读取与按钮通知。
            if (m.aps() && (path.endsWith("/values") || path.endsWith("/export") || path.endsWith("/import"))) return null;
            // 库存页面字段、工作簿与按钮通知均要求来源仓库可查。
            var permissions=new ArrayList<String>();
            permissions.add(m.queryPermission());
            if (m.stock() != null) permissions.add("basic:warehouse:query");
            // 只补齐实际读取业务记录的动作。定义、写入、导入和通知保持原授权约定。
            if (path.endsWith("/page") || path.endsWith("/export")) {
                if (m == PageModule.basicLocation) permissions.add("basic:warehouse:query");
                if (m == PageModule.partnerSupplierAddress) permissions.add("partner:supplier:query");
            }
            if (path.endsWith("/webhook-events")) {
                if (m.original() || m.projection()) return null;
                permissions.add(m.webhookPermission());
                permissions.add("system:webhook:send");
                return new Route(key.replace("{kind}",kind),m.group(),m.title+"按钮通知",List.copyOf(permissions),false);
            }
            if (m.projection()) permissions.add(PageModule.valueOf(m.source).queryPermission());
            if (!"GET".equals(verb)) {
                permissions.add(m.updatePermission());
                if (m.supply()!=null && m.supply().requiresTransfer()) permissions.add(m.prefix+"transfer");
                // 对账和收付款在写回扩展字段时同样需要来源权限。
                if (m.finance() != null && m.finance().linked()) permissions.add(m.prefix + "source");
                // 外协子单修改动态字段也要求转单。加工单是否关联生产订单由业务层逐条核验。
                if (m.cooperation() != null && m.cooperation().posting) permissions.add(m.prefix + "transfer");
                // 必选来源单据的动态字段与主表同样要求转单，销售的可选配货由服务按原行复核。
                if (stockTransfer(m.stock())) permissions.add(m.prefix + "transfer");
            }
            if (path.endsWith("/export")) {
                permissions.add(m.prefix+"export");
                if (m.projection()) permissions.add(PageModule.valueOf(m.source).prefix+"export");
            }
            if (path.endsWith("/import")) permissions.add(m.prefix+"import");
            return new Route(key.replace("{kind}",kind),m.group(),method.getMethodAnnotation(Operation.class).summary(),
                    List.copyOf(permissions),false);
        }
        if (cooperationController(type)) {
            // 只接受枚举中的真实单据，不接收调用方自由拼接的权限前缀。
            var document = Stream.of(CooperationKind.values()).filter(k -> k.name().equals(kind)).findFirst().orElse(null);
            return document == null ? null : documentRoute(key, action, document, null, null);
        }
        if (financeController(type)) {
            // 财务只接受准确的枚举名称，错误大小写或其他单据前缀不能共享授权。
            var document = Stream.of(FinanceKind.values()).filter(k -> k.name().equals(kind)).findFirst().orElse(null);
            if (document == null) return null;
            // 来源科目和跨单核销都有独立的来源约束，不能误走普通单据读写。
            if (key.contains("/matches") || key.contains("/partners/")) return financeLink(key, action, document);
            // 动作、行导入和整单导入共用单据白名单，服务层另验往来方向和字段范围。
            return documentRoute(key, action, null, null, document);
        }
        if (stockController(type) || type == StockReportController.class) {
            // MVC 匹配结果包含类型正则。只在识别已登记的库存控制器后才归一化该段。
            String template = key.replaceFirst("/openapi/stock/\\{kind:[^}]+}", "/openapi/stock/{kind}");
            if (type == StockReportController.class) return reportRoute(template, kind);
            // 业务单据和只读报表分别校验类型，避免相同后缀串权。
            var document = Stream.of(StockKind.values()).filter(k -> k.name().equals(kind)).findFirst().orElse(null);
            return document == null ? null : documentRoute(template, action, null, document, null);
        }
        if (noticeController(type)) {
            // 严格匹配品类，未知值不生成权限键。
            var notice = Stream.of(NoticeKind.values()).filter(k -> k.name().equals(kind)).findFirst().orElse(null);
            return notice == null ? null : noticeRoute(key, action, method, notice);
        }
        if (type == MpsController.class || type == MpsExcelController.class) {
            // 制单来源选项和写入权限有差异，不按生产订单的授权推断。
            return mpsRoute(key, action, method);
        }
        if (type == MaterialPricingController.class && key.equals("PUT /openapi/material/pricing/reviews/{action}")) {
            // 每个审批阶段均有独立操作权限，不因能审核而默认允许财审、同步或撤销。
            if (!PRICING_ACTIONS.containsKey(action)) return null;
            return new Route(key.replace("{action}", action), type.getAnnotation(Tag.class).name(),
                    PRICING_ACTIONS.get(action), List.of("material:pricing:query", "material:pricing:" + action), false);
        }
        if (type == SalesController.class || type == SalesExcelController.class) {
            return salesRoute(key, action, method);
        }
        if (type == SampleController.class) {
            var sample=Stream.of(SampleKind.values()).filter(k->k.name().equals(kind)).findFirst().orElse(null);
            if (sample==null) return null;
            if (key.equals("GET /openapi/sample/{kind}/{id}/history")) {
                return new Route(key.replace("{kind}", kind), sample.title, "查询变更记录",
                        List.of(sample.permission + "query", "support:dataChangeLog:query"), false);
            }
            // 带图工作簿只存在于评审单，账户另需样品订单和款号来源权限。
            if (key.equals("GET /openapi/sample/{kind}/{id}/evidence-export")) {
                if (sample != SampleKind.review) return null;
                return new Route(key.replace("{kind}", kind), sample.title, "导出带图评审",
                        List.of(sample.permission + "query", sample.permission + "exportEvidence",
                                "sample:order:query", "product:item:query"), false);
            }
            // 动态列导入只预览已有行的修改，各品类和操作必须独立授权。
            if (key.equals("GET /openapi/sample/{kind}/{id}/row-fields/export")
                    || key.equals("POST /openapi/sample/{kind}/{id}/row-fields/import")) {
                boolean preview = key.endsWith("/import");
                String prefix = sample.permission;
                return new Route(key.replace("{kind}", kind), sample.title,
                        preview ? "预览明细动态列导入" : "导出明细动态列",
                        preview ? List.of(prefix + "query", prefix + "import", prefix + "update")
                                : List.of(prefix + "query", prefix + "export"), false);
            }
            String op=switch(method.getMethod().getName()) {
                case "queryPage","queryDetail","queryOptions" -> "query";
                case "createRecord" -> "add";
                case "updateRecord" -> "update";
                case "executeTransition" -> action;
                default -> "";
            };
            if (path.contains("{transition}") ? !sample.transitions().contains(op)
                    : !Set.of("query", "add", "update").contains(op)) return null;
            String title=switch(op){
                case "approve" -> "审核";
                case "revoke" -> "撤审";
                case "sendFactory" -> "登记送厂";
                case "cancelFactory" -> "撤销送厂";
                case "finance" -> "财审";
                case "unfinance" -> "撤销财审";
                case "reconsider" -> "复议";
                case "sign" -> "签署报价";
                case "unsign" -> "撤销签署报价";
                case "close" -> "结案";
                case "reopen" -> "反结案";
                case "void" -> "作废";
                case "return" -> "登记归还";
                default -> method.getMethodAnnotation(Operation.class).summary().replace("样衣业务单据",sample.title).replace("样衣单据",sample.title);
            };
            var permissions = new ArrayList<String>();
            permissions.add(sample.permission+op);
            if (!"query".equals(op)) permissions.add(sample.permission+"query");
            if (sample==SampleKind.wage && Set.of("approve", "revoke").contains(op)) permissions.add(sample.permission+"amount");
            return new Route(key.replace("{kind}",kind).replace("{transition}",action),sample.title,title,
                    List.copyOf(permissions),false);
        }
        if (type == SupplyController.class || type == DeliveryExcelController.class) {
            SupplyKind k = Stream.of(SupplyKind.values()).filter(v -> v.name().equals(kind)).findFirst().orElse(null);
            if (k == null) return null;
            // 送货工作簿只接受两种送货单，不能给其他供应链单据增加导入入口。
            if (type == DeliveryExcelController.class) return k.delivery() ? deliveryExcel(key, k) : null;
            if (method.getMethod().getName().equals("queryReferences") && k != SupplyKind.Subject) return null;
            if (k.delivery()) {
                // 发码、拆码、签收和撤签只限两类送货单。拆码同时生成新单并更新原单。
                String operation = switch (key) {
                    case "POST /openapi/supply/{kind}/delivery-barcodes" -> "barcode";
                    case "POST /openapi/supply/{kind}/delivery-splits" -> "split";
                    case "POST /openapi/supply/{kind}/delivery-signatures",
                            "GET /openapi/supply/{kind}/{id}/delivery-lots" -> "sign";
                    case "POST /openapi/supply/{kind}/delivery-cancellations",
                            "GET /openapi/supply/{kind}/{id}/delivery-signatures" -> "unsign";
                    default -> "";
                };
                if (!operation.isEmpty()) {
                    var permissions = new ArrayList<>(List.of(k.permission + "query", k.permission + operation));
                    if (operation.equals("split")) {
                        permissions.addAll(List.of(k.permission + "add", k.permission + "update",
                                k.permission + "transfer", k.permission + "barcode"));
                    }
                    return new Route(key.replace("{kind}", kind), k.title, method.getMethodAnnotation(Operation.class).summary(),
                            List.copyOf(permissions), false);
                }
            }
            if (k == SupplyKind.FabricQuality && action.equals("shortageCount")
                    && key.equals("POST /openapi/supply/{kind}/transitions/{transition}")) {
                return new Route(key.replace("{kind}", kind).replace("{transition}", action), k.title,
                        "短码转盘点", List.of(k.permission + "query", k.permission + action), false);
            }
            // 入库和工价分别授权财审，强制审核仅限入库。
            if (key.equals("POST /openapi/supply/{kind}/transitions/{transition}")
                    && (k == SupplyKind.Inbound && action.equals("forceApprove")
                    || (k == SupplyKind.Inbound || k == SupplyKind.Rate) && Set.of("financeApprove", "financeReverse").contains(action))) {
                var permissions = new ArrayList<>(List.of(k.permission + "query", k.permission + action));
                if (action.equals("forceApprove")) permissions.add(k.permission + "approve");
                String title = action.equals("forceApprove") ? "强制审核" : action.equals("financeApprove") ? "财审" : "撤销财审";
                return new Route(key.replace("{kind}", kind).replace("{transition}", action), k.title,
                        title, List.copyOf(permissions), false);
            }
            // 批量审核仅使用原单查询、审核和批量授权，无需新增或转单权。
            if (key.equals("POST /openapi/supply/{kind}/inspection-approvals")) {
                if (!k.inspection()) return null;
                return new Route(key.replace("{kind}", kind), k.title, "批量审核检验单",
                        List.of(k.permission + "query", k.permission + "batch", k.permission + "approve"), false);
            }
            boolean reservation = k == SupplyKind.Hold || k == SupplyKind.Transit;
            if (key.equals("POST /openapi/supply/{kind}/reservation-transitions/{transition}")) {
                // 只登记两类抵扣明确支持的动作，每个批量动作使用单独的应用授权键。
                String label = switch (action) {
                    case "approve" -> "批量审核";
                    case "void" -> "批量作废";
                    case "reverse" -> "批量冲销";
                    default -> "";
                };
                if (!reservation || label.isEmpty()) return null;
                return new Route(key.replace("{kind}", kind).replace("{transition}", action), k.title, label,
                        List.of(k.permission + "query", k.permission + action), false);
            }
            // 共享处理器按方法和完整路径限定，新增业务入口须先声明可用单据和动作。
            String op = switch (key) {
                case "GET /openapi/supply/{kind}/options", "GET /openapi/supply/{kind}/page",
                        "GET /openapi/supply/{kind}/{id}", "GET /openapi/supply/{kind}/options/{field}" -> "query";
                case "POST /openapi/supply/{kind}" -> "add";
                case "PUT /openapi/supply/{kind}" -> "update";
                // 工价单与检验单共用处理器，提交、撤回和驳回只对外开放工价单。
                case "POST /openapi/supply/{kind}/transitions/{transition}" ->
                        Set.of("approve", "void", "disable", "enable", "reverse", "post").contains(action)
                                || k == SupplyKind.Rate && Set.of("submit", "unsubmit", "reject").contains(action) ? action : "";
                case "GET /openapi/supply/{kind}/{id}/snapshot", "GET /openapi/supply/{kind}/versions" -> "transfer";
                case "GET /openapi/supply/{kind}/inventory" -> "inventory";
                case "GET /openapi/supply/{kind}/aql" -> k == SupplyKind.AccessoryQuality ? "query" : "";
                case "POST /openapi/supply/{kind}/deliveries" -> k.delivery() ? "add" : "";
                case "POST /openapi/supply/{kind}/frame-receipts" -> k == SupplyKind.Inbound ? "add" : "";
                case "GET /openapi/supply/{kind}/inspection-sources", "GET /openapi/supply/{kind}/inspections" -> k.inspection() ? "query" : "";
                case "GET /openapi/supply/{kind}/{id}/links" ->
                        k.delivery() || k.quality() || k == SupplyKind.Receipt || k == SupplyKind.Inbound || k == SupplyKind.Reject ? "query" : "";
                case "POST /openapi/supply/{kind}/batches" -> k.inspection() ? "batch" : reservation ? "add" : "";
                case "GET /openapi/supply/{kind}/statistics" -> k.inspection() ? "statistics" : "";
                case "GET /openapi/supply/{kind}/{id}/row-fields/export" -> k.inspection() ? "export" : "";
                case "POST /openapi/supply/{kind}/{id}/row-fields/import" -> k.inspection() ? "import" : "";
                default -> "";
            };
            if ("inventory".equals(op) && k != SupplyKind.Inbound || "transfer".equals(op) && k != SupplyKind.Bom
                    || "post".equals(op) && !k.posting || "reverse".equals(op) && k.archive()
                    || ("enable".equals(op) || "disable".equals(op)) && !k.archive()) return null;
            key = key.replace("{kind}",kind).replace("{transition}",action);
            String title = switch (op) {
                case "query" -> switch (path.substring(path.lastIndexOf('/') + 1)) {
                    case "page" -> "列表";
                    case "{field}" -> "关联字段选项";
                    case "options" -> "档案选项";
                    case "inspection-sources" -> "查询检验来源";
                    case "aql" -> "查询辅料抽检方案";
                    case "inspections" -> "按物料或采购单查询检验记录";
                    case "links" -> "查询关联单据";
                    default -> "详情";
                };
                case "batch" -> "批量新增检验单";
                case "statistics" -> "按日统计已审核检验单";
                case "export" -> "导出理化检验动态列";
                case "import" -> "预览理化检验动态列导入";
                case "transfer" -> path.endsWith("/versions") ? "可选版本" : "版本快照";
                case "add" -> path.endsWith("/deliveries") ? "按批次或卷号批量新建送货单"
                        : path.endsWith("/frame-receipts") ? "按框码批量新建采购入库草稿"
                        : path.endsWith("/batches") ? "批量新建抵扣单" : "新建";
                case "update" -> "修改";
                case "inventory" -> "库存台账";
                case "submit" -> "提交工价审批";
                case "unsubmit" -> "撤回工价审批";
                case "reject" -> "驳回工价审批";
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
            // 送货单选采购行、检验选人及出入库选来源均需转单权，普通列表与详情不附加。
            if (path.endsWith("/inspection-sources")
                    || path.endsWith("/options/{field}") && (k.delivery() || k.inspection() || k == SupplyKind.Inbound || k == SupplyKind.Reject)) {
                permissions.add(k.permission + "transfer");
            }
            // 批量检验与单张新增要求相同的录入及来源权，另需独立批量权限。
            if ("batch".equals(op)) permissions.addAll(List.of(k.permission + "add", k.permission + "transfer"));
            // 理化检验工作簿只生成已有行的编辑补丁，按检验单修改权复核来源。
            if ("import".equals(op)) permissions.addAll(List.of(k.permission + "update", k.permission + "transfer"));
            if ("inventory".equals(op)) {
                permissions.add("basic:warehouse:query");
            } else if (!"query".equals(op)) {
                permissions.add(k.permission+"query");
                if (("add".equals(op) || "update".equals(op)) && k.requiresTransfer()) {
                    permissions.add(k.permission+"transfer");
                }
                // 新增抵扣或领料必然占新需求。编辑时是否更换来源、扩大占用由服务按原单复核。
                if ("add".equals(op) && k.required.contains("demand")) {
                    permissions.addAll(List.of("order:materialplan:query", "order:materialplan:transfer"));
                }
                if ("transfer".equals(op)) {
                    permissions.add("order:productionorder:query");
                    permissions.add("product:item:query");
                }
            }
            return new Route(key,k.title,title,List.copyOf(permissions),false);
        }
        // 网页可先检查是否启用选商。外部系统还须获准选商，不向仅有应用凭据的调用方披露公司设置。
        if (key.equals("GET /openapi/srm/selection/status")) {
            // 与同一控制器的候选查询共享模块名，状态查询仍有自己的应用授权键。
            return new Route(key, type.getAnnotation(Tag.class).name(), method.getMethodAnnotation(Operation.class).summary(),
                    List.of("srm:selection:select"), false);
        }
        var grant = method.getMethodAnnotation(SaCheckPermission.class);
        if (grant == null || grant.value().length == 0 || grant.orRole().length > 0) return null;
        var operation = method.getMethodAnnotation(Operation.class);
        var tag = type.getAnnotation(Tag.class);
        // 档案反查共用处理器，按发起档案归类，物料记录不会落入款号目录。
        String group = switch (key) {
            case "POST /openapi/stock/transfer/scan-previews", "POST /openapi/stock/transfer/frame-previews" -> StockKind.transfer.title;
            case "POST /openapi/stock/otherout/frame-previews" -> StockKind.otherout.title;
            case "GET /openapi/product/item/{id}/usage" -> "款号档案";
            case "GET /openapi/material/item/{id}/usage" -> "物料管理·面料档案";
            case "GET /openapi/material/accessory/{id}/usage" -> "物料管理·辅料档案";
            default -> tag == null ? grant.value()[0].replaceFirst(":[^:]+$", "") : tag.name();
        };
        return new Route(key, group,
                operation == null ? method.getMethod().getName() : operation.summary(),
                List.of(grant.value()),grant.mode() == SaMode.OR);
    }

    /**
     * 外部已办记录仅按已登记的页面资源和六项业务操作对外授权。
     * 执行流程：核对路径和动作 -> 按页面解析查询权 -> 追加已办记录操作权限 -> 固化应用授权键。
     * @param key MVC 方法及路径模板
     * @param kind 页面资源名
     * @param method 已办记录控制器的实际处理方法
     * @return 对应业务模块内的独立授权项，未知资源或操作返回空
     */
    private Route externalRecordRoute(String key, String kind, HandlerMethod method) {
        // 只允许本地显式登记的页面，不能把管理端保留路径当作页面。
        var module = externalModule(kind);
        if (module == null) return null;
        // 读写均需模块和外部已办记录查询权限，撤销和恢复另行授权。
        String action = switch (key) {
            case "GET /openapi/external-record/{kind}/page", "GET /openapi/external-record/{kind}/{id}" -> "query";
            case "POST /openapi/external-record/{kind}" -> "add";
            case "PUT /openapi/external-record/{kind}" -> "edit";
            case "PUT /openapi/external-record/{kind}/withdrawal" -> "withdraw";
            case "PUT /openapi/external-record/{kind}/restoration" -> "restore";
            default -> null;
        };
        if (action == null) return null;
        // 保持与管理端的动作名称一致，页面标题区分同组的不同资源。
        var permissions = new LinkedHashSet<>(module.queryPermissions());
        permissions.add("system:externalRecord:query");
        if (!"query".equals(action)) permissions.add("system:externalRecord:" + action);
        return new Route(key.replace("{kind}", kind), "外部已办记录·" + module.group(),
                module.title() + " · " + method.getMethodAnnotation(Operation.class).summary(), List.copyOf(permissions), false);
    }

    /**
     * 开放授权、操作示例和字段模型共同使用同一份已办模块定义。
     * 执行流程：按实际资源名精确匹配 -> 返回已登记的模块，未知资源不开放。
     * @param kind 业务资源名
     * @return 对应的已办资源或空
     */
    static ExternalRecordModule externalModule(String kind) {
        return ExternalRecordModule.values().stream().filter(item -> item.name().equals(kind)).findFirst().orElse(null);
    }

    /**
     * 执行流程：检查制单入口 -> 按来源、转单和普通动作合并必要权限 -> 输出独立授权键。
     * @param key 请求方法与完整路径
     * @param action 制单动作，普通接口为空
     * @param method 从原始处理器取得中文说明
     * @return 制单接口，未登记的路径返回空
     */
    private Route mpsRoute(String key, String action, HandlerMethod method) {
        // 预览在编辑时还须复核当前草稿和更新权，在新建时另验双方转单权，由业务服务区分。
        var permissions = new ArrayList<>(List.of("mps:order:query", "order:productionorder:query", "product:item:query"));
        switch (key) {
            // 下游选择已审核制单只需双方来源查询，不借用从生产订单新建制单的转单权限。
            case "GET /openapi/mps/order/page", "GET /openapi/mps/order/{id}", "GET /openapi/mps/order/executions" -> {}
            case "GET /openapi/mps/order/options", "POST /openapi/mps/order",
                    "GET /openapi/mps/order/suit/candidates", "POST /openapi/mps/order/suit" ->
                    permissions.addAll(List.of("mps:order:add", "mps:order:transfer", "order:productionorder:transfer"));
            case "GET /openapi/mps/order/sources/{id}" -> {}
            case "POST /openapi/mps/order/batches" -> permissions.addAll(List.of("mps:order:add",
                    "mps:order:transfer", "mps:order:batch", "order:productionorder:transfer"));
            case "GET /openapi/mps/order/import-template", "POST /openapi/mps/order/imports/excel",
                    "POST /openapi/mps/order/imports" -> permissions.addAll(List.of("mps:order:add",
                            "mps:order:transfer", "mps:order:importDocument", "order:productionorder:transfer"));
            case "GET /openapi/mps/order/operations" -> permissions.add("process:operation:query");
            case "GET /openapi/mps/order/{id}/history" -> permissions.add("mps:order:history");
            case "GET /openapi/mps/order/exports", "GET /openapi/mps/order/{id}/row-fields/export" ->
                    permissions.add("mps:order:export");
            case "POST /openapi/mps/order/{id}/row-fields/import" ->
                    permissions.addAll(List.of("mps:order:import", "mps:order:update"));
            case "PUT /openapi/mps/order" -> permissions.add("mps:order:update");
            case "POST /openapi/mps/order/transitions/{transition}" -> {
                // 非法状态动作不能继承制单查询权。
                if (!MpsService.TRANSITIONS.contains(action)) return null;
                permissions.add("mps:order:" + action);
            }
            default -> { return null; }
        }
        // 子款候选与正式拆分都复核专门的拆单授权，普通制单转单权不能替代。
        if (key.endsWith("/suit/candidates") || key.endsWith("/suit")) permissions.add("mps:order:suit");
        // 区分审核、反审核、作废与删除，避免多项显示相同标题。
        String title = action.isEmpty() ? method.getMethodAnnotation(Operation.class).summary() : transitionTitle(action) + "生产制单";
        return new Route(key.replace("{transition}", action), "生产制单", title, List.copyOf(permissions), false);
    }

    /** 执行流程：比对通知单和整单工作簿控制器 -> 仅对声明的入口展开面辅料两套权限。 */
    private boolean noticeController(Class<?> type) {
        return type == NoticeController.class || type == NoticeExcelController.class || type == NoticeRowController.class;
    }

    /** 执行流程：按制单和通知的合法动作生成中文标题 -> 未识别的动作不参与目录登记。 */
    private String transitionTitle(String action) {
        return switch (action) {
            case "approve" -> "审核";
            case "unapprove" -> "反审核";
            case "allowCut" -> "允许开裁";
            case "cancelCut" -> "取消开裁";
            case "delete" -> "删除";
            case "void" -> "作废";
            case "allocate" -> "配库";
            case "autoAllot" -> "智能调拨";
            case "split" -> "拆批";
            case "undoSplit" -> "撤销拆批";
            case "autoIssue" -> "自动配库发料";
            case "forceOut" -> "强制出库申请";
            case "forceReview" -> "强制出库复核";
            case "undoForce" -> "撤回强制出库申请";
            case "countResidue" -> "余料盘点";
            case "close" -> "结案";
            case "reopen" -> "反结案";
            case "release" -> "取消配库";
            case "transfer" -> "转领料";
            default -> "";
        };
    }

    /**
     * 执行流程：比对完整方法和路径 -> 限制状态动作 -> 合并当前品类所需的查询和写权限。
     * @param key 真实 MVC 请求方法与路径
     * @param action 通知流转动作
     * @param method 原始处理方法，用于取得非流转入口的中文标题
     * @param notice 已核对的面料或辅料入口
     * @return 具体授权键，未登记的操作返回空
     */
    private Route noticeRoute(String key, String action, HandlerMethod method, NoticeKind notice) {
        // Excel 入口共用两种品类的 OR 注解，应用只接受当前品类的准确授权。
        String operation = switch (key) {
            case "GET /openapi/notice/{kind}/page", "GET /openapi/notice/{kind}/{id}", "GET /openapi/notice/{kind}/options" -> "query";
            case "GET /openapi/notice/{kind}/{id}/history" -> "history";
            case "POST /openapi/notice/{kind}" -> "add";
            case "PUT /openapi/notice/{kind}" -> "update";
            case "GET /openapi/notice/{kind}/exports", "GET /openapi/notice/{kind}/{id}/row-fields/export" -> "export";
            case "POST /openapi/notice/{kind}/{id}/row-fields/import" -> "import";
            case "GET /openapi/notice/{kind}/import-columns", "GET /openapi/notice/{kind}/import-template",
                    "POST /openapi/notice/{kind}/imports/excel", "POST /openapi/notice/{kind}/imports" -> "import";
            case "POST /openapi/notice/{kind}/transitions/{transition}" -> notice.transitions().contains(action) ? action : "";
            default -> "";
        };
        // 新增路径未复核前不对外授权。
        if (operation.isEmpty()) return null;
        // 当前品类的所有写入和导入均需能查询本单，来源和仓库由同一个服务再次检查。
        var permissions = new ArrayList<>(List.of(notice.permission + "query"));
        if (!operation.equals("query")) permissions.add(notice.permission + operation);
        // 原单动态明细为编辑预览，整单导入才是新增。
        if (operation.equals("import")) permissions.add(notice.permission + (key.endsWith("/row-fields/import") ? "update" : "add"));
        // 静态入口使用控制器标题，流转操作使用独立动作名。
        String title = action.isEmpty() ? method.getMethodAnnotation(Operation.class).summary() : transitionTitle(action) + notice.title;
        return new Route(key.replace("{kind}", notice.name()).replace("{transition}", action), notice.title, title,
                List.copyOf(permissions), false);
    }

    /**
     * 执行流程：匹配销售订单入口 -> 分解流转动作 -> 补齐可配货行、整单导入和导出的权限。
     * @param key 请求方法及原始路径
     * @param action 销售订单流转动作
     * @param method 实际控制器方法
     * @return 单独授权的销售接口，未登记路径或动作返回空
     */
    private Route salesRoute(String key, String action, HandlerMethod method) {
        // 查询可配货行会提供下游转单信息，不能复用普通详情的接口授权。
        String operation = switch (key) {
            case "GET /openapi/sales/order/page", "GET /openapi/sales/order/{id}", "GET /openapi/sales/order/{id}/history",
                    "GET /openapi/sales/order/{field}/options" -> "query";
            case "GET /openapi/sales/order/{id}/quotas" -> "transfer";
            case "GET /openapi/sales/order/{id}/production" -> "query";
            case "GET /openapi/sales/order/{id}/delivery", "GET /openapi/sales/order/{id}/closing-transfers" -> "delivery";
            case "GET /openapi/sales/order/{id}/piece-codes" -> "previewCodes";
            case "POST /openapi/sales/order/issue-codes" -> "issueCodes";
            case "POST /openapi/sales/order/discard-codes" -> "discardCodes";
            case "POST /openapi/sales/order/produce", "POST /openapi/sales/order/style-productions" -> "produce";
            case "POST /openapi/sales/order" -> "add";
            case "POST /openapi/sales/order/approveStyle" -> "approveStyle";
            case "POST /openapi/sales/order/unapproveStyle" -> "unapproveStyle";
            case "POST /openapi/sales/order/financeStyle" -> "financeStyle";
            case "POST /openapi/sales/order/unfinanceStyle" -> "unfinanceStyle";
            case "POST /openapi/sales/order/closeLine" -> "closeLine";
            case "POST /openapi/sales/order/reopenLine" -> "reopenLine";
            case "PUT /openapi/sales/order", "PUT /openapi/sales/order/adjust" -> "update";
            case "GET /openapi/sales/order/import-columns", "GET /openapi/sales/order/import-template",
                    "POST /openapi/sales/order/imports/excel", "POST /openapi/sales/order/imports" -> "import";
            case "GET /openapi/sales/order/exports", "GET /openapi/sales/order/{id}/row-fields/export" -> "export";
            case "POST /openapi/sales/order/{id}/row-fields/import" -> "import";
            case "POST /openapi/sales/order/transitions/{transition}" -> SalesService.TRANSITIONS.contains(action) ? action : "";
            default -> "";
        };
        if (operation.isEmpty()) return null;
        // 同一处理器的不同状态动作需要独立的目录标题。
        String title = switch (operation) {
            case "submit" -> "提交销售订单";
            case "withdraw" -> "撤回销售订单";
            case "finance" -> "财审销售订单";
            case "unfinance" -> "撤销销售订单财审";
            case "approve" -> "审核销售订单";
            case "unapprove" -> "反审核销售订单";
            case "close" -> "关闭销售订单未配余量";
            case "reopen" -> "恢复销售订单配货";
            case "void" -> "作废销售订单";
            default -> method.getMethodAnnotation(Operation.class).summary();
        };
        var permissions = new ArrayList<String>();
        permissions.add("sales:order:query");
        // 追溯同时要求目标查询。调整依据提交的字段在服务层另验调价或调量权限。
        if (key.endsWith("/closing-transfers")) {
            // 结案调拨按独立路由授权，不提高原交付跟踪的门槛。
            permissions.addAll(List.of("stock:allocate:query", "stock:transfer:query", "basic:warehouse:query"));
        }
        if (key.endsWith("/production")) permissions.add("order:productionorder:query");
        if (key.endsWith("-codes")) permissions.add("stock:packing:query");
        if (!operation.equals("query")) permissions.add("sales:order:" + operation);
        // 行级操作和对应的单据操作分别授权，不可用行级权限绕过整单动作授权。
        switch (operation) {
            case "approveStyle" -> permissions.add("sales:order:approve");
            case "unapproveStyle" -> permissions.add("sales:order:unapprove");
            case "financeStyle" -> permissions.add("sales:order:finance");
            case "unfinanceStyle" -> permissions.add("sales:order:unfinance");
            case "closeLine" -> permissions.add("sales:order:close");
            case "reopenLine" -> permissions.add("sales:order:reopen");
        }
        if (operation.equals("import")) permissions.add(key.endsWith("/row-fields/import") ? "sales:order:update" : "sales:order:add");
        return new Route(key.replace("{transition}", action), "销售订单", title, List.copyOf(permissions), false);
    }

    /**
     * 执行流程：核对送货工作簿路径 -> 单独登记导出或导入所需的权限 -> 固化面料或辅料授权键。
     * @param key 请求方法及原始路径
     * @param kind 已核对的送货单类型
     * @return 工作簿授权路由，未知路径返回空
     */
    private Route deliveryExcel(String key, SupplyKind kind) {
        String title = switch (key) {
            case "GET /openapi/supply/{kind}/import-columns" -> "查询可导入列";
            case "GET /openapi/supply/{kind}/import-template" -> "下载导入模板";
            case "POST /openapi/supply/{kind}/imports/excel" -> "上传导入文件";
            case "POST /openapi/supply/{kind}/imports" -> "提交纠错行";
            case "GET /openapi/supply/{kind}/exports" -> "导出送货单";
            default -> null;
        };
        if (title == null) return null;
        // 导入会创建送货单并占用采购行额度，模板和纠错入口沿用同一限制。
        String prefix = kind.permission;
        var permissions = key.endsWith("/exports") ? List.of(prefix + "query", prefix + "export")
                : List.of(prefix + "query", prefix + "import", prefix + "add", prefix + "transfer");
        return new Route(key.replace("{kind}", kind.name()), kind.title, title, permissions, false);
    }

    /**
     * 执行流程：比对单据、整单 Excel 和动态列控制器 -> 仅已登记类型使用外协授权目录。
     * @param type MVC 处理类型
     * @return 是否需要按外协单据展开授权
     */
    static boolean cooperationController(Class<?> type) {
        return type == CooperationController.class || type == CooperationExcelController.class
                || type == CooperationRowController.class || type == CooperationAdjustmentController.class
                || type == BuyReceiptTraceController.class;
    }

    /**
     * 执行流程：匹配库存单据、整单工作簿和明细工作簿处理器 -> 排除报表和其他入口。
     * @param type MVC 处理类型
     * @return 是否按库存单据展开
     */
    static boolean stockController(Class<?> type) {
        return type == StockController.class || type == StockExcelController.class || type == StockRowController.class;
    }

    /**
     * 执行流程：核对财务主单与工作簿处理器 -> 排除未登记的财务管理入口。
     * @param type MVC 处理类型
     * @return 是否按财务单据展开
     */
    static boolean financeController(Class<?> type) {
        return type == FinanceController.class || type == FinanceExcelController.class;
    }

    /**
     * 执行流程：按原单类型限制来源和目标 -> 区分关联查询与核销动作 -> 登记独立权限。
     * @param key MVC 方法和原始路径
     * @param action 核销状态动作
     * @param document 发起调用的财务单据
     * @return 授权路由，未开放的组合返回空
     */
    private Route financeLink(String key, String action, FinanceKind document) {
        // 往来单位主键、核销记录主键和财务单主键分别由业务层复核。
        String path = key.replace("{kind}", document.name()).replace("{matchAction}", action);
        // 查询来源科目须同时具备凭证科目查询权。
        String prefix = document.permission;
        if (key.equals("GET /openapi/finance/{kind}/partners/{id}/subject")) {
            return new Route(path, document.title, "查询往来单位凭证科目", List.of(prefix + "query", "supply:subject:query"), false);
        }
        // 收付款直接占用来源单，不参与异常费和预收款核销。
        if (document.cash()) return null;
        // 关联双方都能按各自权限读取历史，只有异常费和预收款能发起操作。
        var permissions = new ArrayList<>(List.of(prefix + "query", prefix + "matchQuery"));
        if (key.equals("GET /openapi/finance/{kind}/{id}/matches")) {
            return new Route(path, document.title, "查询关联核销记录", List.copyOf(permissions), false);
        }
        if (key.equals("GET /openapi/finance/{kind}/{id}/matches/exports")) {
            // 对端单据类型按每条关联读取，业务层同时复核其导出权。
            permissions.add(prefix + "export");
            return new Route(path, document.title, "导出关联核销记录", List.copyOf(permissions), false);
        }
        if (!document.matchSource()) return null;
        // 只允许后端明确声明的核销动作，阻止使用普通单据流转权限。
        String operation = switch (key) {
            case "GET /openapi/finance/{kind}/{id}/matches/candidates", "POST /openapi/finance/{kind}/matches" -> "matchAdd";
            case "PUT /openapi/finance/{kind}/matches" -> "matchUpdate";
            case "POST /openapi/finance/{kind}/matches/transitions/{matchAction}" -> switch (action) {
                case "confirm" -> "matchConfirm";
                case "withdraw" -> "matchWithdraw";
                case "void" -> "matchVoid";
                default -> "";
            };
            default -> "";
        };
        // 候选与新增权限相同，应用仍需逐个授权路径。
        String title = switch (operation) {
            case "matchAdd" -> key.endsWith("/candidates") ? "查询核销候选" : "新增核销草稿";
            case "matchUpdate" -> "修改核销草稿";
            case "matchConfirm" -> "确认核销";
            case "matchWithdraw" -> "撤销核销";
            case "matchVoid" -> "作废核销草稿";
            default -> null;
        };
        if (title == null) return null;
        permissions.add(prefix + operation);
        return new Route(path, document.title, title, List.copyOf(permissions), false);
    }

    /**
     * 执行流程：核对固定来源 -> 返回单据写入、动态列和整单导入共同的转单条件。
     * @param stock 当前库存单据，其他业务传空
     * @return 是否必需来源转单权
     */
    private boolean stockTransfer(StockKind stock) {
        return stock == StockKind.selfin || stock == StockKind.factoryreject || stock == StockKind.salereturn;
    }

    /**
     * 执行流程：核实报表类型与完整只读路径 -> 组合仓库、查询和导出权限。
     * @param key 归一化的请求键
     * @param kind 报表类型
     * @return 独立报表授权，未登记返回空
     */
    private Route reportRoute(String key, String kind) {
        // 仅登记四个明确允许的查询入口。
        var report = Stream.of(StockReportKind.values()).filter(k -> k.name().equals(kind)).findFirst().orElse(null);
        if (report == null) return null;
        String title = switch (key) {
            case "GET /openapi/stock/{kind}/page" -> "查询列表";
            case "GET /openapi/stock/{kind}/events" -> "查询批次流水";
            case "GET /openapi/stock/{kind}/options/warehouseId" -> "查询仓库选项";
            case "GET /openapi/stock/{kind}/exports" -> "导出报表";
            case "PUT /openapi/stock/{kind}/notes" -> Set.of(StockReportKind.finished, StockReportKind.summary,
                    StockReportKind.report, StockReportKind.warning).contains(report) ? "保存报表备注" : null;
            default -> null;
        };
        if (title == null) return null;
        // 导出和查询各自独立授权，并由库存服务逐仓复核范围。
        var permissions = new ArrayList<>(List.of(report.permission + "query", "basic:warehouse:query"));
        if (report == StockReportKind.warning) permissions.add(StockKind.safety.permission + "query");
        if (key.endsWith("/exports")) permissions.add(report.permission + "export");
        return new Route(key.replace("{kind}", kind), report.title, title, List.copyOf(permissions), false);
    }

    /**
     * 按外协、库存与财务业务入口细分可单独授权的路径。
     * 执行流程：校验状态动作 -> 将请求方法与相对路径映射到唯一操作 -> 补齐查询、导入和转单条件。
     * 不支持的动作或未登记的新路径均返回空，阻止自动开放。
     *
     * @param key 包含 HTTP 方法的原始开放路径
     * @param action 流转动作，普通路径为空
     * @param cooperation 外协类型，三种单据类型仅一个非空
     * @param stock 库存类型
     * @param finance 财务类型
     * @return 已登记的独立接口，未知组合返回空
     */
    private Route documentRoute(String key, String action, CooperationKind cooperation, StockKind stock, FinanceKind finance) {
        // 仅在当前单据命名空间内使用完整方法和相对路径白名单。
        String area = finance != null ? "/openapi/finance/" : stock == null ? "/openapi/cooperation/" : "/openapi/stock/";
        // 前缀取自已匹配单据，不接受 URL 自由拼接。
        String prefix = finance != null ? finance.permission : stock == null ? cooperation.permission : stock.permission;
        // 只有该业务枚举声明的流转动作可授权。
        var transitions = finance != null ? finance.transitions() : stock == null ? cooperation.transitions() : stock.transitions();
        // 先移除业务域前缀，再匹配方法及相对路径。财务选项使用资源在前的路径。
        // 调整仅属于两种加工根单，不能凭其他单据的同名权限调用。
        boolean adjustable = cooperation == CooperationKind.process || cooperation == CooperationKind.material;
        if (key.equals("POST /openapi/cooperation/{kind}/allocations")) {
            if (cooperation != CooperationKind.process) return null;
            return new Route(key.replace("{kind}", cooperation.name()), cooperation.title, "按厂和工序批量新建外协单",
                    List.of(prefix + "query", prefix + "add", prefix + "transfer"), false);
        }
        // 收退核对必须看清外购、入库和退货，三个入口均逐项校验三张单据的查询权。
        if (key.equals("GET /openapi/cooperation/{kind}/{id}/buy-receipt-trace")) {
            if (cooperation != CooperationKind.buy && cooperation != CooperationKind.buyin
                    && cooperation != CooperationKind.buyreturn) return null;
            return new Route(key.replace("{kind}", cooperation.name()), cooperation.title, "查询成品外购收退及财审数量",
                    List.of(CooperationKind.buy.permission + "query", CooperationKind.buyin.permission + "query",
                            CooperationKind.buyreturn.permission + "query"), false);
        }
        // 加工入库核对覆盖整张加工单。三端的查询、进度和仓库权限缺一不可。
        if (key.equals("GET /openapi/cooperation/{kind}/{id}/material-receipt-trace")) {
            if (cooperation != CooperationKind.material && cooperation != CooperationKind.fabricin
                    && cooperation != CooperationKind.accessoryin) return null;
            // 使用实际入口类型登记授权，不向其他领料、结算或外购单扩展。
            return new Route(key.replace("{kind}", cooperation.name()), cooperation.title, "查询物料加工产出入库核对",
                    List.of(CooperationKind.material.permission + "query", CooperationKind.material.permission + "progress",
                            CooperationKind.fabricin.permission + "query", CooperationKind.accessoryin.permission + "query",
                            "basic:warehouse:query"), false);
        }
        // 只有物料加工和两种加工入库会带出审核时的出入库方案。
        if (key.equals("GET /openapi/cooperation/{kind}/{id}/approval-plan")) {
            if (cooperation != CooperationKind.material && cooperation != CooperationKind.fabricin
                    && cooperation != CooperationKind.accessoryin) return null;
            return new Route(key.replace("{kind}", cooperation.name()), cooperation.title, "查询自动收发方案",
                    List.of(prefix + "query", prefix + "approve"), false);
        }
        String operation = switch (key.replace(" " + area, " /")) {
            case "GET /{kind}/{id}/adjustments" -> adjustable ? "adjustments" : "";
            case "POST /{kind}/adjustments" -> adjustable ? "adjust" : "";
            case "POST /{kind}/adjustments/approve", "POST /{kind}/adjustments/reject" -> adjustable ? "approveAdjustment" : "";
            case "GET /{kind}/page", "GET /{kind}/{id}", "GET /{kind}/{id}/history" -> "query";
            case "GET /{kind}/options/{field}" -> finance == null ? "query" : "";
            case "GET /{kind}/{field}/options" -> finance != null ? "query" : "";
            case "GET /{kind}/origins" -> finance != null && finance.linked() ? "source" : "";
            case "POST /{kind}" -> "add";
            case "PUT /{kind}" -> "update";
            case "GET /{kind}/exports" -> "export";
            case "GET /{kind}/{id}/row-fields/export" -> "rowExport";
            case "POST /{kind}/{id}/row-fields/import" -> "rowImport";
            case "GET /{kind}/import-columns", "GET /{kind}/import-template",
                    "POST /{kind}/imports/excel", "POST /{kind}/imports" -> "import";
            case "POST /{kind}/transitions/{transition}" -> transitions.contains(action) ? action : "";
            default -> "";
        };
        // 一个权限点可能对应多个实际接口，目录展示具体用途。
        String title = switch (operation) {
            case "adjustments" -> "查询调整下限及历史";
            case "adjust" -> "提交加工调整";
            case "approveAdjustment" -> key.endsWith("/approve") ? "审核加工调整" : "驳回加工调整";
            case "query" -> key.endsWith("/page") ? "查询列表" : key.endsWith("/{id}") ? "查询详情"
                    : key.endsWith("/history") ? "查询变更记录" : "查询关联选项";
            case "add" -> "新建草稿";
            case "source" -> finance == FinanceKind.prepayment ? "查询预付款来源" : finance.statement() ? "查询对账来源" : "查询收付款来源";
            case "settle" -> "结算";
            case "unsettle" -> "撤销结算";
            case "update" -> "修改草稿";
            case "approve" -> "审核";
            case "unapprove" -> "反审核";
            case "close" -> "关闭配货";
            case "forceapprove" -> stock == StockKind.sale ? "强制审核销售出库单" : "强制审核调拨单";
            case "submit" -> "提交盘点单";
            case "withdraw" -> "撤回盘点单";
            case "stopcode" -> "停用条码";
            case "startcode" -> "启用条码";
            case "reopen" -> "重开配货";
            case "void" -> "作废";
            case "delete" -> "删除";
            case "post" -> "过账";
            case "reverse" -> "冲销";
            case "export" -> "导出单据";
            case "rowExport" -> "导出明细动态列";
            case "rowImport" -> "预览明细动态列导入";
            case "import" -> key.endsWith("/import-columns") ? "查询可导入列" : key.endsWith("/import-template") ? "下载导入模板"
                    : key.endsWith("/excel") ? "上传导入文件" : "提交纠错行";
            default -> null;
        };
        if (title == null) return null;
        // 全部操作均要求本模块查询权，批量创建另要求新增权。
        var permissions = new ArrayList<String>();
        permissions.add(prefix + "query");
        if (stock != null) permissions.add("basic:warehouse:query");
        // 明细预览属于修改已有单据，不沿用整单导入的新增权限。
        if (operation.equals("rowImport")) {
            permissions.add(prefix + "import");
            permissions.add(prefix + "update");
        } else if (operation.equals("rowExport")) {
            permissions.add(prefix + "export");
        } else if (!operation.equals("query") && !operation.equals("adjustments")) {
            permissions.add(prefix + operation);
        }
        if (operation.equals("import")) permissions.add(prefix + "add");
        // 对账和收付款只在录入来源时追加来源操作权，审核等动作仍由各自权限控制。
        if (finance != null && finance.linked() && Set.of("add", "update", "import", "rowImport").contains(operation)) {
            permissions.add(prefix + "source");
        }
        // 产生或修改子单草稿要同时具备转单权，独立加工单是否需要转单权取决于实际生产来源。
        if ((cooperation != null && cooperation.posting || stockTransfer(stock))
                && Set.of("add", "update", "import", "rowImport").contains(operation)) {
            permissions.add(prefix + "transfer");
        }
        // 将路径变量固化为应用授权键，只保留业务记录 ID 或选项字段变量。
        String kind = finance != null ? finance.name() : stock == null ? cooperation.name() : stock.name();
        // 分组名称与同一业务的页面设计资源保持一致。
        String group = finance != null ? finance.title : stock == null ? cooperation.title : stock.title;
        // 已展开单据键不能与其他单据共享授权。
        return new Route(key.replace("{kind}", kind).replace("{transition}", action),
                group, title, List.copyOf(permissions), false);
    }

    /** 分类统计与模块列表共用同一筛选条件，统计不包含接口正文。 */
    public record Group(String name, String category, long count) {}

    private String category(String key) {
        String[] path = key.split("/");
        return switch (path[2]) {
            case "external-record" -> "外部已办记录";
            case "pageFields" -> {
                var module=PageModule.valueOf(path[3]);
                String area=module.prefix.split(":")[0];
                yield category("GET /openapi/"+area+"/"+module.kind);
            }
            case "sample" -> path[3].equals("wage") ? "财务结算" : "报价与样衣";
            case "cooperation" -> "外协管理";
            case "quality" -> "品质管理";
            case "project" -> "项目管理";
            case "attendance", "personnel", "business", "performance", "workpay" -> "人事与工资";
            case "cutting", "dispatch", "workstation" -> "生产执行";
            case "finance", "cost", "accounting" -> "财务结算";
            case "stock", "pieces", "piece" -> "仓储与库存";
            case "basic", "workday", "archive-sync" -> "基础档案";
            // 单独的产线排期与供应链排产单同属生产执行。
            case "mps", "production" -> "生产执行";
            case "notice" -> "物料管理";
            case "product" -> "款号管理";
            case "material" -> "物料管理";
            case "order", "sales", "annual" -> "订单与采购";
            case "process" -> "工序档案";
            case "aps" -> "排产档案";
            case "partner", "customer" -> "往来单位";
            case "srm" -> "供应商管理";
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
